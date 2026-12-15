package com.daw2.barhub.factura;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * El mensaje SOAP del servicio VERI*FACTU de la AEAT (RegFactuSistemaFacturacion, version 1.0 de los
 * esquemas SuministroLR.xsd y SuministroInformacion.xsd) y la lectura de su respuesta
 * (RespuestaSuministro.xsd). Los registros van en el orden de la cadena y los importes, fechas y huellas
 * con el mismo formato con el que se calculo la huella.
 */
public final class MensajeAeat {

    static final String SOAP = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String BASE =
            "https://www2.agenciatributaria.gob.es/static_files/common/internet/dep/aplicaciones/es/aeat/tike/cont/ws/";
    static final String SUMINISTRO_LR = BASE + "SuministroLR.xsd";
    static final String SUMINISTRO_INFORMACION = BASE + "SuministroInformacion.xsd";

    /** Lo que se vende en un bar: IVA (01), regimen general (01), sujeta y no exenta (S1). */
    private static final String IMPUESTO_IVA = "01";
    private static final String REGIMEN_GENERAL = "01";
    private static final String SUJETA_NO_EXENTA = "S1";
    /** Rectificativa por diferencias: lleva solo lo que cambia (en negativo, la devolucion). */
    private static final String POR_DIFERENCIAS = "I";
    static final String DESCRIPCION_VENTA = "Venta de comida y bebida";

    private MensajeAeat() {
    }

    /** Quien factura (cabecera del envio) y los datos del sistema que van en cada registro. */
    public record Envio(String nombreObligado, String nifObligado, boolean incidencia,
                        String fabricanteNombre, String fabricanteNif, String numeroInstalacion) {
    }

    /**
     * La peticion entera. Los registros de un envio son del mismo obligado (el de la cabecera); en
     * {@code sinRegistroPrevio} van los ids de las anulaciones cuya factura no llego a la AEAT.
     */
    public static String peticion(Envio envio, List<RegistroFactura> registros, Set<Long> sinRegistroPrevio) {
        StringBuilder x = new StringBuilder(2048 + registros.size() * 1500);
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<soapenv:Envelope xmlns:soapenv=\"").append(SOAP)
                .append("\" xmlns:sum=\"").append(SUMINISTRO_LR)
                .append("\" xmlns:sum1=\"").append(SUMINISTRO_INFORMACION).append("\">")
                .append("<soapenv:Header/><soapenv:Body><sum:RegFactuSistemaFacturacion><sum:Cabecera>")
                .append("<sum1:ObligadoEmision>");
        campo(x, "NombreRazon", envio.nombreObligado());
        campo(x, "NIF", envio.nifObligado());
        x.append("</sum1:ObligadoEmision>");
        if (envio.incidencia()) {
            // Se envia tarde por un fallo de conexion o de la AEAT
            x.append("<sum1:RemisionVoluntaria>");
            campo(x, "Incidencia", "S");
            x.append("</sum1:RemisionVoluntaria>");
        }
        x.append("</sum:Cabecera>");
        for (RegistroFactura r : registros) {
            x.append("<sum:RegistroFactura>");
            if (r.getTipoRegistro() == TipoRegistro.ANULACION) {
                anulacion(x, envio, r, sinRegistroPrevio.contains(r.getId()));
            } else {
                alta(x, envio, r);
            }
            x.append("</sum:RegistroFactura>");
        }
        x.append("</sum:RegFactuSistemaFacturacion></soapenv:Body></soapenv:Envelope>");
        return x.toString();
    }

    private static void alta(StringBuilder x, Envio envio, RegistroFactura r) {
        x.append("<sum1:RegistroAlta>");
        campo(x, "IDVersion", "1.0");
        x.append("<sum1:IDFactura>");
        campo(x, "IDEmisorFactura", r.getNifEmisor());
        campo(x, "NumSerieFactura", r.getNumSerie());
        campo(x, "FechaExpedicionFactura", fecha(r.getFechaExpedicion()));
        x.append("</sum1:IDFactura>");
        campo(x, "NombreRazonEmisor", r.getNombreEmisor());
        if (r.isSubsanacion()) {
            campo(x, "Subsanacion", "S");
            if (r.getRechazoPrevio() != null) {
                campo(x, "RechazoPrevio", r.getRechazoPrevio());
            }
        }
        campo(x, "TipoFactura", r.getTipoFactura());
        boolean rectificativa = r.getRectificadaNumSerie() != null;
        if (rectificativa) {
            campo(x, "TipoRectificativa", POR_DIFERENCIAS);
            x.append("<sum1:FacturasRectificadas><sum1:IDFacturaRectificada>");
            campo(x, "IDEmisorFactura", r.getNifEmisor());
            campo(x, "NumSerieFactura", r.getRectificadaNumSerie());
            campo(x, "FechaExpedicionFactura", fecha(r.getRectificadaFecha()));
            x.append("</sum1:IDFacturaRectificada></sum1:FacturasRectificadas>");
        }
        campo(x, "DescripcionOperacion", rectificativa
                ? "Devolución de la factura " + r.getRectificadaNumSerie() : DESCRIPCION_VENTA);
        x.append("<sum1:Desglose><sum1:DetalleDesglose>");
        campo(x, "Impuesto", IMPUESTO_IVA);
        campo(x, "ClaveRegimen", REGIMEN_GENERAL);
        campo(x, "CalificacionOperacion", SUJETA_NO_EXENTA);
        campo(x, "TipoImpositivo", Huella.importe(r.getTipoIva()));
        campo(x, "BaseImponibleOimporteNoSujeto", Huella.importe(r.getBaseImponible()));
        campo(x, "CuotaRepercutida", Huella.importe(r.getCuotaTotal()));
        x.append("</sum1:DetalleDesglose></sum1:Desglose>");
        campo(x, "CuotaTotal", Huella.importe(r.getCuotaTotal()));
        campo(x, "ImporteTotal", Huella.importe(r.getImporteTotal()));
        cierre(x, envio, r);
        x.append("</sum1:RegistroAlta>");
    }

    private static void anulacion(StringBuilder x, Envio envio, RegistroFactura r, boolean sinRegistroPrevio) {
        x.append("<sum1:RegistroAnulacion>");
        campo(x, "IDVersion", "1.0");
        x.append("<sum1:IDFactura>");
        campo(x, "IDEmisorFacturaAnulada", r.getNifEmisor());
        campo(x, "NumSerieFacturaAnulada", r.getNumSerie());
        campo(x, "FechaExpedicionFacturaAnulada", fecha(r.getFechaExpedicion()));
        x.append("</sum1:IDFactura>");
        if (sinRegistroPrevio) {
            campo(x, "SinRegistroPrevio", "S");
        }
        if (r.getRechazoPrevio() != null) {
            campo(x, "RechazoPrevio", r.getRechazoPrevio());
        }
        cierre(x, envio, r);
        x.append("</sum1:RegistroAnulacion>");
    }

    /** Encadenamiento, sistema informatico, hora de generacion y huella: igual en altas y anulaciones. */
    private static void cierre(StringBuilder x, Envio envio, RegistroFactura r) {
        x.append("<sum1:Encadenamiento>");
        if (r.getHuellaAnterior() == null) {
            campo(x, "PrimerRegistro", "S");
        } else {
            x.append("<sum1:RegistroAnterior>");
            campo(x, "IDEmisorFactura", r.getAnteriorNif());
            campo(x, "NumSerieFactura", r.getAnteriorNumSerie());
            campo(x, "FechaExpedicionFactura", fecha(r.getAnteriorFecha()));
            campo(x, "Huella", r.getHuellaAnterior());
            x.append("</sum1:RegistroAnterior>");
        }
        x.append("</sum1:Encadenamiento><sum1:SistemaInformatico>");
        campo(x, "NombreRazon", envio.fabricanteNombre());
        campo(x, "NIF", envio.fabricanteNif());
        campo(x, "NombreSistemaInformatico", SistemaInformatico.NOMBRE);
        campo(x, "IdSistemaInformatico", SistemaInformatico.ID);
        campo(x, "Version", SistemaInformatico.VERSION);
        campo(x, "NumeroInstalacion", envio.numeroInstalacion());
        // Solo VERI*FACTU; cada copia de BarHub factura para un solo obligado (su bar)
        campo(x, "TipoUsoPosibleSoloVerifactu", "S");
        campo(x, "TipoUsoPosibleMultiOT", "N");
        campo(x, "IndicadorMultiplesOT", "N");
        x.append("</sum1:SistemaInformatico>");
        campo(x, "FechaHoraHusoGenRegistro", r.getFechaHoraHuso());
        campo(x, "TipoHuella", "01");
        campo(x, "Huella", r.getHuella());
    }

    private static void campo(StringBuilder x, String nombre, String valor) {
        x.append("<sum1:").append(nombre).append('>').append(escapar(valor)).append("</sum1:").append(nombre).append('>');
    }

    static String escapar(String texto) {
        StringBuilder s = new StringBuilder(texto.length());
        for (char c : texto.strip().toCharArray()) {
            switch (c) {
                case '&' -> s.append("&amp;");
                case '<' -> s.append("&lt;");
                case '>' -> s.append("&gt;");
                case '"' -> s.append("&quot;");
                case '\'' -> s.append("&apos;");
                default -> {
                    // Fuera los caracteres de control que no admite XML 1.0
                    if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') {
                        s.append(c);
                    }
                }
            }
        }
        return s.toString();
    }

    private static String fecha(LocalDate fecha) {
        return Huella.FECHA.format(fecha);
    }

    // ---------- la respuesta ----------

    /**
     * Lo que contesta la AEAT. Si hay {@code fallo} (SOAP Fault), el envio entero se rechazo y no hay
     * lineas. {@code estadoEnvio}: Correcto, ParcialmenteCorrecto o Incorrecto.
     */
    public record Respuesta(String fallo, String codigoFallo, String csv, Integer tiempoEspera, String estadoEnvio,
                            List<Linea> lineas) {

        public boolean esFallo() {
            return fallo != null;
        }

        /** Un fallo del lado del que envia (datos, certificado): reenviar igual no lo arregla. */
        public boolean falloDelCliente() {
            return codigoFallo != null && codigoFallo.endsWith("Client");
        }
    }

    /**
     * La respuesta de un registro. {@code estado}: Correcto, AceptadoConErrores o Incorrecto;
     * {@code estadoDuplicado}, si la AEAT ya lo tenia: Correcta, AceptadaConErrores o Anulada.
     */
    public record Linea(String numSerie, String operacion, String estado, Integer codigo, String descripcion,
                        String estadoDuplicado) {
    }

    /** Lee la respuesta; un texto que no es la respuesta del servicio sale como excepcion. */
    public static Respuesta leer(String xml) {
        Document doc = documento(xml);
        Element fault = primero(doc.getDocumentElement(), "Fault");
        if (fault != null) {
            String texto = texto(fault, "faultstring");
            return new Respuesta(texto != null ? texto : "Error sin descripción", texto(fault, "faultcode"),
                    null, null, null, List.of());
        }
        Element respuesta = primero(doc.getDocumentElement(), "RespuestaRegFactuSistemaFacturacion");
        if (respuesta == null) {
            throw new IllegalArgumentException("La AEAT no ha devuelto una respuesta del servicio VERI*FACTU");
        }
        List<Linea> lineas = new ArrayList<>();
        for (Element linea : hijos(respuesta, "RespuestaLinea")) {
            Element id = primero(linea, "IDFactura");
            Element operacion = primero(linea, "Operacion");
            Element duplicado = primero(linea, "RegistroDuplicado");
            lineas.add(new Linea(id != null ? texto(id, "NumSerieFactura") : null,
                    operacion != null ? texto(operacion, "TipoOperacion") : null,
                    textoHijo(linea, "EstadoRegistro"), numero(textoHijo(linea, "CodigoErrorRegistro")),
                    textoHijo(linea, "DescripcionErrorRegistro"),
                    duplicado != null ? texto(duplicado, "EstadoRegistroDuplicado") : null));
        }
        return new Respuesta(null, null, textoHijo(respuesta, "CSV"), numero(textoHijo(respuesta, "TiempoEsperaEnvio")),
                textoHijo(respuesta, "EstadoEnvio"), lineas);
    }

    private static Document documento(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            // Sin DOCTYPE ni entidades externas (XXE)
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            DocumentBuilder b = f.newDocumentBuilder();
            return b.parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException("La respuesta de la AEAT no es XML: " + e.getMessage(), e);
        }
    }

    /** El primer descendiente con ese nombre (sin mirar el espacio de nombres). */
    private static Element primero(Element padre, String nombre) {
        NodeList nodos = padre.getElementsByTagNameNS("*", nombre);
        return nodos.getLength() > 0 ? (Element) nodos.item(0) : null;
    }

    private static List<Element> hijos(Element padre, String nombre) {
        List<Element> lista = new ArrayList<>();
        for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && nombre.equals(e.getLocalName())) {
                lista.add(e);
            }
        }
        return lista;
    }

    private static String texto(Element padre, String nombre) {
        Element e = primero(padre, nombre);
        return e != null ? e.getTextContent().strip() : null;
    }

    private static String textoHijo(Element padre, String nombre) {
        List<Element> h = hijos(padre, nombre);
        return h.isEmpty() ? null : h.get(0).getTextContent().strip();
    }

    private static Integer numero(String texto) {
        if (texto == null || texto.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(texto).intValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }
}
