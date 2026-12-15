package com.daw2.barhub.factura;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Ultimo numero usado en cada serie (T2026, R2026): la numeracion es correlativa y sin huecos. */
@Entity
@Table(name = "contadores_facturas")
@Getter
@Setter
@NoArgsConstructor
public class ContadorFacturas {

    @Id
    @Column(length = 10)
    private String serie;

    @Column(nullable = false)
    private long ultimo;

    ContadorFacturas(String serie) {
        this.serie = serie;
    }
}
