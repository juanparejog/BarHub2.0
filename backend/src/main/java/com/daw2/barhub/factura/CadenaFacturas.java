package com.daw2.barhub.factura;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * El final de la cadena de registros: una sola fila que se bloquea mientras se genera un registro, asi
 * dos cobros a la vez no cogen la misma huella anterior ni el mismo numero.
 */
@Entity
@Table(name = "cadena_facturas")
@Getter
@Setter
@NoArgsConstructor
public class CadenaFacturas {

    static final long FILA_UNICA = 1L;

    @Id
    private Long id = FILA_UNICA;

    @Column(name = "ultimo_registro_id")
    private Long ultimoRegistroId;

    @Column(name = "ultima_huella", length = 64)
    private String ultimaHuella;

    @Column(name = "ultimo_nif", length = 9)
    private String ultimoNif;

    @Column(name = "ultimo_num_serie", length = 60)
    private String ultimoNumSerie;

    @Column(name = "ultima_fecha")
    private LocalDate ultimaFecha;

    @Column(name = "ultima_fecha_hora_huso", length = 25)
    private String ultimaFechaHoraHuso;

    /**
     * Numero de instalacion de esta copia de BarHub para la AEAT (SistemaInformatico): se fija al enviar
     * por primera vez y no cambia; una copia de seguridad restaurada sigue siendo la misma instalacion.
     */
    @Column(name = "numero_instalacion", length = 40)
    private String numeroInstalacion;
}
