package com.daw2.barhub.factura;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * Huella de los registros de facturacion (VERI*FACTU, Orden HAC/1177/2024): SHA-256 en hexadecimal y en
 * mayusculas de los campos del registro en el orden de la AEAT, como «Campo=valor» unidos con «&». Cada
 * registro lleva la huella del anterior, asi que cambiar o quitar uno rompe la cadena desde ahi. Los
 * valores van tal cual (sin codificar), las fechas como dd-mm-aaaa, los importes con punto y dos
 * decimales, y la hora de generacion con su huso (2026-12-15T21:30:05+01:00). El primer registro
 * lleva la huella anterior vacia.
 */
public final class Huella {

    public static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    public static final DateTimeFormatter FECHA_HORA_HUSO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private Huella() {
    }

    /** Huella de un registro de alta (una factura o una rectificativa). */
    public static String alta(String nifEmisor, String numSerie, LocalDate fechaExpedicion, String tipoFactura,
                              BigDecimal cuotaTotal, BigDecimal importeTotal, String huellaAnterior,
                              String fechaHoraHuso) {
        return sha256("IDEmisorFactura=" + nifEmisor.strip()
                + "&NumSerieFactura=" + numSerie.strip()
                + "&FechaExpedicionFactura=" + FECHA.format(fechaExpedicion)
                + "&TipoFactura=" + tipoFactura
                + "&CuotaTotal=" + importe(cuotaTotal)
                + "&ImporteTotal=" + importe(importeTotal)
                + "&Huella=" + (huellaAnterior == null ? "" : huellaAnterior)
                + "&FechaHoraHusoGenRegistro=" + fechaHoraHuso);
    }

    /** Huella de un registro de anulacion de una factura. */
    public static String anulacion(String nifEmisor, String numSerie, LocalDate fechaExpedicion,
                                   String huellaAnterior, String fechaHoraHuso) {
        return sha256("IDEmisorFacturaAnulada=" + nifEmisor.strip()
                + "&NumSerieFacturaAnulada=" + numSerie.strip()
                + "&FechaExpedicionFacturaAnulada=" + FECHA.format(fechaExpedicion)
                + "&Huella=" + (huellaAnterior == null ? "" : huellaAnterior)
                + "&FechaHoraHusoGenRegistro=" + fechaHoraHuso);
    }

    /** 12.5 pasa a «12.50» y -3 a «-3.00»: asi se calcula la huella y asi se envia. */
    public static String importe(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public static String fechaHoraHuso(OffsetDateTime momento) {
        return FECHA_HORA_HUSO.format(momento.withNano(0));
    }

    static String sha256(String texto) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(resumen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("La maquina de Java no tiene SHA-256", e);
        }
    }
}
