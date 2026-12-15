package com.daw2.barhub.pago;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Un pago con tarjeta que Stripe ha cobrado (lo dice su aviso firmado) y que todavia no tiene pedido.
 * Casi siempre el pedido llega un segundo despues; si no llega (el cliente cerro el navegador o perdio
 * la conexion), {@link PagosSinPedido} lo devuelve pasado un rato. Los devueltos se guardan un tiempo
 * para que ese pago ya no sirva para crear un pedido.
 */
@Entity
@Table(name = "pagos_sin_pedido")
@Getter
@Setter
@NoArgsConstructor
public class PagoSinPedido {

    @Id
    @Column(name = "pago_id", length = 100)
    private String pagoId;

    @Column(name = "cobrado_en", nullable = false)
    private Instant cobradoEn;

    /** Cuando se devolvio; null mientras se espera al pedido. */
    @Column(name = "devuelto_en")
    private Instant devueltoEn;

    /** Devoluciones que Stripe no ha aceptado (se reintenta en cada revision). */
    @Column(nullable = false)
    private int fallos;

    public PagoSinPedido(String pagoId, Instant cobradoEn) {
        this.pagoId = pagoId;
        this.cobradoEn = cobradoEn;
    }
}
