package com.daw2.barhub.factura;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;

/**
 * Como va el envio a la AEAT, en una sola fila: cuando se puede volver a enviar (la espera que marca la
 * AEAT en cada respuesta, o la de los reintentos tras un fallo) y el ultimo fallo. Se guarda en la base de
 * datos para respetar la espera aunque el backend se reinicie.
 */
@Entity
@Table(name = "envio_aeat")
@Getter
@Setter
@NoArgsConstructor
public class EstadoEnvioAeat {

    static final long FILA_UNICA = 1L;

    @Id
    private Long id = FILA_UNICA;

    @Column(name = "siguiente_envio")
    private Instant siguienteEnvio;

    @ColumnDefault("0")
    @Column(name = "fallos_seguidos", nullable = false)
    private int fallosSeguidos;

    @Column(name = "ultimo_error", length = 1500)
    private String ultimoError;

    @Column(name = "ultimo_envio")
    private Instant ultimoEnvio;

    @Column(name = "ultimo_csv", length = 30)
    private String ultimoCsv;
}
