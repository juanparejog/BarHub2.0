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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoMesa estado;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;
}