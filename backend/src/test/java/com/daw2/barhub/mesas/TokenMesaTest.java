package com.daw2.barhub.mesas;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TokenMesaTest {

    @Test
    void cadaTokenEsDistintoYCabeEnLaUrl() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String token = TokenMesa.nuevo();
            assertThat(token).matches("[A-Za-z0-9_-]{24}");
            tokens.add(token);
        }
        assertThat(tokens).hasSize(200);
    }

    @Test
    void soloCoincideElMismoToken() {
        String token = TokenMesa.nuevo();
        assertThat(TokenMesa.coincide(token, token)).isTrue();
        assertThat(TokenMesa.coincide(TokenMesa.nuevo(), token)).isFalse();
        assertThat(TokenMesa.coincide(null, token)).isFalse();
        assertThat(TokenMesa.coincide(token, null)).isFalse();
        assertThat(TokenMesa.coincide("", token)).isFalse();
    }
}
