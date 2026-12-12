package com.daw2.barhub.model.repository;

/** El stock de un producto leido de la base de datos en el momento (ver ProductoRepository). */
public record ExistenciasProducto(Long id, String nombre, boolean agotado, Integer stock) {
}
