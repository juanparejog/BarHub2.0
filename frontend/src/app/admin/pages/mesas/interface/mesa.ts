export interface Mesa {
    id?:                    number,
    codigoqr:               string,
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
