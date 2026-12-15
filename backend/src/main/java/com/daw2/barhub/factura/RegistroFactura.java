package com.daw2.barhub.factura;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Un registro de facturacion (RD 1007/2023): el alta de una factura simplificada (F2) o de una
 * rectificativa (R5), o la anulacion de una factura. No se cambia ni se borra: cada uno lleva la huella
 * del anterior, y una correccion es siempre un registro nuevo. Lo unico que cambia es su envio a la AEAT.
 */
@Entity
@Table(name = "registros_facturacion", indexes = {
        @Index(name = "idx_registros_facturacion_pedido", columnList = "pedido_id"),
        @Index(name = "idx_registros_facturacion_num_serie", columnList = "num_serie")
})
@Getter
@Setter
@NoArgsConstructor
public class RegistroFactura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_registro", nullable = false, length = 10)
    private TipoRegistro tipoRegistro;

    @Column(name = "nif_emisor", nullable = false, length = 9)
    private String nifEmisor;

    @Column(name = "nombre_emisor", nullable = false, length = 120)
    private String nombreEmisor;

    /** Serie y numero de la factura (T2026-000001); en una anulacion, los de la factura anulada. */
    @Column(name = "num_serie", nullable = false, length = 60)
    private String numSerie;

    @Column(name = "fecha_expedicion", nullable = false)
    private LocalDate fechaExpedicion;

    /** F2 (simplificada) o R5 (rectificativa de una simplificada); null en una anulacion. */
    @Column(name = "tipo_factura", length = 2)
    private String tipoFactura;

    @Column(name = "base_imponible", precision = 10, scale = 2)
    private BigDecimal baseImponible;

    @Column(name = "tipo_iva", precision = 5, scale = 2)
    private BigDecimal tipoIva;

    @Column(name = "cuota_total", precision = 10, scale = 2)
    private BigDecimal cuotaTotal;

    @Column(name = "importe_total", precision = 10, scale = 2)
    private BigDecimal importeTotal;

    /** Lo que se vende, tal como sale en la factura: «cantidad TAB descripcion TAB importe» por linea. */
    @Lob
    @Column(name = "lineas")
    private String lineas;

    @Column(name = "pedido_id")
    private Long pedidoId;

    /** En una rectificativa, la factura que corrige. */
    @Column(name = "rectificada_num_serie", length = 60)
    private String rectificadaNumSerie;

    @Column(name = "rectificada_fecha")
    private LocalDate rectificadaFecha;

    /** El registro anterior de la cadena (null en el primero), como lo pide el envio a la AEAT. */
    @Column(name = "anterior_nif", length = 9)
    private String anteriorNif;

    @Column(name = "anterior_num_serie", length = 60)
    private String anteriorNumSerie;

    @Column(name = "anterior_fecha")
    private LocalDate anteriorFecha;

    @Column(name = "huella_anterior", length = 64)
    private String huellaAnterior;

    @Column(nullable = false, length = 64)
    private String huella;

    /** Hora de generacion con su huso (2026-12-15T21:30:05+01:00), tal como entra en la huella. */
    @Column(name = "fecha_hora_huso", nullable = false, length = 25)
    private String fechaHoraHuso;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_envio", nullable = false, length = 20)
    private EstadoEnvio estadoEnvio = EstadoEnvio.PENDIENTE;

    /** La huella que le toca con sus datos: si no coincide con la guardada, el registro se ha tocado. */
    public String huellaCalculada() {
        if (tipoRegistro == TipoRegistro.ANULACION) {
            return Huella.anulacion(nifEmisor, numSerie, fechaExpedicion, huellaAnterior, fechaHoraHuso);
        }
        return Huella.alta(nifEmisor, numSerie, fechaExpedicion, tipoFactura, cuotaTotal, importeTotal,
                huellaAnterior, fechaHoraHuso);
    }
}
