package com.daw2.barhub.model.enums;

public enum EstadoPago {
    PENDIENTE,
    COMPLETADO,
    RECHAZADO,
    /** Pedido cancelado despues de cobrarlo: con tarjeta, devuelto en Stripe; en efectivo, en mano. */
    DEVUELTO
}
