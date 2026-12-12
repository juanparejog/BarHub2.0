package com.daw2.barhub.ajustes;

/**
 * Ahora no se puede pedir de esta forma: esta en pausa o fuera del horario de pedidos. Responde 409
 * con el motivo, para el cliente.
 */
public class PedidosCerradosException extends RuntimeException {

    public PedidosCerradosException(String mensaje) {
        super(mensaje);
    }
}
