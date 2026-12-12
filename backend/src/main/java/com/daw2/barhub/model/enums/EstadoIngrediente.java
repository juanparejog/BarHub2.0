package com.daw2.barhub.model.enums;

/**
 * Como esta un ingrediente del catalogo. No se pesan cantidades: el personal lo marca a ojo. Solo
 * cuenta si el local lleva los ingredientes («Ingredientes y proveedores»).
 */
public enum EstadoIngrediente {
    DISPONIBLE("Disponible"),
    /** Aun queda, pero hay que pedirlo: no cambia nada en la carta. */
    QUEDA_POCO("Queda poco"),
    /** No queda: lo que no se puede quitar deja el producto agotado; lo quitable se sirve sin el. */
    AGOTADO("Agotado");

    private final String texto;

    EstadoIngrediente(String texto) {
        this.texto = texto;
    }

    /** Como se ve en la pantalla y en la auditoria. */
    public String texto() {
        return texto;
    }
}
