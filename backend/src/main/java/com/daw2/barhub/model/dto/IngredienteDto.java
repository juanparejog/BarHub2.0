package com.daw2.barhub.model.dto;

import com.daw2.barhub.model.entity.IngredienteProducto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Un ingrediente de un producto tal como lo escribe el bar (en espanol). Sin comas: en la linea del
 * pedido los ingredientes quitados se guardan separados por comas. Al guardar el producto se busca en
 * el catalogo por su nombre (o se anade).
 *
 * @param agotado solo de lectura: si ahora no queda, con «Ingredientes y proveedores» encendido. Si es
 *                quitable, el producto se sirve sin el; si no, el producto sale agotado.
 */
public record IngredienteDto(
        @NotBlank @Size(max = IngredienteProducto.MAX_NOMBRE)
        @Pattern(regexp = "[^,;\\p{Cntrl}]+", message = "no puede llevar comas")
        String nombre,
        boolean quitable,
        boolean agotado) {

    public IngredienteDto(String nombre, boolean quitable) {
        this(nombre, quitable, false);
    }

    public static IngredienteDto from(IngredienteProducto ingrediente) {
        return from(ingrediente, false);
    }

    /** Con si esta agotado, si el local lleva los ingredientes. */
    public static IngredienteDto from(IngredienteProducto ingrediente, boolean conAgotados) {
        return new IngredienteDto(ingrediente.getNombre(), ingrediente.isQuitable(), conAgotados && ingrediente.agotado());
    }

    /** El nombre sin espacios de sobra, como se guarda en el catalogo. */
    public String nombreLimpio() {
        return nombre.strip().replaceAll("\\s+", " ");
    }

    public IngredienteProducto to() {
        return new IngredienteProducto(nombreLimpio(), quitable);
    }
}
