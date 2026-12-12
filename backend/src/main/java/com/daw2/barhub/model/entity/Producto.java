package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.Alergeno;
import com.daw2.barhub.model.enums.TipoProducto;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Data
@Entity
// Al guardar solo se escriben las columnas cambiadas: editar el nombre no pisa las unidades que un
// pedido acaba de descontar (ver ProductoRepository)
@DynamicUpdate
@Table(name="productos")
public class Producto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique=true, nullable=false)
    private String nombre;

    @Column
    private String descripcion;

    /*
     * Nombre y descripcion en portugues y en ingles, para la carta en esos idiomas. Opcionales: si
     * faltan, la carta muestra los de arriba (en espanol).
     */
    @Column(name = "nombre_pt", length = 100)
    private String nombrePt;

    @Column(name = "nombre_en", length = 100)
    private String nombreEn;

    @Column(name = "descripcion_pt", length = 500)
    private String descripcionPt;

    @Column(name = "descripcion_en", length = 500)
    private String descripcionEn;

    @Column
    private Double precio;

    @Column
    private String imagen;

    @Column(name = "tipo_producto", nullable = false)
    @Enumerated(EnumType.STRING)
    private TipoProducto tipoProducto;

    /**
     * Si el bar ya ha indicado los alergenos de este producto. Sin indicar, la carta dice que se
     * pregunte al personal y el filtro de alergenos no lo muestra: una lista vacia no puede pasar por
     * "no lleva ninguno" solo porque nadie la ha rellenado.
     */
    @Column(name = "alergenos_declarados")
    private Boolean alergenosDeclarados;

    /** Alergenos que contiene (solo cuenta si {@link #alergenosDeclarados}). */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "producto_alergenos", joinColumns = @JoinColumn(name = "producto_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "alergeno", nullable = false, length = 30)
    private Set<Alergeno> alergenos = new HashSet<>();

    /** Los alergenos, o null si aun no se han indicado. */
    public Set<Alergeno> alergenosIndicados() {
        if (!Boolean.TRUE.equals(alergenosDeclarados)) {
            return null;
        }
        return alergenos == null || alergenos.isEmpty() ? EnumSet.noneOf(Alergeno.class) : EnumSet.copyOf(alergenos);
    }

    /** Null deja los alergenos sin indicar; una lista (vacia o no) los da por indicados. */
    public void indicarAlergenos(java.util.Collection<Alergeno> indicados) {
        alergenosDeclarados = indicados != null;
        if (alergenos == null) {
            alergenos = new HashSet<>();
        }
        alergenos.clear();
        if (indicados != null) {
            alergenos.addAll(indicados);
        }
    }

    /**
     * Ingredientes, en el orden en que los escribe el bar. Los que son quitables se pueden pedir
     * "sin" desde la carta; los demas solo se muestran como informacion.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "producto_ingredientes", joinColumns = @JoinColumn(name = "producto_id"))
    @OrderColumn(name = "orden")
    private List<IngredienteProducto> ingredientes = new ArrayList<>();

    /** Sustituye los ingredientes (null o vacia: ninguno). */
    public void indicarIngredientes(List<IngredienteProducto> nuevos) {
        if (ingredientes == null) {
            ingredientes = new ArrayList<>();
        }
        ingredientes.clear();
        if (nuevos != null) {
            ingredientes.addAll(nuevos);
        }
    }

    /*
     * Stock (solo cuenta si el local tiene encendido «Stock de productos»). «Agotado» se pone a mano
     * (la tortilla del dia); las unidades son opcionales (las latas): null es no llevar la cuenta.
     * Bajan al crear un pedido y vuelven al cancelarlo (ver StockService). Los cambia la pantalla de
     * stock, no el formulario del producto.
     */
    @ColumnDefault("false")
    @Column(name = "agotado", nullable = false)
    private boolean agotado;

    /** Unidades que quedan; null si no se lleva la cuenta. Nunca baja de 0. */
    @Column(name = "stock")
    private Integer stock;

    /** Con estas unidades o menos, sale en «Bajo mínimo»; null, sin aviso. */
    @Column(name = "stock_minimo")
    private Integer stockMinimo;

    /**
     * A quien se le piden las unidades (lista de la compra); null, a nadie todavia. Solo cuenta si el
     * local lleva los proveedores. Lo cambia la pantalla de stock, no el formulario del producto.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Proveedor proveedor;

    /** Si no se puede pedir: marcado a mano o sin unidades. */
    public boolean sinExistencias() {
        return agotado || (stock != null && stock <= 0);
    }

    /**
     * El primer ingrediente que no se puede quitar y esta agotado (el producto no se puede pedir), o
     * null si no hay ninguno. Solo cuenta si el local lleva los ingredientes.
     */
    public String ingredienteAgotado() {
        return (ingredientes == null ? List.<IngredienteProducto>of() : ingredientes).stream()
                .filter(i -> !i.isQuitable() && i.agotado())
                .map(IngredienteProducto::getNombre)
                .findFirst().orElse(null);
    }

    /** Los ingredientes quitables que estan agotados, en su orden: el producto se sirve sin ellos. */
    public List<String> quitablesAgotados() {
        return (ingredientes == null ? List.<IngredienteProducto>of() : ingredientes).stream()
                .filter(i -> i.isQuitable() && i.agotado())
                .map(IngredienteProducto::getNombre)
                .toList();
    }

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}