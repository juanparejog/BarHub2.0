package com.daw2.barhub.model.entity;

import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

/**
 * Una zona del plano de la sala (Sala, Terraza, Barra...). Cada zona es una cuadricula de
 * {@code ancho} x {@code alto} casillas en la que se colocan sus mesas y sus elementos fijos.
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
}
