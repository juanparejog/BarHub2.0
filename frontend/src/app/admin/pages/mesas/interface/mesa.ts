export interface Mesa {
    id?:                    number,
    codigoqr:               string,
    /** Número que se ve («Mesa 7»); el servidor pone el siguiente libre si no se indica. */
    numero?:                number | null,
    estado:                 string,
    /** Nota de la reserva («García, 21:30»): solo llega al personal. */
    nota_reserva?:          string | null,
    created_at?:            string,
    updated_at?:            string,
}

/** Enlace del QR de una mesa (GET /mesas/{id}/qr): solo para el personal. */
export interface QrMesa {
    mesa:  number,
    token: string,
}
