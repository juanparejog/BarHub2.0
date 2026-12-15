package com.daw2.barhub.pago;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Stock y pago con tarjeta: lo agotado no se cobra (se comprueba al crear el intento) y, si la ultima
 * unidad se va mientras el cliente paga, el pedido no se crea y el pago se devuelve solo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PagoConStockIntegrationTest {

    private static final String PAGO = "pi_3QstockABCDEFGH";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @MockitoBean
    private PasarelaPago pasarela;
    @MockitoBean
    private CorreoService correo;

    private Long lata;

    @BeforeEach
    void preparar() throws Exception {
        Producto producto = new Producto();
        producto.setNombre("Lata de la tarjeta");
        producto.setPrecio(2.5);
        producto.setTipoProducto(TipoProducto.BEBIDA);
        producto.setStock(1);
        lata = productoRepository.saveAndFlush(producto).getId();
        encenderStock();
        when(pasarela.disponible()).thenReturn(true);
    }

    private void encenderStock() throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = componentes[i].getName().equals("stockProductos") ? Boolean.TRUE
                    : componentes[i].getAccessor().invoke(base);
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
    }

    private String lineas() {
        return "[{\"id_producto\":" + lata + ",\"cantidad\":2}]";
    }

    private MockHttpServletResponse enviar(String ruta, String cuerpo) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andReturn().getResponse();
    }

    private String mensaje(MockHttpServletResponse respuesta) throws Exception {
        return (String) mapper.readValue(respuesta.getContentAsString(StandardCharsets.UTF_8), Map.class).get("message");
    }

    @Test
    void loQueNoQuedaNoSeCobra() throws Exception {
        MockHttpServletResponse respuesta = enviar("/pagos/intento", "{\"acepta_condiciones\":true,\"detalles\":" + lineas() + "}");

        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(mensaje(respuesta)).isEqualTo("Solo queda 1 de Lata de la tarjeta.");
        verify(pasarela, never()).crear(anyLong(), anyString(), anyMap(), anyString());
    }

    @Test
    void siLaUltimaSeVaMientrasPagaElPagoSeDevuelveSolo() throws Exception {
        DetallePedidoDto linea = new DetallePedidoDto();
        linea.setIdProducto(lata);
        linea.setCantidad(2);
        when(pasarela.consultar(PAGO)).thenReturn(Optional.of(new PasarelaPago.Consulta(PAGO, "succeeded", 500, "eur",
                VerificacionPago.metadatos(List.of(linea), null))));
        when(pasarela.devolver(PAGO)).thenReturn(true);

        MockHttpServletResponse respuesta = enviar("/pedidos", "{\"tipo_pedido\":\"RECOGER\",\"telefono_contacto\":\"600000000\","
                + "\"metodo_pago\":\"TARJETA\",\"pago_id\":\"" + PAGO + "\",\"detalles\":" + lineas() + "}");

        assertThat(respuesta.getStatus()).isEqualTo(409);
        assertThat(mensaje(respuesta)).isEqualTo("Solo queda 1 de Lata de la tarjeta. El pago con tarjeta se ha devuelto.");
        verify(pasarela).devolver(PAGO);
        assertThat(productoRepository.existencias(lata).orElseThrow().stock()).isEqualTo(1);
    }
}
