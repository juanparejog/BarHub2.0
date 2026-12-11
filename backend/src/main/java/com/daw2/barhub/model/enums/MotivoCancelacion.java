package com.daw2.barhub.model.enums;

/** Por que se cancela un pedido. El cliente solo puede cancelar con {@link #CANCELADO_POR_EL_CLIENTE}. */
public enum MotivoCancelacion {
    AGOTADO("Se ha agotado"),
    CLIENTE_SE_HA_IDO("El cliente se ha ido"),
    ERROR_AL_PEDIR("Error al pedir"),
    CANCELADO_POR_EL_CLIENTE("Cancelado por el cliente"),
    OTRO("Otro motivo");

    private final String texto;

    MotivoCancelacion(String texto) {
        this.texto = texto;
    }

    public String texto() {
        return texto;
    }
}
