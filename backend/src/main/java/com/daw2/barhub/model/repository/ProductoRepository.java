package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    Producto findById(long id);

    /*
     * Stock: cambios atomicos en la base de datos, sin leer y escribir por separado, para que dos
     * pedidos a la vez no se lleven la ultima unidad ni se pierda un ajuste. Devuelven las filas
     * cambiadas: 0 es que no se ha podido.
     */

    /** Descuenta solo si no esta agotado y quedan bastantes unidades (o no se lleva la cuenta). */
    @Modifying(flushAutomatically = true)
    @Query("update Producto p set p.stock = case when p.stock is null then null else p.stock - :cantidad end "
            + "where p.id = :id and p.agotado = false and (p.stock is null or p.stock >= :cantidad)")
    int descontarStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    /** Suma (o resta, con negativo) unidades, sin bajar de 0. Solo si se lleva la cuenta. */
    @Modifying(flushAutomatically = true)
    @Query("update Producto p set p.stock = p.stock + :cantidad "
            + "where p.id = :id and p.stock is not null and p.stock + :cantidad >= 0")
    int sumarStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    /** Lo que hay ahora en la base de datos (no lo que tenga la sesion en memoria). */
    @Query("select new com.daw2.barhub.model.repository.ExistenciasProducto(p.id, p.nombre, p.agotado, p.stock) "
            + "from Producto p where p.id = :id")
    Optional<ExistenciasProducto> existencias(@Param("id") Long id);

    /** Los productos que no se pueden pedir ahora (agotados o sin unidades). */
    @Query("select p.id from Producto p where p.agotado = true or (p.stock is not null and p.stock <= 0) order by p.id")
    List<Long> idsSinExistencias();

    /** Los productos con un ingrediente que no se puede quitar y esta en este estado (agotado). */
    @Query("select distinct p.id from Producto p join p.ingredientes pi "
            + "where pi.quitable = false and pi.ingrediente.estado = :estado order by p.id")
    List<Long> idsConIngredienteFijoEn(@Param("estado") EstadoIngrediente estado);
}
