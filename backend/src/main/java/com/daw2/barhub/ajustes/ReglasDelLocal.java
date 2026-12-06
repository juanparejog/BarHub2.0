package com.daw2.barhub.ajustes;

import com.daw2.barhub.model.enums.TipoPedido;
import org.springframework.stereotype.Component;

/**
 * Lo que los ajustes del local permiten o no, comprobado en el servidor: la web lo oculta, pero una
 * peticion hecha a mano tiene que encontrarse la misma respuesta.
 */
@Component
public class ReglasDelLocal {

    private final AjustesLocalService ajustes;

    public ReglasDelLocal(AjustesLocalService ajustes) {
        this.ajustes = ajustes;
    }

    /**
     * Que el local acepte esta forma de pedir y esta forma de pago.
     *
     * @throws IllegalArgumentException con el motivo, para el cliente
     */
    public void comprobarPedido(TipoPedido tipo, String metodoPago) {
        AjustesLocalDto a = ajustes.obtener();
        if (tipo == TipoPedido.MESA && !activo(a.pedidoEnMesa())) {
            throw new IllegalArgumentException("Este local no acepta pedidos en mesa desde la carta.");
        }
        if (tipo == TipoPedido.RECOGER && !activo(a.pedidoRecoger())) {
            throw new IllegalArgumentException("Este local no acepta pedidos para recoger.");
        }
        if (tipo == TipoPedido.DOMICILIO && !activo(a.pedidoDomicilio())) {
            throw new IllegalArgumentException("Este local no hace pedidos a domicilio.");
        }
        if (!"tarjeta".equalsIgnoreCase(metodoPago) && !activo(a.pagoEfectivo())) {
            throw new IllegalArgumentException("Este local solo acepta el pago con tarjeta en la app.");
        }
    }

    /** false si el local no usa cuentas de cliente: se pide sin registrarse. */
    public boolean admiteCuentasDeCliente() {
        return activo(ajustes.obtener().cuentasCliente());
    }

    /** false si el local cobra con su TPV y no usa la caja de BarHub. */
    public boolean cajaActiva() {
        return activo(ajustes.obtener().cajaActiva());
    }

    /** Las casillas de los ajustes nunca llegan vacías de la base de datos; si llegara una, cuenta como no. */
    private static boolean activo(Boolean casilla) {
        return Boolean.TRUE.equals(casilla);
    }
}
