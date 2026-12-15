package com.daw2.barhub.factura;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Con los ejemplos de la AEAT («Detalle de las especificaciones tecnicas para generacion de la huella», v0.1.2). */
class HuellaTest {

    private static final LocalDate DIA = LocalDate.of(2024, 1, 1);
    private static final String PRIMERA = "3C464DAF61ACB827C65FDA19F352A4E3BDC2C640E9E9FC4CC058073F38F12F60";
    private static final String SEGUNDA = "F7B94CFD8924EDFF273501B01EE5153E4CE8F259766F88CF6ACB8935802A2B97";

    @Test
    void primerRegistroDeAltaSinHuellaAnterior() {
        assertThat(Huella.alta("89890001K", "12345678/G33", DIA, "F1", new BigDecimal("12.35"),
                new BigDecimal("123.45"), null, "2024-01-01T19:20:30+01:00")).isEqualTo(PRIMERA);
    }

    @Test
    void altaEncadenadaConLaHuellaDelAnterior() {
        assertThat(Huella.alta("89890001K", "12345679/G34", DIA, "F1", new BigDecimal("12.35"),
                new BigDecimal("123.45"), PRIMERA, "2024-01-01T19:20:35+01:00")).isEqualTo(SEGUNDA);
    }

    @Test
    void anulacionEncadenada() {
        assertThat(Huella.anulacion("89890001K", "12345679/G34", DIA, SEGUNDA, "2024-01-01T19:20:40+01:00"))
                .isEqualTo("177547C0D57AC74748561D054A9CEC14B4C4EA23D1BEFD6F2E69E3A388F90C68");
    }

    @Test
    void losImportesSiempreConDosDecimalesYLaHoraConSuHuso() {
        assertThat(Huella.importe(new BigDecimal("12.5"))).isEqualTo("12.50");
        assertThat(Huella.importe(new BigDecimal("-3"))).isEqualTo("-3.00");
        // Un importe escrito de otra forma da otra huella
        assertThat(Huella.alta("89890001K", "12345678/G33", DIA, "F1", new BigDecimal("12.350"),
                new BigDecimal("123.450"), null, "2024-01-01T19:20:30+01:00")).isEqualTo(PRIMERA);
        assertThat(Huella.fechaHoraHuso(OffsetDateTime.of(2026, 12, 15, 21, 30, 5, 999, ZoneOffset.ofHours(1))))
                .isEqualTo("2026-12-15T21:30:05+01:00");
    }
}
