package com.daw2.barhub.service;

import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.TipoPedido;

import java.util.List;

/**
 * Los pasos de un pedido segun su tipo, comprobados en el servidor. Se puede avanzar a cualquier
 * paso siguiente (un camarero rapido sirve sin marcar Preparado) y volver uno atras (un boton
 * pulsado sin querer), que queda en la auditoria. Cancelado no es un paso: se llega con
 * PedidoService.cancelar, con su motivo, y de ahi no se sale.
 */
public final class PasosPedido {

    private static final List<EstadoPedido> MESA =
            List.of(EstadoPedido.PENDIENTE, EstadoPedido.PREPARADO, EstadoPedido.SERVIDO);
    private static final List<EstadoPedido> RECOGER =
            List.of(EstadoPedido.PENDIENTE, EstadoPedido.LISTO_PARA_RECOGER, EstadoPedido.SERVIDO);
    private static final List<EstadoPedido> DOMICILIO =
            List.of(EstadoPedido.PENDIENTE, EstadoPedido.PREPARADO, EstadoPedido.DE_CAMINO, EstadoPedido.SERVIDO);

    /** Como acaba un cambio de estado valido. */
    public enum Cambio {
        NINGUNO, ADELANTE, ATRAS
    }

    private PasosPedido() {
    }

    public static List<EstadoPedido> pasos(TipoPedido tipo) {
        if (tipo == TipoPedido.RECOGER) {
            return RECOGER;
        }
        return tipo == TipoPedido.DOMICILIO ? DOMICILIO : MESA;
    }

    /** Si el pedido ya no se puede cancelar: entregado o cancelado. */
    public static boolean terminado(EstadoPedido estado) {
        return estado == EstadoPedido.SERVIDO || estado == EstadoPedido.CANCELADO;
    }

    /**
     * Comprueba el paso de {@code actual} a {@code nuevo} en un pedido de ese tipo.
     *
     * @throws IllegalArgumentException con el motivo, para el personal
     */
    public static Cambio comprobar(TipoPedido tipo, EstadoPedido actual, EstadoPedido nuevo) {
        if (nuevo == null || nuevo == actual) {
            return Cambio.NINGUNO;
        }
        if (actual == EstadoPedido.CANCELADO) {
            throw new IllegalArgumentException("El pedido está cancelado: ya no cambia de estado.");
        }
        if (nuevo == EstadoPedido.CANCELADO) {
            throw new IllegalArgumentException("Para cancelar un pedido usa «Cancelar», con su motivo.");
        }
        List<EstadoPedido> pasos = pasos(tipo);
        int desde = pasos.indexOf(actual);
        int hasta = pasos.indexOf(nuevo);
        if (hasta < 0) {
            throw new IllegalArgumentException("Un pedido de este tipo no pasa por ese estado.");
        }
        if (desde < 0 || hasta > desde) {
            // Un estado viejo que no es de su tipo se corrige yendo a uno que si lo es
            return Cambio.ADELANTE;
        }
        if (hasta == desde - 1) {
            return Cambio.ATRAS;
        }
        throw new IllegalArgumentException("Solo se puede volver un paso atrás.");
    }
}
