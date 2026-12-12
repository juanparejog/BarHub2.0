package com.daw2.barhub.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Las mesas tienen un numero que se ve («Mesa 7») desde el plano de la sala (ddl-auto: update ya ha
 * creado la columna {@code mesas.numero}, vacia en las mesas de antes). Al arrancar, cada mesa sin
 * numero recibe su id, que es lo que salia hasta ahora en las comandas; si otra mesa ya lo lleva,
 * el siguiente al mas alto. En una base ya actualizada no cambia ninguna fila.
 */
@Slf4j
@Component
@Order(1)
public class NumerosDeMesa implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    public NumerosDeMesa(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        List<Long> sinNumero = jdbc.queryForList("SELECT id FROM mesas WHERE numero IS NULL ORDER BY id", Long.class);
        if (sinNumero.isEmpty()) {
            return;
        }
        Set<Integer> usados = new HashSet<>(jdbc.queryForList(
                "SELECT numero FROM mesas WHERE numero IS NOT NULL", Integer.class));
        int masAlto = usados.stream().mapToInt(Integer::intValue).max().orElse(0);
        for (Long id : sinNumero) {
            int numero;
            if (id <= Integer.MAX_VALUE && !usados.contains(id.intValue())) {
                numero = id.intValue();
            } else {
                numero = Math.max(masAlto, sinNumero.get(sinNumero.size() - 1).intValue()) + 1;
            }
            usados.add(numero);
            masAlto = Math.max(masAlto, numero);
            jdbc.update("UPDATE mesas SET numero = ? WHERE id = ?", numero, id);
        }
        log.info("{} mesas reciben su numero (el de su id, salvo que ya estuviera cogido)", sinNumero.size());
    }
}
