package com.daw2.barhub.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Un ingrediente de un producto, escrito por el bar en espanol (la carta lo traduce para el cliente y
 * la cocina lo ve siempre asi). Si es "quitable", el cliente puede pedir el producto sin el.
 */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IngredienteProducto {

    public static final int MAX_NOMBRE = 40;

    @Column(name = "nombre", nullable = false, length = MAX_NOMBRE)
    private String nombre;

    @Column(name = "quitable", nullable = false)
    private boolean quitable;
}
