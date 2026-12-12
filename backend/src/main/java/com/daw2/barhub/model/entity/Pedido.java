package com.daw2.barhub.model.entity;

import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.MotivoCancelacion;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.Digits;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Data
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name="pedidos")
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_user", nullable = true)
    @JsonBackReference
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_mesa", nullable = true)
    private Mesa mesa;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_pedido", nullable = false)
    private TipoPedido tipoPedido = TipoPedido.MESA;

    @Column(name = "direccion_envio")
    private String direccionEnvio;

    @Column(name = "telefono_contacto")
    private String telefonoContacto;

    /** Codigo postal de la entrega a domicilio, comprobado con la zona de reparto del local. */
    @Column(name = "codigo_postal", length = 5)
    private String codigoPostal;

    /** Hora (de Madrid) a la que deberia estar listo o llegar, calculada al crearlo; null sin estimacion. */
    @Column(name = "hora_estimada")
    private LocalDateTime horaEstimada;

    @Column
    private LocalDateTime fecha;

    // VARCHAR y no ENUM de MariaDB: asi un estado nuevo no exige cambiar la columna (ver EsquemaEstadosPedido)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private EstadoPedido estado;

    @Column(precision = 10, scale = 2)
    @Digits(integer = 10, fraction = 2)
    private BigDecimal precioTotal;

    @Column(name = "metodo_pago")
    private String metodoPago;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado_pago", nullable = false, length = 20)
    private EstadoPago estadoPago = EstadoPago.PENDIENTE;

    /** Id del pago con tarjeta en Stripe (pi_...), comprobado al crear el pedido. Un pago, un pedido. */
    @Column(name = "pago_id", length = 100, unique = true)
    private String pagoId;

    /**
     * Cuando se cobro: con tarjeta, al crearse; en efectivo, cuando el personal registra el cobro.
     * La caja suma las ventas por esta fecha, no por la del pedido. Nulo mientras no esta cobrado.
     */
    @Column(name = "pagado_en")
    private LocalDateTime pagadoEn;

    /**
     * Token aleatorio del enlace de seguimiento (/seguimiento-pedidos?pedido=ID&t=TOKEN): con el, quien
     * hizo el pedido lo sigue y lo puede cancelar sin cuenta. Nunca sale en los listados del personal.
     */
    @JsonIgnore
    @ToString.Exclude
    @Column(name = "token_seguimiento", length = 32)
    private String tokenSeguimiento;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "motivo_cancelacion", length = 30)
    private MotivoCancelacion motivoCancelacion;

    /** Nota opcional de quien cancela, en una linea. */
    @Column(name = "nota_cancelacion", length = 140)
    private String notaCancelacion;

    @Column(name = "cancelado_en")
    private LocalDateTime canceladoEn;

    /** Usuario del personal que cancelo, o «cliente». */
    @Column(name = "cancelado_por", length = 60)
    private String canceladoPor;

    /**
     * Si al crearlo se descontaron sus unidades del stock (el local llevaba el stock). Solo entonces
     * vuelven al cancelarlo, aunque luego se apague la funcion.
     */
    @ColumnDefault("false")
    @Column(name = "stock_descontado", nullable = false)
    private boolean stockDescontado;

    /** Cuenta de la mesa a la que se suma (solo pedidos en mesa). */
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cuenta")
    private Cuenta cuenta;

    /** Quien de la mesa lo ha pedido, para la cuenta por comensal; null es lo compartido de la mesa. */
    @Column(length = 30)
    private String comensal;

    /** Id aleatorio del movil que pidio, para no mezclar a dos comensales con el mismo nombre. */
    @JsonIgnore
    @Column(name = "comensal_id", length = 40)
    private String comensalId;

    /** Estado del pago al leerlo de la base de datos, para saber si el cobro es de ahora. */
    @Transient
    @JsonIgnore
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private EstadoPago estadoPagoAlCargar;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    @JsonProperty("userId")
    public Long getUserId() {
        return (user != null) ? user.getId() : null;
    }

    @JsonProperty("mesaId")
    public Long getMesaId() {
        return (mesa != null) ? mesa.getId() : null;
    }

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<DetallePedido> detalles = new ArrayList<>();

    @PostLoad
    void recordarEstadoPago() {
        estadoPagoAlCargar = estadoPago;
    }

    /**
     * Apunta la hora del cobro cuando el pedido pasa a pagado, venga de donde venga el cambio (pago
     * con tarjeta, cobro en efectivo o edicion desde el panel), y la quita si se deshace. Un pedido
     * que ya estaba pagado antes de existir esta columna se queda sin ella: la caja usa su fecha.
     */
    @PrePersist
    @PreUpdate
    void anotarCobro() {
        if (estadoPago != EstadoPago.COMPLETADO) {
            pagadoEn = null;
        } else if (pagadoEn == null && estadoPagoAlCargar != EstadoPago.COMPLETADO) {
            pagadoEn = LocalDateTime.now(ZoneId.of("Europe/Madrid"));
        }
    }
}