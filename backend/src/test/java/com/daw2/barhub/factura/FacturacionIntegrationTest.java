package com.daw2.barhub.factura;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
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
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Facturas al cobrar, rectificativa al devolver y anulacion al deshacer un cobro, con la cadena de huellas
 * y la numeracion correlativa; quien ve cada factura y la comprobacion de la cadena.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class FacturacionIntegrationTest {

    private static final String NIF = "B12345674";
    private static final String SERIE = "T" + LocalDate.now(ZoneId.of("Europe/Madrid")).getYear();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private RegistroFacturaRepository registros;
    @Autowired
    private AjustesLocalService ajustes;
    @MockitoBean
    private CorreoService correo;

    private Long producto;

    @BeforeEach
    void preparar() {
        Producto tortilla = new Producto();
        tortilla.setNombre("Tortilla de factura");
        tortilla.setPrecio(5.5);
        tortilla.setTipoProducto(TipoProducto.TAPA);
        producto = productoRepository.saveAndFlush(tortilla).getId();
    }

    private void facturas(boolean activas) throws Exception {
        Map<String, Object> cambios = new HashMap<>();
        cambios.put("facturas", activas);
        cambios.put("titular", "Bar Pepe SL");
        cambios.put("nif", NIF);
        ajustes.guardar(con(cambios));
    }

    /** Los ajustes de serie con estos campos cambiados. */
    public static AjustesLocalDto con(Map<String, Object> cambios) throws ReflectiveOperationException {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            String nombre = componentes[i].getName();
            valores[i] = cambios.containsKey(nombre) ? cambios.get(nombre) : componentes[i].getAccessor().invoke(base);
        }
        return AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores);
    }

    /** Un pedido para recoger en efectivo, sin cuenta: su id y el token de su enlace. */
    private Map<?, ?> pedir(int cantidad) throws Exception {
        String cuerpo = mapper.writeValueAsString(Map.of(
                "tipoPedido", "RECOGER", "telefonoContacto", "600000000", "metodoPago", "EFECTIVO",
                "detalles", List.of(Map.of("id_producto", producto, "cantidad", cantidad))));
        String respuesta = mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readValue(respuesta, Map.class);
    }

    private static long id(Map<?, ?> pedido) {
        return ((Number) pedido.get("id")).longValue();
    }

    private void cobro(long pedido, String estado) throws Exception {
        mvc.perform(put("/pedidos/{id}", pedido).with(user("fac_emp").roles("EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado_pago\":\"" + estado + "\"}"))
                .andExpect(status().isOk());
    }

    private List<RegistroFactura> delPedido(long pedido) {
        return registros.findByPedidoIdOrderByIdAsc(pedido);
    }

    @Test
    void porEncimaDe3000EurosNoSaleFacturaSimplificada() throws Exception {
        facturas(true);
        Producto caro = productoRepository.findById(producto).orElseThrow();
        caro.setPrecio(1001.0);
        productoRepository.saveAndFlush(caro);
        // 3 a 1.001 €: 3.003,00 €
        long pedido = id(pedir(3));
        cobro(pedido, "COMPLETADO");
        assertThat(delPedido(pedido)).isEmpty();
    }

    @Test
    void sinLaFuncionEncendidaNoSeHaceNingunaFactura() throws Exception {
        long pedido = id(pedir(1));
        cobro(pedido, "COMPLETADO");
        assertThat(delPedido(pedido)).isEmpty();
    }

    @Test
    void cadaCobroTieneSuFacturaNumeradaYEncadenadaConLaAnterior() throws Exception {
        facturas(true);
        long primero = id(pedir(2));
        long segundo = id(pedir(1));

        // Sin cobrar todavia, no hay factura
        assertThat(delPedido(primero)).isEmpty();
        cobro(primero, "COMPLETADO");
        cobro(segundo, "COMPLETADO");

        RegistroFactura uno = delPedido(primero).get(0);
        RegistroFactura dos = delPedido(segundo).get(0);
        assertThat(uno.getNumSerie()).isEqualTo(SERIE + "-000001");
        assertThat(dos.getNumSerie()).isEqualTo(SERIE + "-000002");
        assertThat(uno.getTipoFactura()).isEqualTo("F2");
        assertThat(uno.getNifEmisor()).isEqualTo(NIF);
        assertThat(uno.getNombreEmisor()).isEqualTo("Bar Pepe SL");
        // 11,00 € con el 10 % incluido: 10,00 de base y 1,00 de IVA
        assertThat(uno.getImporteTotal()).isEqualByComparingTo("11.00");
        assertThat(uno.getBaseImponible()).isEqualByComparingTo("10.00");
        assertThat(uno.getCuotaTotal()).isEqualByComparingTo("1.00");
        assertThat(uno.getLineas()).isEqualTo("2\tTortilla de factura\t11.00");
        assertThat(uno.getHuellaAnterior()).isNull();
        assertThat(uno.getHuella()).hasSize(64).isEqualTo(uno.huellaCalculada());
        assertThat(dos.getHuellaAnterior()).isEqualTo(uno.getHuella());
        assertThat(dos.getAnteriorNumSerie()).isEqualTo(uno.getNumSerie());
        assertThat(dos.getFechaHoraHuso()).isGreaterThan(uno.getFechaHoraHuso());
        assertThat(dos.getEstadoEnvio()).isEqualTo(EstadoEnvio.PENDIENTE);

        mvc.perform(get("/facturas/cadena").with(user("fac_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registros").value(2))
                .andExpect(jsonPath("$.correcta").value(true));
    }

    @Test
    void anularUnCobroAnulaSuFacturaYAlCobrarloOtraVezSaleOtra() throws Exception {
        facturas(true);
        long pedido = id(pedir(1));
        cobro(pedido, "COMPLETADO");
        cobro(pedido, "PENDIENTE");
        cobro(pedido, "COMPLETADO");

        List<RegistroFactura> todos = delPedido(pedido);
        assertThat(todos).extracting(RegistroFactura::getTipoRegistro)
                .containsExactly(TipoRegistro.ALTA, TipoRegistro.ANULACION, TipoRegistro.ALTA);
        assertThat(todos.get(1).getNumSerie()).isEqualTo(todos.get(0).getNumSerie());
        assertThat(todos.get(1).getHuellaAnterior()).isEqualTo(todos.get(0).getHuella());
        assertThat(todos.get(2).getNumSerie()).isEqualTo(SERIE + "-000002");

        mvc.perform(get("/facturas/pedido/{id}", pedido).with(user("fac_emp").roles("EMPLEADO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].anulada").value(true))
                .andExpect(jsonPath("$[1].anulada").value(false));
    }

    @Test
    void devolverUnPedidoCobradoHaceUnaRectificativaEnNegativo() throws Exception {
        facturas(true);
        long pedido = id(pedir(1));
        cobro(pedido, "COMPLETADO");

        mvc.perform(post("/pedidos/{id}/cancelar", pedido).with(user("fac_emp").roles("EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"AGOTADO\"}"))
                .andExpect(status().isOk());

        List<RegistroFactura> todos = delPedido(pedido);
        assertThat(todos).hasSize(2);
        RegistroFactura rectificativa = todos.get(1);
        assertThat(rectificativa.getTipoFactura()).isEqualTo("R5");
        assertThat(rectificativa.getNumSerie()).isEqualTo("R" + SERIE.substring(1) + "-000001");
        assertThat(rectificativa.getRectificadaNumSerie()).isEqualTo(todos.get(0).getNumSerie());
        assertThat(rectificativa.getImporteTotal()).isEqualByComparingTo("-5.50");
        assertThat(rectificativa.getBaseImponible().add(rectificativa.getCuotaTotal())).isEqualByComparingTo("-5.50");
        assertThat(rectificativa.getHuellaAnterior()).isEqualTo(todos.get(0).getHuella());
    }

    @Test
    void quienHizoElPedidoVeSuFacturaConElEnlaceYConElQrDeLaAeat() throws Exception {
        facturas(true);
        Map<?, ?> pedido = pedir(1);
        cobro(id(pedido), "COMPLETADO");
        String fecha = LocalDate.now(ZoneId.of("Europe/Madrid")).format(Huella.FECHA);

        mvc.perform(get("/facturas/pedido/{id}", id(pedido)).param("t", (String) pedido.get("token_seguimiento")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].numSerie").value(SERIE + "-000001"))
                .andExpect(jsonPath("$[0].nifEmisor").value(NIF))
                .andExpect(jsonPath("$[0].lineas[0].descripcion").value("Tortilla de factura"))
                .andExpect(jsonPath("$[0].tipoIva").value(10))
                .andExpect(jsonPath("$[0].leyenda").value("VERI*FACTU"))
                .andExpect(jsonPath("$[0].qr").value("https://prewww2.aeat.es/wlpl/TIKE-CONT/ValidarQR?nif=" + NIF
                        + "&numserie=" + SERIE + "-000001&fecha=" + fecha + "&importe=5.50"));

        // Sin el enlace, como si no existiera; y el libro y la cadena no son para clientes
        mvc.perform(get("/facturas/pedido/{id}", id(pedido))).andExpect(status().isNotFound());
        mvc.perform(get("/facturas/pedido/{id}", id(pedido)).param("t", "otro")).andExpect(status().isNotFound());
        mvc.perform(get("/facturas").with(user("fac_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/facturas/cadena").with(user("fac_emp").roles("EMPLEADO"))).andExpect(status().isForbidden());
        mvc.perform(get("/facturas").with(user("fac_emp").roles("EMPLEADO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registros[0].numSerie").value(SERIE + "-000001"))
                .andExpect(jsonPath("$.hayMas").value(false));
    }

    @Test
    void siSeTocaUnRegistroLaComprobacionDiceCual() throws Exception {
        facturas(true);
        long primero = id(pedir(1));
        long segundo = id(pedir(1));
        cobro(primero, "COMPLETADO");
        cobro(segundo, "COMPLETADO");

        RegistroFactura uno = delPedido(primero).get(0);
        uno.setImporteTotal(new BigDecimal("1.00"));
        registros.saveAndFlush(uno);

        mvc.perform(get("/facturas/cadena").with(user("fac_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correcta").value(false))
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString(uno.getNumSerie())));
    }

    @Test
    void lasFacturasPidenCajaTitularYUnNifSinErratas() throws Exception {
        assertThat(con(Map.of("facturas", true)).normalizado().errores())
                .anyMatch(e -> e.contains("titular y el NIF"));
        assertThat(con(Map.of("facturas", true, "titular", "Bar Pepe SL", "nif", "B12345678")).normalizado().errores())
                .anyMatch(e -> e.contains("dígito de control"));
        assertThat(con(Map.of("facturas", true, "titular", "Bar Pepe SL", "nif", NIF, "cajaActiva", false)).normalizado().errores())
                .anyMatch(e -> e.contains("«Caja de BarHub»"));
        assertThat(con(Map.of("facturas", true, "titular", "Bar Pepe SL", "nif", NIF)).normalizado().errores()).isEmpty();
    }
}
