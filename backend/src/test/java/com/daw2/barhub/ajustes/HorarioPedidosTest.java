package com.daw2.barhub.ajustes;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HorarioPedidosTest {

    private static final FranjaHoraria COMIDA = new FranjaHoraria("13:00", "16:00");
    private static final FranjaHoraria CENA = new FranjaHoraria("20:00", "23:30");

    /** El mismo horario todos los dias. */
    private static List<List<FranjaHoraria>> todosLosDias(FranjaHoraria... franjas) {
        List<List<FranjaHoraria>> dias = new ArrayList<>();
        for (int i = 0; i < HorarioPedidos.DIAS; i++) {
            dias.add(List.of(franjas));
        }
        return dias;
    }

    /** El 14 de diciembre de 2026 es lunes. */
    private static LocalDateTime lunes(int hora, int minuto) {
        return LocalDateTime.of(2026, 12, 14, hora, minuto);
    }

    @Test
    void seGuardaYSeLeeIgual() {
        List<List<FranjaHoraria>> dias = todosLosDias(COMIDA, CENA);
        dias.set(0, List.of());
        HorarioPedidos horario = HorarioPedidos.de(dias);

        assertThat(horario.texto()).startsWith("|13:00-16:00,20:00-23:30|");
        assertThat(HorarioPedidos.leer(horario.texto()).dias()).isEqualTo(dias);
        assertThat(HorarioPedidos.leer(null)).isNull();
        assertThat(HorarioPedidos.leer("  ")).isNull();
    }

    @Test
    void dentroDeUnaFranjaSePideYFueraNo() {
        HorarioPedidos horario = HorarioPedidos.de(todosLosDias(COMIDA, CENA));

        assertThat(horario.abierto(lunes(13, 0), 0)).isTrue();
        assertThat(horario.abierto(lunes(15, 59), 0)).isTrue();
        assertThat(horario.abierto(lunes(16, 0), 0)).isFalse();
        assertThat(horario.abierto(lunes(18, 0), 0)).isFalse();
        assertThat(horario.abierto(lunes(21, 0), 0)).isTrue();
    }

    @Test
    void conCierreAntesSeDejaDePedirEsosMinutosAntes() {
        HorarioPedidos horario = HorarioPedidos.de(todosLosDias(CENA));

        assertThat(horario.abierto(lunes(23, 0), 30)).isFalse();
        assertThat(horario.abierto(lunes(22, 59), 30)).isTrue();
        assertThat(horario.abierto(lunes(23, 0), 0)).isTrue();
    }

    @Test
    void unaFranjaQuePasaDeLasDoceSigueAbiertaElDiaSiguiente() {
        List<List<FranjaHoraria>> dias = todosLosDias();
        // Solo el lunes, de 20:00 a 01:00
        dias.set(0, List.of(new FranjaHoraria("20:00", "01:00")));
        HorarioPedidos horario = HorarioPedidos.de(dias);

        assertThat(horario.abierto(lunes(23, 45), 0)).isTrue();
        assertThat(horario.abierto(lunes(23, 45).plusMinutes(60), 0)).isTrue();
        assertThat(horario.abierto(lunes(23, 45).plusMinutes(75), 0)).isFalse();
        assertThat(horario.abierto(lunes(0, 30), 0)).isFalse();
    }

    @Test
    void laProximaAperturaEsElPrincipioDeLaSiguienteFranja() {
        List<List<FranjaHoraria>> dias = todosLosDias();
        dias.set(0, List.of(COMIDA, CENA));
        dias.set(3, List.of(COMIDA));
        HorarioPedidos horario = HorarioPedidos.de(dias);

        assertThat(horario.proximaApertura(lunes(10, 0))).isEqualTo(lunes(13, 0));
        assertThat(horario.proximaApertura(lunes(17, 0))).isEqualTo(lunes(20, 0));
        // Despues de la cena del lunes, la comida del jueves
        assertThat(horario.proximaApertura(lunes(22, 0))).isEqualTo(lunes(13, 0).plusDays(3));
    }

    @Test
    void seNormalizanLasHorasYSeQuitanLasFranjasVacias() {
        List<List<FranjaHoraria>> dias = todosLosDias(new FranjaHoraria(" 9:30 ", "12:00"), new FranjaHoraria("", " "));

        assertThat(HorarioPedidos.normalizado(dias).get(0)).containsExactly(new FranjaHoraria("09:30", "12:00"));
        assertThat(HorarioPedidos.normalizado(null)).isNull();
    }

    @Test
    void loQueNoEsUnHorarioNoSeGuarda() {
        assertThat(HorarioPedidos.errores(null)).isEmpty();
        assertThat(HorarioPedidos.errores(todosLosDias(COMIDA, CENA))).isEmpty();
        assertThat(HorarioPedidos.errores(List.of(List.of(COMIDA)))).containsExactly(
                "El horario de pedidos tiene que traer los siete días de la semana.");
        assertThat(HorarioPedidos.errores(todosLosDias())).containsExactly(
                "Con horario de pedidos, al menos un día tiene que tener una franja: si no, nadie podría pedir.");

        List<List<FranjaHoraria>> malos = todosLosDias(COMIDA);
        malos.set(0, List.of(COMIDA, CENA, COMIDA));
        malos.set(1, List.of(new FranjaHoraria("25:00", "16:00")));
        malos.set(2, List.of(new FranjaHoraria("13:00", "13:00")));
        malos.set(3, List.of(CENA, COMIDA));
        malos.set(4, List.of(new FranjaHoraria("20:00", "01:00"), CENA));
        assertThat(HorarioPedidos.errores(malos)).containsExactly(
                "El lunes tiene más de 2 franjas de pedidos.",
                "El martes tiene una franja sin las dos horas en formato HH:MM.",
                "El miércoles tiene una franja que empieza y acaba a la misma hora.",
                "El jueves: la primera franja tiene que acabar antes de que empiece la segunda.",
                "El viernes: la primera franja tiene que acabar antes de que empiece la segunda.");
    }
}
