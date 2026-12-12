/** Ingrediente de un producto, en español. Si es quitable, el cliente puede pedirlo sin él. */
export interface Ingrediente {
    nombre:   string,
    quitable: boolean,
    /** Si ahora no queda (solo lo manda el servidor, con «Ingredientes y proveedores» encendido). */
    agotado?: boolean,
}

export interface Producto {
    id?:                    number,
    nombre:                 string,
    descripcion:            string,
    /** Traducciones para la carta en portugués e inglés; sin ellas, la carta usa el español. */
    nombrePt?:              string | null,
    nombreEn?:              string | null,
    descripcionPt?:         string | null,
    descripcionEn?:         string | null,
    precio:                 number,
    imagen:                 string,
    tipoProducto:          string,
    /** Alérgenos que contiene; null si el bar aún no los ha indicado. */
    alergenos?:             string[] | null,
    /** Ingredientes en el orden de la carta; vacía si el bar no los ha indicado. */
    ingredientes?:          Ingrediente[],
    /** Si ahora no se puede pedir (agotado o sin unidades). Solo lo manda el servidor, con el stock activo. */
    agotado?:               boolean,
    created_at?:            string,
    updated_at?:            string,
}