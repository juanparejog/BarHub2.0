package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Proveedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    /** El que tiene este nombre, sin distinguir mayusculas. */
    @Query("select p from Proveedor p where lower(p.nombre) = lower(:nombre)")
    Optional<Proveedor> buscarPorNombre(@Param("nombre") String nombre);

    /** Pares (id del proveedor, cuantos ingredientes tiene asignados). */
    @Query("select i.proveedor.id, count(i) from Ingrediente i where i.proveedor is not null group by i.proveedor.id")
    List<Object[]> ingredientesPorProveedor();

    /** Pares (id del proveedor, cuantos productos tiene asignados). */
    @Query("select p.proveedor.id, count(p) from Producto p where p.proveedor is not null group by p.proveedor.id")
    List<Object[]> productosPorProveedor();

    /** Al borrar un proveedor, sus ingredientes se quedan sin proveedor. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Ingrediente i set i.proveedor = null where i.proveedor.id = :id")
    int soltarIngredientes(@Param("id") Long id);

    /** Al borrar un proveedor, sus productos se quedan sin proveedor (sin tocar las unidades). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Producto p set p.proveedor = null where p.proveedor.id = :id")
    int soltarProductos(@Param("id") Long id);
}
