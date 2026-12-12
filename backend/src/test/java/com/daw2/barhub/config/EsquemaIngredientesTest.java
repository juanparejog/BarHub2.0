package com.daw2.barhub.config;

import com.daw2.barhub.auth.correo.CorreoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Una base de antes del catalogo (con el nombre del ingrediente en cada producto) pasa sola al
 * catalogo al arrancar, sin repetir nombres, y pierde la columna vieja. Se prepara a mano en H2 y se
 * borra al terminar.
 */
@SpringBootTest
class EsquemaIngredientesTest {

    @Autowired
    private EsquemaIngredientes esquema;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private CorreoService correo;

    @Test
    void losNombresDeCadaProductoPasanAlCatalogoUnaSolaVez() throws Exception {
        jdbc.execute("ALTER TABLE producto_ingredientes ADD COLUMN nombre VARCHAR(40)");
        try {
            jdbc.update("INSERT INTO ingredientes (nombre, estado, created_at, updated_at) VALUES ('Huevo esquema', 'AGOTADO', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            jdbc.update("INSERT INTO productos (nombre, precio, tipo_producto, agotado, created_at, updated_at) VALUES ('Tortilla esquema', 4, 'TAPA', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            jdbc.update("INSERT INTO productos (nombre, precio, tipo_producto, agotado, created_at, updated_at) VALUES ('Gazpacho esquema', 3, 'TAPA', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            Long tortilla = jdbc.queryForObject("SELECT id FROM productos WHERE nombre = 'Tortilla esquema'", Long.class);
            Long gazpacho = jdbc.queryForObject("SELECT id FROM productos WHERE nombre = 'Gazpacho esquema'", Long.class);
            String fila = "INSERT INTO producto_ingredientes (producto_id, orden, nombre, quitable) VALUES (?, ?, ?, ?)";
            jdbc.update(fila, tortilla, 0, "huevo esquema", false);
            jdbc.update(fila, tortilla, 1, "Cebolla esquema", true);
            jdbc.update(fila, gazpacho, 0, "cebolla  esquema", false);

            esquema.run();

            assertThat(jdbc.queryForList("SELECT nombre FROM ingredientes WHERE nombre LIKE '%esquema' ORDER BY nombre", String.class))
                    .containsExactly("Cebolla esquema", "Huevo esquema");
            List<Map<String, Object>> filas = jdbc.queryForList("SELECT pi.producto_id, i.nombre, pi.quitable "
                    + "FROM producto_ingredientes pi JOIN ingredientes i ON i.id = pi.ingrediente_id "
                    + "WHERE pi.producto_id IN (?, ?) ORDER BY pi.producto_id, pi.orden", tortilla, gazpacho);
            assertThat(filas).extracting(f -> f.get("NOMBRE") != null ? f.get("NOMBRE") : f.get("nombre"))
                    .containsExactly("Huevo esquema", "Cebolla esquema", "Cebolla esquema");
            // El estado que ya tenia el ingrediente del catalogo se respeta
            assertThat(jdbc.queryForObject("SELECT estado FROM ingredientes WHERE nombre = 'Huevo esquema'", String.class))
                    .isEqualTo("AGOTADO");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE LOWER(TABLE_NAME) = 'producto_ingredientes' AND LOWER(COLUMN_NAME) = 'nombre'", Integer.class))
                    .isZero();

            // Una segunda vez no hace nada
            esquema.run();
        } finally {
            jdbc.update("DELETE FROM producto_ingredientes WHERE producto_id IN "
                    + "(SELECT id FROM productos WHERE nombre LIKE '% esquema')");
            jdbc.update("DELETE FROM productos WHERE nombre LIKE '% esquema'");
            jdbc.update("DELETE FROM ingredientes WHERE nombre LIKE '% esquema'");
            Integer vieja = jdbc.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE LOWER(TABLE_NAME) = 'producto_ingredientes' AND LOWER(COLUMN_NAME) = 'nombre'", Integer.class);
            if (vieja != null && vieja > 0) {
                jdbc.execute("ALTER TABLE producto_ingredientes DROP COLUMN nombre");
            }
        }
    }
}
