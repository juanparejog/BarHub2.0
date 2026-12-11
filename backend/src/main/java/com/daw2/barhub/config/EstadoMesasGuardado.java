package com.daw2.barhub.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ocupada ya no se guarda: una mesa esta ocupada mientras tiene la cuenta abierta (ver CuentaService).
 * Al arrancar, las mesas que se pusieron Ocupadas a mano antes de las cuentas pasan a Disponibles; en
 * una base ya actualizada no cambia ninguna fila.
 */
@Slf4j
@Component
@Order(1)
public class EstadoMesasGuardado implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    public EstadoMesasGuardado(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        int filas = jdbc.update("UPDATE mesas SET estado = 'DISPONIBLE' WHERE estado = 'OCUPADA'");
        if (filas > 0) {
            log.info("{} mesas puestas Ocupadas a mano pasan a Disponibles: ahora las ocupa su cuenta", filas);
        }
    }
}
