package com.daw2.barhub.factura;

/**
 * Como esta el envio del registro a la AEAT. Un registro rechazado no se vuelve a enviar tal cual: se
 * subsana con un registro nuevo (ver Facturacion#subsanar).
 */
public enum EstadoEnvio {
    /** Aun no se ha enviado, o el envio fallo (sin respuesta, caida de la AEAT) y se reintenta. */
    PENDIENTE,
    ACEPTADO,
    /** La AEAT lo guarda, pero avisa de algun dato a corregir. */
    ACEPTADO_CON_ERRORES,
    /** La AEAT no lo guarda. */
    RECHAZADO
}
