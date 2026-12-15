package com.daw2.barhub.ajustes;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NifTest {

    @Test
    void dniNieYNifDeEntidadesConSuControl() {
        assertThat(Nif.valido("12345678Z")).isTrue();
        assertThat(Nif.valido("X1234567L")).isTrue();
        assertThat(Nif.valido("Y1234567X")).isTrue();
        assertThat(Nif.valido("B12345674")).isTrue();
        assertThat(Nif.valido("P1234567D")).isTrue();
        assertThat(Nif.valido("K1234567L")).isTrue();
    }

    @Test
    void unaErrataEnLaLetraOElDigitoNoPasa() {
        assertThat(Nif.valido("12345678A")).isFalse();
        assertThat(Nif.valido("X1234567A")).isFalse();
        assertThat(Nif.valido("B12345678")).isFalse();
        // Una sociedad anonima o limitada lleva cifra, no letra
        assertThat(Nif.valido("B1234567E")).isFalse();
        // Un organismo publico lleva letra, no cifra
        assertThat(Nif.valido("P12345674")).isFalse();
        assertThat(Nif.valido("123")).isFalse();
        assertThat(Nif.valido(null)).isFalse();
    }
}
