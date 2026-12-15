package com.daw2.barhub.factura;

import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * El envio de los registros a la AEAT contra un servicio simulado: aceptados, rechazados, duplicados,
 * fallos de conexion con sus reintentos, la espera entre envios y la subsanacion de un rechazo.
 */
@SpringBootTest(properties = {
        "app.facturas.fabricante.nombre=Fabricante de prueba",
        "app.facturas.fabricante.nif=12345678Z"
})
@AutoConfigureMockMvc
@Transactional
class EnvioAeatIntegrationTest {

    private static final String NIF = "B12345674";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private RegistroFacturaRepository registros;
    @Autowired
    private EstadoEnvioAeatRepository estados;
    @Autowired
    private AjustesLocalService ajustes;
    @Autowired
    private EnvioAeat envio;
    @MockitoBean
    private ClienteAeat aeat;
    @MockitoBean
    private CorreoService correo;

    private Long producto;

    @BeforeEach
    void preparar() throws Exception {
        Producto tortilla = new Producto();
        tortilla.setNombre("Tortilla de envío");
        tortilla.setPrecio(5.5);
        tortilla.setTipoProducto(TipoProducto.TAPA);
        producto = productoRepository.saveAndFlush(tortilla).getId();
        Map<String, Object> cambios = new HashMap<>();
        cambios.put("facturas", true);
        cambios.put("titular", "Bar Pepe SL");
        cambios.put("nif", NIF);
        ajustes.guardar(FacturacionIntegrationTest.con(cambios));
        when(aeat.problema()).thenReturn(Optional.empty());
        when(aeat.destino()).thenReturn("http://aeat-simulada");
    }

    /** Un pedido cobrado (con su factura): devuelve su factura. */
    private RegistroFactura cobrado() throws Exception {
        String cuerpo = mapper.writeValueAsString(Map.of(
                "tipoPedido", "RECOGER", "telefonoContacto", "600000000", "metodoPago", "EFECTIVO",
                "detalles", List.of(Map.of("id_producto", producto, "cantidad", 2))));
        String respuesta = mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long pedido = ((Number) mapper.readValue(respuesta, Map.class).get("id")).longValue();
        cobro(pedido, "COMPLETADO");
        return registros.findByPedidoIdOrderByIdAsc(pedido).get(0);
    }

    private void cobro(long pedido, String estado) throws Exception {
        mvc.perform(put("/pedidos/{id}", pedido).with(user("env_emp").roles("EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado_pago\":\"" + estado + "\"}"))
                .andExpect(status().isOk());
    }

    private RegistroFactura otraVez(RegistroFactura r) {
        return registros.findById(r.getId()).orElseThrow();
    }

    /** Como si ya hubiera pasado la espera que pidio la AEAT. */
    private void yaSePuede() {
        estados.findById(EstadoEnvioAeat.FILA_UNICA).ifPresent(e -> {
            e.setSiguienteEnvio(Instant.now().minusSeconds(1));
            estados.saveAndFlush(e);
        });
    }

    private String enviado() throws IOException {
        ArgumentCaptor<String> peticion = ArgumentCaptor.forClass(String.class);
        verify(aeat, org.mockito.Mockito.atLeastOnce()).enviar(peticion.capture());
        return peticion.getValue();
    }

    @Test
    void losRegistrosSeEnvianEnOrdenYQuedanAceptadosConElCsv() throws Exception {
        RegistroFactura uno = cobrado();
        RegistroFactura dos = cobrado();
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("Correcto", 60, "A-CSV0001",
                AeatSimulada.linea(uno.getNumSerie(), "Alta", "Correcto", null, null),
                AeatSimulada.linea(dos.getNumSerie(), "Alta", "Correcto", null, null)));

        assertThat(envio.enviarSiToca()).isTrue();

        String xml = enviado();
        assertThat(xml).contains("<sum1:NIF>" + NIF + "</sum1:NIF>")
                .contains("<sum1:NombreRazon>Fabricante de prueba</sum1:NombreRazon><sum1:NIF>12345678Z</sum1:NIF>");
        assertThat(xml.indexOf(uno.getNumSerie())).isLessThan(xml.indexOf("<sum1:NumSerieFactura>" + dos.getNumSerie()));
        assertThat(otraVez(uno).getEstadoEnvio()).isEqualTo(EstadoEnvio.ACEPTADO);
        assertThat(otraVez(dos).getCsv()).isEqualTo("A-CSV0001");
        assertThat(otraVez(dos).getEnviadoEn()).isNotNull();

        // Hasta que pase la espera que marca la AEAT, el siguiente espera
        cobrado();
        assertThat(envio.enviarSiToca()).isFalse();
        verify(aeat, times(1)).enviar(anyString());
    }

    @Test
    void sinRespuestaSeReintentaMasTardeConLaMarcaDeIncidencia() throws Exception {
        RegistroFactura uno = cobrado();
        when(aeat.enviar(anyString())).thenThrow(new IOException("Connection refused"));

        assertThat(envio.enviarSiToca()).isTrue();

        RegistroFactura tras = otraVez(uno);
        assertThat(tras.getEstadoEnvio()).isEqualTo(EstadoEnvio.PENDIENTE);
        assertThat(tras.getIntentosEnvio()).isEqualTo(1);
        EstadoEnvioAeat estado = estados.findById(EstadoEnvioAeat.FILA_UNICA).orElseThrow();
        assertThat(estado.getFallosSeguidos()).isEqualTo(1);
        assertThat(estado.getUltimoError()).isEqualTo("Connection refused");
        assertThat(estado.getSiguienteEnvio()).isAfter(Instant.now());
        // Antes de tiempo no se reintenta
        assertThat(envio.enviarSiToca()).isFalse();

        reset(aeat);
        when(aeat.problema()).thenReturn(Optional.empty());
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("Correcto", 60, "A-CSV0002",
                AeatSimulada.linea(uno.getNumSerie(), "Alta", "Correcto", null, null)));
        yaSePuede();
        assertThat(envio.enviarSiToca()).isTrue();

        assertThat(enviado()).contains("<sum1:Incidencia>S</sum1:Incidencia>");
        assertThat(otraVez(uno).getEstadoEnvio()).isEqualTo(EstadoEnvio.ACEPTADO);
        assertThat(estados.findById(EstadoEnvioAeat.FILA_UNICA).orElseThrow().getFallosSeguidos()).isZero();
    }

    @Test
    void unSoapFaultDejaTodoPendienteYGuardaElMotivo() throws Exception {
        RegistroFactura uno = cobrado();
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.fallo("Client",
                "Codigo[4104].Error en la cabecera: el valor del campo NIF del bloque ObligadoEmision no está identificado."));

        envio.enviarSiToca();

        assertThat(otraVez(uno).getEstadoEnvio()).isEqualTo(EstadoEnvio.PENDIENTE);
        assertThat(estados.findById(EstadoEnvioAeat.FILA_UNICA).orElseThrow().getUltimoError())
                .startsWith("La AEAT rechaza el envío entero: Codigo[4104]");
    }

    @Test
    void unRechazoSeSubsanaConOtroRegistroQueVaEnElSiguienteEnvio() throws Exception {
        RegistroFactura uno = cobrado();
        RegistroFactura dos = cobrado();
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("ParcialmenteCorrecto", 60, "A-CSV0003",
                AeatSimulada.linea(uno.getNumSerie(), "Alta", "Incorrecto", 1110, "El NIF no está identificado en el censo."),
                // Ya estaba en la AEAT: se envio antes y se perdio la respuesta
                AeatSimulada.duplicada(dos.getNumSerie(), "Alta", "Correcta")));

        envio.enviarSiToca();

        RegistroFactura rechazado = otraVez(uno);
        assertThat(rechazado.getEstadoEnvio()).isEqualTo(EstadoEnvio.RECHAZADO);
        assertThat(rechazado.getCodigoError()).isEqualTo(1110);
        assertThat(otraVez(dos).getEstadoEnvio()).isEqualTo(EstadoEnvio.ACEPTADO);

        mvc.perform(get("/facturas/envio").with(user("env_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.envio.activo").value(true))
                .andExpect(jsonPath("$.envio.porSubsanar").value(1))
                .andExpect(jsonPath("$.porSubsanar[0].id").value(uno.getId()))
                .andExpect(jsonPath("$.porSubsanar[0].descripcionError").value("El NIF no está identificado en el censo."));

        mvc.perform(post("/facturas/{id}/subsanar", uno.getId()).with(user("env_admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subsanacion").value(true))
                .andExpect(jsonPath("$.numSerie").value(uno.getNumSerie()));
        // Solo una vez: el siguiente ya lo corrige
        mvc.perform(post("/facturas/{id}/subsanar", uno.getId()).with(user("env_admin").roles("ADMIN")))
                .andExpect(status().isConflict());
        // Uno aceptado no se subsana
        mvc.perform(post("/facturas/{id}/subsanar", dos.getId()).with(user("env_admin").roles("ADMIN")))
                .andExpect(status().isConflict());

        List<RegistroFactura> deLaFactura = registros.findByNumSerieOrderByIdAsc(uno.getNumSerie());
        RegistroFactura subsanacion = deLaFactura.get(1);
        assertThat(subsanacion.getFechaExpedicion()).isEqualTo(uno.getFechaExpedicion());
        assertThat(subsanacion.getImporteTotal()).isEqualByComparingTo(uno.getImporteTotal());
        assertThat(subsanacion.getHuella()).isNotEqualTo(uno.getHuella()).isEqualTo(subsanacion.huellaCalculada());

        reset(aeat);
        when(aeat.problema()).thenReturn(Optional.empty());
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("Correcto", 60, "A-CSV0004",
                AeatSimulada.linea(uno.getNumSerie(), "Alta", "Correcto", null, null)));
        yaSePuede();
        envio.enviarSiToca();

        assertThat(enviado()).contains("<sum1:Subsanacion>S</sum1:Subsanacion><sum1:RechazoPrevio>X</sum1:RechazoPrevio>");
        assertThat(otraVez(subsanacion).getEstadoEnvio()).isEqualTo(EstadoEnvio.ACEPTADO);
        mvc.perform(get("/facturas/envio").with(user("env_admin").roles("ADMIN")))
                .andExpect(jsonPath("$.envio.porSubsanar").value(0));
        // La cadena sigue bien con la subsanacion dentro
        mvc.perform(get("/facturas/cadena").with(user("env_admin").roles("ADMIN")))
                .andExpect(jsonPath("$.correcta").value(true));
    }

    @Test
    void laAnulacionDeUnaFacturaQueNoLlegoALaAeatVaSinRegistroPrevio() throws Exception {
        RegistroFactura alta = cobrado();
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("Incorrecto", 60, null,
                AeatSimulada.linea(alta.getNumSerie(), "Alta", "Incorrecto", 1110, "El NIF no está identificado en el censo.")));
        envio.enviarSiToca();
        cobro(alta.getPedidoId(), "PENDIENTE");

        reset(aeat);
        when(aeat.problema()).thenReturn(Optional.empty());
        when(aeat.enviar(anyString())).thenReturn(AeatSimulada.respuesta("Correcto", 60, "A-CSV0005",
                AeatSimulada.linea(alta.getNumSerie(), "Anulacion", "Correcto", null, null)));
        yaSePuede();
        envio.enviarSiToca();

        assertThat(enviado()).contains("<sum1:SinRegistroPrevio>S</sum1:SinRegistroPrevio>");
        // Anulada la factura, su alta rechazada ya no hay que subsanarla
        mvc.perform(get("/facturas/envio").with(user("env_admin").roles("ADMIN")))
                .andExpect(jsonPath("$.envio.porSubsanar").value(0));
    }

    @Test
    void sinCertificadoNoSeEnviaNadaYLaPaginaDiceQueFalta() throws Exception {
        cobrado();
        when(aeat.problema()).thenReturn(Optional.of("Falta el certificado electrónico del local."));

        assertThat(envio.enviarSiToca()).isFalse();
        verify(aeat, never()).enviar(anyString());
        mvc.perform(get("/facturas/envio").with(user("env_admin").roles("ADMIN")))
                .andExpect(jsonPath("$.envio.activo").value(false))
                .andExpect(jsonPath("$.envio.problema").value("Falta el certificado electrónico del local."))
                .andExpect(jsonPath("$.envio.pendientes").value(1));
        mvc.perform(get("/facturas/envio").with(user("env_emp").roles("EMPLEADO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void laDeclaracionResponsableLaVeElPersonal() throws Exception {
        mvc.perform(get("/facturas/sistema").with(user("env_emp").roles("EMPLEADO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreSistema").value("BarHub"))
                .andExpect(jsonPath("$.idSistema").value("BH"))
                .andExpect(jsonPath("$.version").value(SistemaInformatico.VERSION))
                .andExpect(jsonPath("$.fabricanteNif").value("12345678Z"))
                // Sin direccion, lugar ni fecha no esta completa
                .andExpect(jsonPath("$.completa").value(false));
        mvc.perform(get("/facturas/sistema")).andExpect(status().isUnauthorized());
    }
}
