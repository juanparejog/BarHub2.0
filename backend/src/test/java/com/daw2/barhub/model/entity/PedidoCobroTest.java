package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.EstadoPago;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** La hora del cobro, que usa la caja para repartir las ventas. */
class PedidoCobroTest {

    @Test
    void unPedidoConTarjetaYaCobradoLlevaLaHoraDelCobroAlCrearse() {
        Pedido pedido = new Pedido();
        pedido.setEstadoPago(EstadoPago.COMPLETADO);

        pedido.anotarCobro();

        assertNotNull(pedido.getPagadoEn());
    }

    @Test
    void unPedidoEnEfectivoNoLaLlevaHastaQueSeCobra() {
        Pedido pedido = new Pedido();
        pedido.setEstadoPago(EstadoPago.PENDIENTE);
        pedido.anotarCobro();
        assertNull(pedido.getPagadoEn());

        // Leido de la base de datos, el personal registra el cobro
        pedido.recordarEstadoPago();
        pedido.setEstadoPago(EstadoPago.COMPLETADO);
        pedido.anotarCobro();

        assertNotNull(pedido.getPagadoEn());
    }

    @Test
    void cambiarElPedidoDespuesNoMueveLaHoraDelCobro() {
        LocalDateTime cobro = LocalDateTime.of(2026, 11, 28, 21, 30);
        Pedido pedido = new Pedido();
        pedido.setEstadoPago(EstadoPago.COMPLETADO);
        pedido.setPagadoEn(cobro);
        pedido.recordarEstadoPago();

        pedido.anotarCobro();

        assertEquals(cobro, pedido.getPagadoEn());
    }

    @Test
    void unPedidoPagadoAntesDeExistirLaColumnaNoSeApuntaComoCobradoAhora() {
        // Al cambiarlo de estado (por ejemplo, a servido) no debe pasar a la caja de hoy
        Pedido pedido = new Pedido();
        pedido.setEstadoPago(EstadoPago.COMPLETADO);
        pedido.recordarEstadoPago();

        pedido.anotarCobro();

        assertNull(pedido.getPagadoEn());
    }

    @Test
    void siSeDeshaceElCobroSeQuitaLaHora() {
        Pedido pedido = new Pedido();
        pedido.setEstadoPago(EstadoPago.COMPLETADO);
        pedido.setPagadoEn(LocalDateTime.of(2026, 11, 28, 21, 30));
        pedido.recordarEstadoPago();

        pedido.setEstadoPago(EstadoPago.PENDIENTE);
        pedido.anotarCobro();

        assertNull(pedido.getPagadoEn());
    }
}
