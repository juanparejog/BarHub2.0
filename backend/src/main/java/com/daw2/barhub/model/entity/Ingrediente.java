package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.EstadoIngrediente;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/**
 * Un ingrediente del catalogo del local, escrito en espanol (la carta lo traduce para el cliente y la
 * cocina lo ve siempre asi). Cada nombre esta una sola vez, sin distinguir mayusculas: la cebolla de la
 * tortilla y la del gazpacho son la misma, y al marcarla agotada se agota en los dos.
 */
@Entity
@Table(name = "ingredientes")
@Getter
@Setter
@NoArgsConstructor
@ToString
@EqualsAndHashCode(of = {"id", "nombre"})
public class Ingrediente {

    public static final int MAX_NOMBRE = 40;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true, length = MAX_NOMBRE)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @ColumnDefault("'DISPONIBLE'")
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoIngrediente estado = EstadoIngrediente.DISPONIBLE;

    /** A quien se le pide (lista de la compra); null, a nadie todavia. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    @ToString.Exclude
    private Proveedor proveedor;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    /** Uno nuevo, aun sin guardar (ver IngredienteService#enCatalogo). */
    public Ingrediente(String nombre) {
        this.nombre = nombre;
    }

    public boolean agotado() {
        return estado == EstadoIngrediente.AGOTADO;
    }
}
