package com.daw2.barhub.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/**
 * Antes del catalogo de ingredientes, cada producto guardaba el nombre de los suyos en
 * {@code producto_ingredientes.nombre}. Ahora apunta a {@code ingredientes} por {@code ingrediente_id}
 * (ddl-auto: update ya ha creado la tabla y la columna). Al arrancar, si la columna vieja sigue ahi,
 * cada nombre pasa al catalogo una sola vez (sin distinguir mayusculas: «Cebolla» y «cebolla» son el
 * mismo), cada fila apunta al suyo y la columna vieja se quita. Si alguna fila se quedara sin el suyo,
 * la columna no se quita y se avisa en el registro. En bases nuevas o ya convertidas no hace nada.
 */
@Slf4j
@Component
@Order(0)
public class EsquemaIngredientes implements CommandLineRunner {

    private static final String TABLA = "producto_ingredientes";
    private static final String COLUMNA_VIEJA = "nombre";

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public EsquemaIngredientes(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) throws SQLException {
        if (!tieneColumnaVieja()) {
            return;
        }
        List<String> nombres = jdbc.queryForList("SELECT DISTINCT " + COLUMNA_VIEJA + " FROM " + TABLA
                + " WHERE ingrediente_id IS NULL AND " + COLUMNA_VIEJA + " IS NOT NULL", String.class);
        int nuevos = 0;
        for (String nombre : nombres) {
            String limpio = nombre.strip().replaceAll("\\s+", " ");
            if (limpio.isEmpty()) {
                continue;
            }
            Long id = buscar(limpio);
            if (id == null) {
                jdbc.update("INSERT INTO ingredientes (nombre, estado, created_at, updated_at) "
                        + "VALUES (?, 'DISPONIBLE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", limpio);
                id = buscar(limpio);
                nuevos++;
            }
            jdbc.update("UPDATE " + TABLA + " SET ingrediente_id = ? WHERE ingrediente_id IS NULL AND "
                    + COLUMNA_VIEJA + " = ?", id, nombre);
        }
        Integer sinCatalogo = jdbc.queryForObject("SELECT COUNT(*) FROM " + TABLA + " WHERE ingrediente_id IS NULL",
                Integer.class);
        if (sinCatalogo != null && sinCatalogo > 0) {
            log.warn("Ingredientes: {} filas de {} siguen sin ingrediente del catalogo; no se quita la columna {}",
                    sinCatalogo, TABLA, COLUMNA_VIEJA);
            return;
        }
        // Nombres fijos de esta clase, no datos de fuera
        jdbc.execute("ALTER TABLE " + TABLA + " DROP COLUMN " + COLUMNA_VIEJA);
        log.info("Ingredientes: {} nombres pasados al catalogo ({} nuevos) y columna {}.{} quitada",
                nombres.size(), nuevos, TABLA, COLUMNA_VIEJA);
    }

    /** El id del ingrediente con este nombre, sin distinguir mayusculas; null si no esta. */
    private Long buscar(String nombre) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM ingredientes WHERE LOWER(nombre) = LOWER(?) ORDER BY id",
                Long.class, nombre);
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** MariaDB guarda los nombres en minusculas y H2 en mayusculas: se mira de las dos formas. */
    private boolean tieneColumnaVieja() throws SQLException {
        try (Connection conexion = dataSource.getConnection()) {
            DatabaseMetaData datos = conexion.getMetaData();
            for (String tabla : List.of(TABLA, TABLA.toUpperCase(Locale.ROOT))) {
                for (String columna : List.of(COLUMNA_VIEJA, COLUMNA_VIEJA.toUpperCase(Locale.ROOT))) {
                    try (ResultSet fila = datos.getColumns(conexion.getCatalog(), null, tabla, columna)) {
                        if (fila.next()) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }
}
