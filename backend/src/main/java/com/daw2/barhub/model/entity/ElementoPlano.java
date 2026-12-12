package com.daw2.barhub.model.entity;

import com.daw2.barhub.model.enums.TipoElementoPlano;
import com.daw2.barhub.tiemporeal.AvisoDeCambios;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Algo fijo del plano que no es una mesa (la barra, la puerta, una pared o una columna). No tiene
 * estado ni se toca desde la sala: solo ayuda a reconocer el local en el plano.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EntityListeners(AvisoDeCambios.class)
@Table(name = "elementos_plano")
public class ElementoPlano {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "zona_id", nullable = false)
    private Zona zona;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoElementoPlano tipo;

    /** Casilla de la esquina de arriba a la izquierda. */
    @Column(nullable = false)
    private int x;

    @Column(nullable = false)
    private int y;

    /** Casillas que ocupa sin girar. */
    @Column(nullable = false)
    private int ancho;

    @Column(nullable = false)
    private int alto;

    /** 0 o 90 grados: girado, el ancho y el alto se cambian. */
    @Column(nullable = false)
    private int giro;
}
