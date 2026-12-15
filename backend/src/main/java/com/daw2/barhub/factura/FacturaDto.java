package com.daw2.barhub.factura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Una factura (o rectificativa) tal como se imprime: emisor, numero, lineas, desglose del IVA, el QR de
 * la AEAT y la leyenda VERI*FACTU.
 */
public record FacturaDto(
        Long id,
        String tipoFactura,
        String numSerie,
        LocalDate fechaExpedicion,
        String fechaHora,
        String nombreEmisor,
        String nifEmisor,
        List<Linea> lineas,
        BigDecimal baseImponible,
        BigDecimal tipoIva,
        BigDecimal cuotaIva,
        BigDecimal total,
        Long pedidoId,
        String rectificada,
        LocalDate rectificadaFecha,
        boolean anulada,
        String qr,
        String leyenda,
        String huella) {

    public static final String LEYENDA = "VERI*FACTU";

    public record Linea(int cantidad, String descripcion, BigDecimal importe) {
    }

    public static FacturaDto from(RegistroFactura r, boolean anulada, boolean entornoReal) {
        return new FacturaDto(r.getId(), r.getTipoFactura(), r.getNumSerie(), r.getFechaExpedicion(),
                r.getFechaHoraHuso(), r.getNombreEmisor(), r.getNifEmisor(), lineas(r.getLineas()),
                r.getBaseImponible(), r.getTipoIva(), r.getCuotaTotal(), r.getImporteTotal(), r.getPedidoId(),
                r.getRectificadaNumSerie(), r.getRectificadaFecha(), anulada,
                CodigoQrFactura.url(entornoReal, r.getNifEmisor(), r.getNumSerie(), r.getFechaExpedicion(), r.getImporteTotal()),
                LEYENDA, r.getHuella());
    }

    private static List<Linea> lineas(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        return Arrays.stream(texto.split("\n")).map(l -> l.split("\t", 3))
                .filter(partes -> partes.length == 3)
                .map(partes -> new Linea(Integer.parseInt(partes[0]), partes[1], new BigDecimal(partes[2])))
                .toList();
    }
}
