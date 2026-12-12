package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Como va ahora cada forma de pedir, lo que el personal cambia sobre la marcha: si esta en pausa (con su
 * motivo y, si se quiere, hasta que hora) y los minutos de mas que se tarda cuando hay jaleo. Una fila
 * por forma de pedir, que se crea la primera vez que se toca; sin fila, ni pausa ni minutos de mas.
 */
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name = "ritmo_pedidos")
@Getter
@Setter
@NoArgsConstructor
public class RitmoPedidos {

    public static final int MAX_MOTIVO = 80;
    public static final int MAX_MINUTOS_EXTRA = 120;

    @Id
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private TipoPedido tipo;

    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean pausado;

    /** Lo que ve el cliente en la carta mientras esta en pausa; opcional. */
    @Column(name = "motivo_pausa", length = MAX_MOTIVO)
    private String motivoPausa;

    /** Hora de Madrid a la que se reanuda sola; null, hasta que alguien la quite. */
    @Column(name = "pausa_hasta")
    private LocalDateTime pausaHasta;

    @ColumnDefault("0")
    @Column(name = "minutos_extra", nullable = false)
    private int minutosExtra;

    /** Quien la cambio por ultima vez. */
    @Column(name = "cambiado_por", length = 60)
    private String cambiadoPor;

    @UpdateTimestamp
    @Column(name = "cambiado_en")
    private Instant cambiadoEn;

    public RitmoPedidos(TipoPedido tipo) {
        this.tipo = tipo;
    }
}
