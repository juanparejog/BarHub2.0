package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Ingrediente;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IngredienteRepository extends JpaRepository<Ingrediente, Long> {

    /** El del catalogo con este nombre, sin distinguir mayusculas. */
    @Query("select i from Ingrediente i where lower(i.nombre) = lower(:nombre)")
    Optional<Ingrediente> buscarPorNombre(@Param("nombre") String nombre);

    /** Nombres de los que estan en este estado, por orden alfabetico. */
    @Query("select i.nombre from Ingrediente i where i.estado = :estado order by i.nombre")
    List<String> nombresEn(@Param("estado") EstadoIngrediente estado);

    /** Cuantos productos lo llevan (un producto lo lleva como mucho una vez). */
    @Query("select count(p) from Producto p join p.ingredientes pi where pi.ingrediente.id = :id")
    long productosQueLoLlevan(@Param("id") Long id);

    /** Pares (id del ingrediente, nombre del producto que lo lleva), por producto: una sola consulta para la pantalla. */
    @Query("select pi.ingrediente.id, p.nombre from Producto p join p.ingredientes pi order by p.nombre")
    List<Object[]> productosPorIngrediente();
}
