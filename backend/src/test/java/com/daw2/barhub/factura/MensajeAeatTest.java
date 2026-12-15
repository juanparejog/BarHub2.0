package com.daw2.barhub.factura;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La peticion al servicio VERI*FACTU (forma de SuministroLR.xsd) y la lectura de sus respuestas. */
class MensajeAeatTest {

    private static final String NIF = "B12345674";
    private static final LocalDate DIA = LocalDate.of(2026, 12, 15);
    private static final MensajeAeat.Envio ENVIO = new MensajeAeat.Envio("Bar Pepe & Hijos SL", NIF, false,
            "Fabricante de prueba", "12345678Z", "20261215213005-A1B2");

    static RegistroFactura alta(long id, String numSerie, String total, RegistroFactura anterior) {
        RegistroFactura r = new RegistroFactura();
        r.setId(id);
        r.setTipoRegistro(TipoRegistro.ALTA);
        r.setNifEmisor(NIF);
        r.setNombreEmisor("Bar Pepe & Hijos SL");
        r.setNumSerie(numSerie);
        r.setFechaExpedicion(DIA);
        r.setTipoFactura("F2");
        r.setTipoIva(new BigDecimal("10.00"));
        BigDecimal importe = new BigDecimal(total);
        BigDecimal base = importe.multiply(new BigDecimal("100")).divide(new BigDecimal("110"), 2, java.math.RoundingMode.HALF_UP);
        r.setBaseImponible(base);
        r.setCuotaTotal(importe.subtract(base));
        r.setImporteTotal(importe);
        r.setFechaHoraHuso("2026-12-15T21:30:0" + id + "+01:00");
        r.setCreadoEn(Instant.now());
        encadenar(r, anterior);
        r.setHuella(r.huellaCalculada());
        return r;
    }

    static void encadenar(RegistroFactura r, RegistroFactura anterior) {
        if (anterior != null) {
            r.setHuellaAnterior(anterior.getHuella());
            r.setAnteriorNif(anterior.getNifEmisor());
            r.setAnteriorNumSerie(anterior.getNumSerie());
            r.setAnteriorFecha(anterior.getFechaExpedicion());
        }
    }

    /** Factura, su rectificativa por la devolucion y la anulacion de otra: los tres tipos de registro. */
    static List<RegistroFactura> cadena() {
        RegistroFactura f1 = alta(1, "T2026-000001", "11.00", null);
        RegistroFactura r1 = alta(2, "R2026-000001", "-11.00", f1);
        r1.setTipoFactura("R5");
        r1.setRectificadaNumSerie(f1.getNumSerie());
        r1.setRectificadaFecha(f1.getFechaExpedicion());
        r1.setHuella(r1.huellaCalculada());
        RegistroFactura anulacion = new RegistroFactura();
        anulacion.setId(3L);
        anulacion.setTipoRegistro(TipoRegistro.ANULACION);
        anulacion.setNifEmisor(NIF);
        anulacion.setNombreEmisor("Bar Pepe & Hijos SL");
        anulacion.setNumSerie("T2026-000002");
        anulacion.setFechaExpedicion(DIA);
        anulacion.setFechaHoraHuso("2026-12-15T21:30:09+01:00");
        encadenar(anulacion, r1);
        anulacion.setHuella(anulacion.huellaCalculada());
        return List.of(f1, r1, anulacion);
    }

    @Test
    void laPeticionLlevaLaCabeceraYCadaRegistroConSuEncadenamiento() {
        List<RegistroFactura> cadena = cadena();
        String xml = MensajeAeat.peticion(ENVIO, cadena, Set.of());

        assertThat(xml).startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?><soapenv:Envelope")
                .contains("<sum:RegFactuSistemaFacturacion><sum:Cabecera><sum1:ObligadoEmision>"
                        + "<sum1:NombreRazon>Bar Pepe &amp; Hijos SL</sum1:NombreRazon><sum1:NIF>B12345674</sum1:NIF>")
                .doesNotContain("RemisionVoluntaria")
                // La primera factura abre la cadena; la rectificativa enlaza con ella
                .contains("<sum1:Encadenamiento><sum1:PrimerRegistro>S</sum1:PrimerRegistro></sum1:Encadenamiento>")
                .contains("<sum1:RegistroAnterior><sum1:IDEmisorFactura>B12345674</sum1:IDEmisorFactura>"
                        + "<sum1:NumSerieFactura>T2026-000001</sum1:NumSerieFactura>"
                        + "<sum1:FechaExpedicionFactura>15-12-2026</sum1:FechaExpedicionFactura>"
                        + "<sum1:Huella>" + cadena.get(0).getHuella() + "</sum1:Huella></sum1:RegistroAnterior>")
                .contains("<sum1:TipoFactura>F2</sum1:TipoFactura><sum1:DescripcionOperacion>Venta de comida y bebida")
                .contains("<sum1:TipoImpositivo>10.00</sum1:TipoImpositivo><sum1:BaseImponibleOimporteNoSujeto>10.00"
                        + "</sum1:BaseImponibleOimporteNoSujeto><sum1:CuotaRepercutida>1.00</sum1:CuotaRepercutida>")
                .contains("<sum1:CuotaTotal>1.00</sum1:CuotaTotal><sum1:ImporteTotal>11.00</sum1:ImporteTotal>")
                // Rectificativa por diferencias de la factura simplificada, en negativo
                .contains("<sum1:TipoFactura>R5</sum1:TipoFactura><sum1:TipoRectificativa>I</sum1:TipoRectificativa>"
                        + "<sum1:FacturasRectificadas><sum1:IDFacturaRectificada>")
                .contains("<sum1:ImporteTotal>-11.00</sum1:ImporteTotal>")
                .contains("<sum1:RegistroAnulacion><sum1:IDVersion>1.0</sum1:IDVersion><sum1:IDFactura>"
                        + "<sum1:IDEmisorFacturaAnulada>B12345674</sum1:IDEmisorFacturaAnulada>"
                        + "<sum1:NumSerieFacturaAnulada>T2026-000002</sum1:NumSerieFacturaAnulada>")
                .contains("<sum1:NombreSistemaInformatico>BarHub</sum1:NombreSistemaInformatico>"
                        + "<sum1:IdSistemaInformatico>BH</sum1:IdSistemaInformatico><sum1:Version>"
                        + SistemaInformatico.VERSION + "</sum1:Version>"
                        + "<sum1:NumeroInstalacion>20261215213005-A1B2</sum1:NumeroInstalacion>"
                        + "<sum1:TipoUsoPosibleSoloVerifactu>S</sum1:TipoUsoPosibleSoloVerifactu>")
                .contains("<sum1:FechaHoraHusoGenRegistro>2026-12-15T21:30:01+01:00</sum1:FechaHoraHusoGenRegistro>"
                        + "<sum1:TipoHuella>01</sum1:TipoHuella><sum1:Huella>" + cadena.get(0).getHuella() + "</sum1:Huella>");
        assertThat(xml.split("<sum:RegistroFactura>", -1)).hasSize(4);
    }

    @Test
    void lasMarcasDeIncidenciaSubsanacionYSinRegistroPrevio() {
        List<RegistroFactura> cadena = cadena();
        cadena.get(0).setSubsanacion(true);
        cadena.get(0).setRechazoPrevio("X");
        MensajeAeat.Envio tarde = new MensajeAeat.Envio("Bar Pepe", NIF, true, "Fabricante", "12345678Z", "1");

        String xml = MensajeAeat.peticion(tarde, cadena, Set.of(3L));

        assertThat(xml).contains("<sum1:RemisionVoluntaria><sum1:Incidencia>S</sum1:Incidencia></sum1:RemisionVoluntaria></sum:Cabecera>")
                .contains("<sum1:NombreRazonEmisor>Bar Pepe &amp; Hijos SL</sum1:NombreRazonEmisor>"
                        + "<sum1:Subsanacion>S</sum1:Subsanacion><sum1:RechazoPrevio>X</sum1:RechazoPrevio><sum1:TipoFactura>F2")
                .contains("</sum1:IDFactura><sum1:SinRegistroPrevio>S</sum1:SinRegistroPrevio><sum1:Encadenamiento>");
    }

    @Test
    void leeLaRespuestaConElEstadoDeCadaRegistro() {
        MensajeAeat.Respuesta r = MensajeAeat.leer(AeatSimulada.respuesta("ParcialmenteCorrecto", 60, "A-ABC123",
                AeatSimulada.linea("T2026-000001", "Alta", "Correcto", null, null),
                AeatSimulada.linea("R2026-000001", "Alta", "AceptadoConErrores", 2004, "El NombreRazon no coincide."),
                AeatSimulada.duplicada("T2026-000002", "Anulacion", "Correcta")));

        assertThat(r.esFallo()).isFalse();
        assertThat(r.csv()).isEqualTo("A-ABC123");
        assertThat(r.tiempoEspera()).isEqualTo(60);
        assertThat(r.estadoEnvio()).isEqualTo("ParcialmenteCorrecto");
        assertThat(r.lineas()).containsExactly(
                new MensajeAeat.Linea("T2026-000001", "Alta", "Correcto", null, null, null),
                new MensajeAeat.Linea("R2026-000001", "Alta", "AceptadoConErrores", 2004, "El NombreRazon no coincide.", null),
                new MensajeAeat.Linea("T2026-000002", "Anulacion", "Incorrecto", 3000, "Registro de facturación duplicado.", "Correcta"));
    }

    @Test
    void unSoapFaultEsUnRechazoDelEnvioEntero() {
        MensajeAeat.Respuesta r = MensajeAeat.leer(AeatSimulada.fallo("Client",
                "Codigo[4104].Error en la cabecera: el valor del campo NIF del bloque ObligadoEmision no está identificado."));

        assertThat(r.esFallo()).isTrue();
        assertThat(r.falloDelCliente()).isTrue();
        assertThat(r.fallo()).startsWith("Codigo[4104]");
        assertThat(r.lineas()).isEmpty();
        assertThat(MensajeAeat.leer(AeatSimulada.fallo("Server", "Error interno")).falloDelCliente()).isFalse();
    }

    @Test
    void loQueNoEsUnaRespuestaDelServicioNoSeAcepta() {
        assertThatThrownBy(() -> MensajeAeat.leer("<html>Servicio no disponible</html>"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MensajeAeat.leer("Bad gateway")).isInstanceOf(IllegalArgumentException.class);
        // Sin DOCTYPE: una respuesta con entidades externas no se procesa
        assertThatThrownBy(() -> MensajeAeat.leer("<?xml version=\"1.0\"?><!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><a>&x;</a>"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void escapaLoQueNoPuedeIrEnElXml() {
        assertThat(MensajeAeat.escapar(" Tapas <\"Pepe\"> & 'Hijos'\u0001 ")).isEqualTo("Tapas &lt;&quot;Pepe&quot;&gt; &amp; &apos;Hijos&apos;");
    }
}
