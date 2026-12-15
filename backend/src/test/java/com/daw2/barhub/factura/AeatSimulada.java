package com.daw2.barhub.factura;

/**
 * Respuestas del servicio VERI*FACTU de la AEAT para las pruebas, con la forma de RespuestaSuministro.xsd
 * (y un SOAP Fault como los que devuelve cuando rechaza el envio entero).
 */
final class AeatSimulada {

    private static final String BASE =
            "https://www2.agenciatributaria.gob.es/static_files/common/internet/dep/aplicaciones/es/aeat/tike/cont/ws/";

    private AeatSimulada() {
    }

    static String respuesta(String estadoEnvio, int espera, String csv, String... lineas) {
        StringBuilder x = new StringBuilder();
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<env:Envelope xmlns:env=\"http://schemas.xmlsoap.org/soap/envelope/\"><env:Header/><env:Body>")
                .append("<tikR:RespuestaRegFactuSistemaFacturacion xmlns:tikR=\"").append(BASE).append("RespuestaSuministro.xsd\"")
                .append(" xmlns:tik=\"").append(BASE).append("SuministroInformacion.xsd\">");
        if (csv != null) {
            x.append("<tikR:CSV>").append(csv).append("</tikR:CSV>")
                    .append("<tikR:DatosPresentacion><tik:NIFPresentador>B12345674</tik:NIFPresentador>")
                    .append("<tik:TimestampPresentacion>2026-12-15T21:30:05+01:00</tik:TimestampPresentacion></tikR:DatosPresentacion>");
        }
        x.append("<tikR:Cabecera><tik:ObligadoEmision><tik:NombreRazon>Bar Pepe SL</tik:NombreRazon>")
                .append("<tik:NIF>B12345674</tik:NIF></tik:ObligadoEmision></tikR:Cabecera>")
                .append("<tikR:TiempoEsperaEnvio>").append(espera).append("</tikR:TiempoEsperaEnvio>")
                .append("<tikR:EstadoEnvio>").append(estadoEnvio).append("</tikR:EstadoEnvio>");
        for (String linea : lineas) {
            x.append(linea);
        }
        x.append("</tikR:RespuestaRegFactuSistemaFacturacion></env:Body></env:Envelope>");
        return x.toString();
    }

    static String linea(String numSerie, String operacion, String estado, Integer codigo, String descripcion) {
        return linea(numSerie, operacion, estado, codigo, descripcion, null);
    }

    static String duplicada(String numSerie, String operacion, String estadoDuplicado) {
        return linea(numSerie, operacion, "Incorrecto", 3000, "Registro de facturación duplicado.",
                "<tikR:RegistroDuplicado><tik:IdPeticionRegistroDuplicado>202612150001</tik:IdPeticionRegistroDuplicado>"
                        + "<tik:EstadoRegistroDuplicado>" + estadoDuplicado + "</tik:EstadoRegistroDuplicado></tikR:RegistroDuplicado>");
    }

    private static String linea(String numSerie, String operacion, String estado, Integer codigo, String descripcion,
                                String extra) {
        StringBuilder x = new StringBuilder("<tikR:RespuestaLinea><tikR:IDFactura><tik:IDEmisorFactura>B12345674</tik:IDEmisorFactura>")
                .append("<tik:NumSerieFactura>").append(numSerie).append("</tik:NumSerieFactura>")
                .append("<tik:FechaExpedicionFactura>15-12-2026</tik:FechaExpedicionFactura></tikR:IDFactura>")
                .append("<tikR:Operacion><tik:TipoOperacion>").append(operacion).append("</tik:TipoOperacion></tikR:Operacion>")
                .append("<tikR:EstadoRegistro>").append(estado).append("</tikR:EstadoRegistro>");
        if (codigo != null) {
            x.append("<tikR:CodigoErrorRegistro>").append(codigo).append("</tikR:CodigoErrorRegistro>")
                    .append("<tikR:DescripcionErrorRegistro>").append(descripcion).append("</tikR:DescripcionErrorRegistro>");
        }
        if (extra != null) {
            x.append(extra);
        }
        return x.append("</tikR:RespuestaLinea>").toString();
    }

    static String fallo(String codigo, String texto) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><env:Envelope xmlns:env=\"http://schemas.xmlsoap.org/soap/envelope/\">"
                + "<env:Body><env:Fault><faultcode>env:" + codigo + "</faultcode><faultstring>" + texto
                + "</faultstring><detail><callstack>...</callstack></detail></env:Fault></env:Body></env:Envelope>";
    }
}
