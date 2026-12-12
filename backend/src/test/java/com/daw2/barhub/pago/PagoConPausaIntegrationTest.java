package com.daw2.barhub.pago;

import com.daw2.barhub.ajustes.DisponibilidadPedidos;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pausa y pago con tarjeta: si el local pausa esa forma de pedir mientras el cliente paga, el pedido no
 * se crea y el pago se devuelve solo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PagoConPausaIntegrationTest {

    private static final String PAGO = "pi_3QpausaABCDEFGH";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private DisponibilidadPedidos disponibilidad;
    @MockitoBean
    private PasarelaPago pasarela;
    @MockitoBean
    private CorreoService correo;

    private Long tortilla;

    @BeforeEach
    void preparar() {
        Producto producto = new Producto();
        producto.setNombre("Tortilla de la pausa");
        producto.setPrecio(4.5);
        producto.setTipoProducto(TipoProducto.TAPA);
        tortilla = productoRepository.saveAndFlush(producto).getId();
        when(pasarela.disponible()).thenReturn(true);
    }

    @Test
    void siLaPausaLlegaMientrasPagaElPagoSeDevuelveSolo() throws Exception {
        DetallePedidoDto linea = new DetallePedidoDto();
        linea.setIdProducto(tortilla);
        linea.setCantidad(3);
        when(pasarela.consultar(PAGO)).thenReturn(Optional.of(new PasarelaPago.Consulta(PAGO, "succeeded", 1350, "eur",
                VerificacionPago.metadatos(List.of(linea), null))));
        when(pasarela.devolver(PAGO)).thenReturn(true);
        long antes = pedidoRepository.count();
        // El cliente ya ha pagado; justo antes de llegar su pedido, la cocina pausa los pedidos para recoger
        disponibilidad.pausar(TipoPedido.RECOGER, "Cocina llena", null, "cocina");

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"tipo_pedido\":\"RECOGER\",\"telefono_contacto\":\"600000000\",\"metodo_pago\":\"TARJETA\","
                                + "\"pago_id\":\"" + PAGO + "\",\"detalles\":[{\"id_producto\":" + tortilla + ",\"cantidad\":3}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Ahora mismo no aceptamos pedidos para recoger: Cocina llena. El pago con tarjeta se ha devuelto."));
        verify(pasarela).devolver(PAGO);
        assertThat(pedidoRepository.count()).isEqualTo(antes);
    }
}
