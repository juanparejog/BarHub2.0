package com.daw2.barhub.pago;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Intentos de pago con tarjeta por IP y por cuenta. */
class LimiteIntentosPagoTest {

    private static final Instant AHORA = Instant.parse("2026-12-15T20:00:00Z");

    private static LimiteIntentosPago limite(Instant cuando) {
        return new LimiteIntentosPago(Clock.fixed(cuando, ZoneOffset.UTC), 3, Duration.ofMinutes(10));
    }

    @Test
    void porIpDejaElMaximoYCorta() {
        LimiteIntentosPago limite = limite(AHORA);
        assertTrue(limite.permitir("203.0.113.5", null));
        assertTrue(limite.permitir("203.0.113.5", null));
        assertTrue(limite.permitir("203.0.113.5", null));
        assertFalse(limite.permitir("203.0.113.5", null));
        // Otra IP no se ve afectada
        assertTrue(limite.permitir("203.0.113.6", null));
    }

    @Test
    void porCuentaCortaAunqueCambieDeIp() {
        LimiteIntentosPago limite = limite(AHORA);
        assertTrue(limite.permitir("203.0.113.1", 7L));
        assertTrue(limite.permitir("203.0.113.2", 7L));
        assertTrue(limite.permitir("203.0.113.3", 7L));
        assertFalse(limite.permitir("203.0.113.4", 7L));
    }

    @Test
    void pasadaLaVentanaSeVuelveAPoder() {
        Clock[] reloj = {Clock.fixed(AHORA, ZoneOffset.UTC)};
        LimiteIntentosPago limite = new LimiteIntentosPago(new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zona) {
                return this;
            }

            @Override
            public Instant instant() {
                return reloj[0].instant();
            }
        }, 1, Duration.ofMinutes(10));
        assertTrue(limite.permitir("203.0.113.9", null));
        assertFalse(limite.permitir("203.0.113.9", null));
        reloj[0] = Clock.fixed(AHORA.plus(Duration.ofMinutes(10)), ZoneOffset.UTC);
        assertTrue(limite.permitir("203.0.113.9", null));
    }
}
