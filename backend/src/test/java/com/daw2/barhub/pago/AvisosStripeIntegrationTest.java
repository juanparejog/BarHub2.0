package com.daw2.barhub.pago;

import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.factura.FacturacionIntegrationTest;
import com.daw2.barhub.factura.RegistroFactura;
import com.daw2.barhub.factura.RegistroFacturaRepository;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Avisos firmados de Stripe (webhook): un pago cobrado cuyo pedido no llega se devuelve solo y ya no
 * vale para crear el pedido, una devolucion desde el panel de Stripe deja el pedido con el pago devuelto,
 * y sin firma valida no se hace nada. Stripe esta sustituido por un doble: la firma se prueba en
 * StripePasarelaTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AvisosStripeIntegrationTest {

    private static final String PAGO = "pi_3QavisoABCDEFGH";
    private static final String FIRMA = "t=1,v1=firma";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private PagoSinPedidoRepository sinPedidoRepository;
    @Autowired
    private PagosSinPedido sinPedido;
    @MockitoBean
    private PasarelaPago pasarela;
    @MockitoBean
    private CorreoService correo;
    @Autowired
    private RegistroFacturaRepository registros;
    @Autowired
    private AjustesLocalService ajustes;

    private Long idProducto;

    @BeforeEach
    void preparar() {
        Producto producto = new Producto();
        producto.setNombre("Producto del aviso");
        producto.setPrecio(2.5);
        producto.setTipoProducto(TipoProducto.TAPA);
        idProducto = productoRepository.saveAndFlush(producto).getId();
        when(pasarela.disponible()).thenReturn(true);
        when(pasarela.enPruebas()).thenReturn(true);
        when(pasarela.avisosActivos()).thenReturn(true);
    }

    private MockHttpServletResponse avisar(String tipo, boolean entero) throws Exception {
        when(pasarela.leerAviso("{}", FIRMA)).thenReturn(new PasarelaPago.Aviso("evt_1", tipo, PAGO, entero));
        return mvc.perform(post("/pagos/webhook").contentType(MediaType.APPLICATION_JSON).content("{}")
                .header("Stripe-Signature", FIRMA)).andReturn().getResponse();
    }

    private MockHttpServletResponse pedirConTarjeta() throws Exception {
        DetallePedidoDto linea = new DetallePedidoDto();
        linea.setIdProducto(idProducto);
        linea.setCantidad(2);
        when(pasarela.consultar(PAGO)).thenReturn(Optional.of(new PasarelaPago.Consulta(PAGO, "succeeded", 500, "eur",
                VerificacionPago.metadatos(List.of(linea), null))));
        String pedido = "{\"tipo_pedido\":\"RECOGER\",\"telefono_contacto\":\"600000000\",\"metodo_pago\":\"TARJETA\","
                + "\"pago_id\":\"" + PAGO + "\",\"detalles\":[{\"id_producto\":" + idProducto + ",\"cantidad\":2}]}";
        return mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido)).andReturn().getResponse();
    }

    /** Como si el pago se hubiera cobrado hace media hora. */
    private void haceMediaHora() {
        PagoSinPedido pago = sinPedidoRepository.findById(PAGO).orElseThrow();
        pago.setCobradoEn(Instant.now().minus(Duration.ofMinutes(30)));
        sinPedidoRepository.saveAndFlush(pago);
    }

    @Test
    void unPagoCobradoSinPedidoSeDevuelvePasadoElRatoYYaNoSirve() throws Exception {
        assertEquals(200, avisar(AvisosDePago.PAGO_COBRADO, false).getStatus());
        assertTrue(sinPedidoRepository.existsById(PAGO));

        // Recien cobrado: se espera al pedido
        sinPedido.revisar();
        verify(pasarela, never()).devolver(anyString());

        haceMediaHora();
        when(pasarela.devolver(PAGO)).thenReturn(true);
        sinPedido.revisar();
        verify(pasarela).devolver(PAGO);
        assertNotNull(sinPedidoRepository.findById(PAGO).orElseThrow().getDevueltoEn());

        // El navegador vuelve a intentar el pedido con ese pago: ya no vale
        MockHttpServletResponse tarde = pedirConTarjeta();
        assertEquals(409, tarde.getStatus());
        assertTrue(tarde.getContentAsString(StandardCharsets.UTF_8).contains("se devolvió porque el pedido no llegó"));
        assertFalse(pedidoRepository.existsByPagoId(PAGO));
    }

    @Test
    void conSuPedidoNoSeDevuelveNada() throws Exception {
        assertEquals(201, pedirConTarjeta().getStatus());
        // El aviso puede llegar antes o despues del pedido
        assertEquals(200, avisar(AvisosDePago.PAGO_COBRADO, false).getStatus());
        assertFalse(sinPedidoRepository.existsById(PAGO));

        sinPedidoRepository.saveAndFlush(new PagoSinPedido(PAGO, Instant.now().minus(Duration.ofHours(1))));
        sinPedido.revisar();
        verify(pasarela, never()).devolver(anyString());
        assertFalse(sinPedidoRepository.existsById(PAGO));
    }

    @Test
    void siStripeNoAceptaLaDevolucionSeReintenta() throws Exception {
        avisar(AvisosDePago.PAGO_COBRADO, false);
        haceMediaHora();
        when(pasarela.devolver(PAGO)).thenReturn(false);

        sinPedido.revisar();

        PagoSinPedido pago = sinPedidoRepository.findById(PAGO).orElseThrow();
        assertEquals(1, pago.getFallos());
        assertEquals(null, pago.getDevueltoEn());
    }

    @Test
    void unaDevolucionEnteraDesdeStripeDejaElPedidoConElPagoDevuelto() throws Exception {
        assertEquals(201, pedirConTarjeta().getStatus());

        // Una parte: el pedido sigue pagado
        assertEquals(200, avisar(AvisosDePago.PAGO_DEVUELTO, false).getStatus());
        assertEquals(EstadoPago.COMPLETADO, pedidoRepository.findByPagoId(PAGO).map(Pedido::getEstadoPago).orElseThrow());

        assertEquals(200, avisar(AvisosDePago.PAGO_DEVUELTO, true).getStatus());
        assertEquals(EstadoPago.DEVUELTO, pedidoRepository.findByPagoId(PAGO).map(Pedido::getEstadoPago).orElseThrow());
        // Repetido, no cambia nada
        assertEquals(200, avisar(AvisosDePago.PAGO_DEVUELTO, true).getStatus());
    }

    @Test
    void conFacturasElPagoConTarjetaTieneSuFacturaYLaDevolucionSuRectificativa() throws Exception {
        ajustes.guardar(FacturacionIntegrationTest.con(Map.of("facturas", true, "titular", "Bar Pepe SL", "nif", "B12345674")));
        assertEquals(201, pedirConTarjeta().getStatus());
        Long pedido = pedidoRepository.findByPagoId(PAGO).map(Pedido::getId).orElseThrow();
        assertEquals(List.of("F2"), registros.findByPedidoIdOrderByIdAsc(pedido).stream().map(RegistroFactura::getTipoFactura).toList());

        assertEquals(200, avisar(AvisosDePago.PAGO_DEVUELTO, true).getStatus());
        assertEquals(200, avisar(AvisosDePago.PAGO_DEVUELTO, true).getStatus());
        assertEquals(List.of("F2", "R5"), registros.findByPedidoIdOrderByIdAsc(pedido).stream().map(RegistroFactura::getTipoFactura).toList());
    }

    @Test
    void sinFirmaValidaNoSeHaceNada() throws Exception {
        when(pasarela.leerAviso("{}", "mala")).thenThrow(new PagoRechazadoException(HttpStatus.BAD_REQUEST, "La firma del aviso no es válida."));
        int estado = mvc.perform(post("/pagos/webhook").contentType(MediaType.APPLICATION_JSON).content("{}")
                .header("Stripe-Signature", "mala")).andReturn().getResponse().getStatus();
        assertEquals(400, estado);
        assertEquals(0, sinPedidoRepository.count());
    }

    @Test
    void sinAceptarLasCondicionesNoHayIntentoDePago() throws Exception {
        MockHttpServletResponse respuesta = mvc.perform(post("/pagos/intento").contentType(MediaType.APPLICATION_JSON)
                .content("{\"detalles\":[{\"id_producto\":" + idProducto + ",\"cantidad\":1}]}")).andReturn().getResponse();
        assertEquals(400, respuesta.getStatus());
        assertTrue(respuesta.getContentAsString(StandardCharsets.UTF_8).contains(PagoController.SIN_CONDICIONES));
        verify(pasarela, never()).crear(org.mockito.ArgumentMatchers.anyLong(), anyString(), org.mockito.ArgumentMatchers.anyMap(), anyString());
    }
}
