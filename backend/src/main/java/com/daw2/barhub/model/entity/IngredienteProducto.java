package com.daw2.barhub.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Un ingrediente de un producto: cual es del catalogo y si es "quitable" en este producto (el cliente
 * puede pedirlo sin el). La cebolla puede ser quitable en la tortilla y no en el gazpacho.
 */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IngredienteProducto {

    public static final int MAX_NOMBRE = Ingrediente.MAX_NOMBRE;

    /*
     * Opcional solo en la base de datos: las filas de antes del catalogo no lo tenian y EsquemaIngredientes
     * se lo pone al arrancar. Al guardar un producto siempre va (ver IngredienteService#enCatalogo).
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ingrediente_id")
    private Ingrediente ingrediente;

    @Column(name = "quitable", nullable = false)
    private boolean quitable;

    /** Con un ingrediente aun sin buscar en el catalogo: se busca (o se crea) al guardar el producto. */
    public IngredienteProducto(String nombre, boolean quitable) {
        this(new Ingrediente(nombre), quitable);
    }

    /** Su nombre en el catalogo, en espanol. */
    public String getNombre() {
        return ingrediente == null ? null : ingrediente.getNombre();
    }

    /** Si ahora mismo no queda (segun el catalogo). */
    public boolean agotado() {
        return ingrediente != null && ingrediente.agotado();
    }
}
