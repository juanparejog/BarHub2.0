package com.daw2.barhub.factura;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Una fila del libro de registros de facturacion. */
public record RegistroResumenDto(
        Long id,
        TipoRegistro tipoRegistro,
        String tipoFactura,
        String numSerie,
        LocalDate fechaExpedicion,
        BigDecimal total,
        Long pedidoId,
        String rectificada,
        String huella,
        EstadoEnvio estadoEnvio,
        Instant creadoEn) {

    public static RegistroResumenDto from(RegistroFactura r) {
        return new RegistroResumenDto(r.getId(), r.getTipoRegistro(), r.getTipoFactura(), r.getNumSerie(),
                r.getFechaExpedicion(), r.getImporteTotal(), r.getPedidoId(), r.getRectificadaNumSerie(),
                r.getHuella(), r.getEstadoEnvio(), r.getCreadoEn());
    }
}
