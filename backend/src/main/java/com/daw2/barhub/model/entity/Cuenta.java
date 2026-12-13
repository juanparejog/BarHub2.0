package com.daw2.barhub.model.entity;

import jakarta.persistence.Column;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Cuenta de una mesa: la abre el primer pedido en una mesa libre y la cierra el personal cuando ya
 * esta cobrada entera. Mientras esta abierta, la mesa esta ocupada (no se pone a mano). Los pedidos en mesa
 * se suman a la cuenta abierta de su mesa.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name = "cuentas", indexes = @Index(name = "idx_cuentas_mesa_abierta", columnList = "id_mesa, cerrada_en"))
public class Cuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_mesa", nullable = false)
    private Mesa mesa;

    @Column(name = "abierta_en", nullable = false)
    private LocalDateTime abiertaEn;

    /** Null mientras esta abierta. */
    @Column(name = "cerrada_en")
    private LocalDateTime cerradaEn;

    /** Usuario del personal que la cerro. */
    @Column(name = "cerrada_por", length = 60)
    private String cerradaPor;

    public boolean abierta() {
        return cerradaEn == null;
    }
}
