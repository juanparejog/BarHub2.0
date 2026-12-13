package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.TipoZona;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

/**
 * Una zona del plano de la sala, con el nombre que quiera el bar (Planta 1, Planta 2, Terraza 1...).
 * Cada zona es una cuadricula de {@code ancho} x {@code alto} casillas en la que se colocan sus mesas y
 * sus elementos fijos.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name = "zonas")
public class Zona {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String nombre;

    /** Orden de las pestañas de las zonas, de menor a mayor. */
    @Column(nullable = false)
    private int orden;

    /** Casillas a lo ancho y a lo alto de la cuadricula. */
    @ColumnDefault("24")
    @Column(nullable = false)
    private int ancho = 24;

    @ColumnDefault("16")
    @Column(nullable = false)
    private int alto = 16;

    /**
     * Interior o terraza: solo cambia como se dibuja. Las zonas de antes de tenerlo quedan como interior
     * al arrancar (la columna se crea con ese valor).
     */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'INTERIOR'")
    @Column(nullable = false, length = 10)
    private TipoZona tipo = TipoZona.INTERIOR;
}
