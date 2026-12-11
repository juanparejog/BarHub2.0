package com.daw2.barhub.model.dto;

import com.daw2.barhub.model.entity.IngredienteProducto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Un ingrediente de un producto tal como lo escribe el bar (en espanol). Sin comas: en la linea del
 * pedido los ingredientes quitados se guardan separados por comas.
 */
public record IngredienteDto(
        @NotBlank @Size(max = IngredienteProducto.MAX_NOMBRE)
        @Pattern(regexp = "[^,;\\p{Cntrl}]+", message = "no puede llevar comas")
        String nombre,
        boolean quitable) {

    public static IngredienteDto from(IngredienteProducto ingrediente) {
        return new IngredienteDto(ingrediente.getNombre(), ingrediente.isQuitable());
    }

    public IngredienteProducto to() {
        return new IngredienteProducto(nombre.strip().replaceAll("\\s+", " "), quitable);
    }
}
