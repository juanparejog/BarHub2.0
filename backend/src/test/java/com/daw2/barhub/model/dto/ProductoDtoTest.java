package com.daw2.barhub.model.dto;

import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ingredientes del producto: se limpian, no se repiten y no llevan comas. */
class ProductoDtoTest {

    private final Validator validador = Validation.buildDefaultValidatorFactory().getValidator();

    private static ProductoDto producto(IngredienteDto... ingredientes) {
        ProductoDto dto = new ProductoDto();
        dto.setNombre("Serranito");
        dto.setPrecio(4.5);
        dto.setTipoProducto(TipoProducto.values()[0]);
        dto.setIngredientes(List.of(ingredientes));
        return dto;
    }

    @Test
    void losIngredientesSeGuardanLimpiosEnSuOrdenYVuelvenIgual() {
        Producto producto = producto(new IngredienteDto(" Lomo ", false), new IngredienteDto("Pimiento   verde", true)).to();

        assertEquals(List.of(new IngredienteProducto("Lomo", false), new IngredienteProducto("Pimiento verde", true)),
                producto.getIngredientes());
        assertEquals(List.of(new IngredienteDto("Lomo", false), new IngredienteDto("Pimiento verde", true)),
                ProductoDto.from(producto).getIngredientes());
    }

    @Test
    void unIngredienteRepetidoNoSePuedeGuardar() {
        ProductoDto dto = producto(new IngredienteDto("Jamón", false), new IngredienteDto("jamón", true));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, dto::to);
        assertTrue(error.getMessage().contains("repetido"));
    }

    @Test
    void unIngredienteConComasOVacioNoEsValido() {
        assertFalse(validador.validate(producto(new IngredienteDto("Sal, pimienta", true))).isEmpty());
        assertFalse(validador.validate(producto(new IngredienteDto("  ", true))).isEmpty());
        assertTrue(validador.validate(producto(new IngredienteDto("Sal gorda", true))).isEmpty());
    }

    @Test
    void sinIngredientesLaListaQuedaVacia() {
        ProductoDto dto = producto();
        dto.setIngredientes(null);
        assertTrue(dto.to().getIngredientes().isEmpty());
        assertTrue(ProductoDto.from(dto.to()).getIngredientes().isEmpty());
    }
}
