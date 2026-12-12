package com.daw2.barhub.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.ToString;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.enums.FormaMesa;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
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

    /**
     * Numero que ve todo el mundo («Mesa 7»), en lugar del id; unico. Las mesas de antes del plano lo
     * reciben al arrancar (ver EsquemaPlanoMesas) y las nuevas, el siguiente libre.
     */
    @Column(unique = true)
    private Integer numero;

    // ---------- Sitio en el plano de la sala (ver PlanoService) ----------

    /** Zona del plano en la que esta; null, sin colocar (sale solo en la lista). */
    @ManyToOne
    @JoinColumn(name = "zona_id")
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Zona zona;

    /** Casilla de la esquina de arriba a la izquierda, dentro de su zona. */
    @ColumnDefault("0")
    @Column(name = "plano_x", nullable = false)
    private int planoX;

    @ColumnDefault("0")
    @Column(name = "plano_y", nullable = false)
    private int planoY;

    /** Casillas que ocupa sin girar. */
    @ColumnDefault("2")
    @Column(name = "plano_ancho", nullable = false)
    private int planoAncho = 2;

    @ColumnDefault("2")
    @Column(name = "plano_alto", nullable = false)
    private int planoAlto = 2;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'CUADRADA'")
    @Column(nullable = false, length = 10)
    private FormaMesa forma = FormaMesa.CUADRADA;

    /** 0 o 90 grados: girada, el ancho y el alto se cambian. */
    @ColumnDefault("0")
    @Column(nullable = false)
    private int giro;

    @ColumnDefault("4")
    @Column(nullable = false)
    private int plazas = 4;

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

    /** Como se nombra la mesa en los avisos y en la auditoria: su numero o, si aun no tiene, su codigo. */
    public String numeroVisible() {
        return numero != null ? String.valueOf(numero) : codigoqr;
    }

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