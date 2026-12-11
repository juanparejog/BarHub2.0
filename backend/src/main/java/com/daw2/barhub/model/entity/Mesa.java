package com.daw2.barhub.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.ToString;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Data
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name="mesas")
public class Mesa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique=true, nullable=false)
    private String codigoqr;

    /** Token del enlace del QR (ver TokenMesa). Nunca sale en el JSON de la mesa ni en el de sus pedidos. */
    @JsonIgnore
    @ToString.Exclude
    @Column(name = "token_qr", unique = true, length = 32)
    private String tokenQr;

    /**
     * Solo DISPONIBLE o RESERVADA: OCUPADA no se guarda, se calcula (la mesa tiene la cuenta abierta,
     * ver CuentaService). Una mesa reservada no admite pedidos hasta que el personal quita la reserva.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoMesa estado;

    /** Nota de la reserva («García, 21:30»); solo para el personal. */
    @Column(name = "nota_reserva", length = 40)
    private String notaReserva;

    @PrePersist
    @PreUpdate
    void soloEstadosDeMano() {
        if (estado != EstadoMesa.RESERVADA) {
            estado = EstadoMesa.DISPONIBLE;
            notaReserva = null;
        }
    }

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}