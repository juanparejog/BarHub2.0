package com.daw2.barhub.model.entity;

import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.Digits;
import lombok.*;

import java.math.BigDecimal;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Data
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name="detalles_pedidos")
public class DetallePedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "id_pedido", nullable = false)
    @JsonBackReference
    private Pedido pedido;

    @ManyToOne
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column
    private Integer cantidad;

    @Column(precision = 10, scale = 2, nullable = false)
    @Digits(integer = 10, fraction = 2)
    @JsonProperty("precio_unitario")
    private BigDecimal precioUnitario;

    /**
     * Ingredientes que el cliente ha pedido quitar, en espanol y separados por comas (la cocina los
     * ve asi). Solo pueden ser ingredientes quitables del producto; null si no quita ninguno.
     */
    @Column(name = "sin_ingredientes", length = 900)
    private String sinIngredientes;

    /** Nota del cliente para esta linea ("poco hecho"). Null si no hay. */
    @Column(name = "nota", length = 100)
    private String nota;
}