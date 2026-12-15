package com.daw2.barhub.factura;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * Direccion del QR de la factura: quien lo escanea comprueba en la sede de la AEAT que la factura esta
 * registrada (Orden HAC/1177/2024, art. 21). El servidor de pruebas de la AEAT es para los registros
 * enviados a su entorno de pruebas.
 */
public final class CodigoQrFactura {

    static final String REAL = "https://www2.agenciatributaria.gob.es/wlpl/TIKE-CONT/ValidarQR";
    static final String PRUEBAS = "https://prewww2.aeat.es/wlpl/TIKE-CONT/ValidarQR";

    private CodigoQrFactura() {
    }

    /** ValidarQR?nif=...&numserie=...&fecha=dd-mm-aaaa&importe=12.50, con los valores codificados. */
    public static String url(boolean real, String nif, String numSerie, LocalDate fecha, BigDecimal importe) {
        return (real ? REAL : PRUEBAS)
                + "?nif=" + codificado(nif)
                + "&numserie=" + codificado(numSerie)
                + "&fecha=" + Huella.FECHA.format(fecha)
                + "&importe=" + Huella.importe(importe);
    }

    private static String codificado(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}
