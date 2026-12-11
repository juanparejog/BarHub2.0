package com.daw2.barhub.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;

/**
 * Hibernate creo {@code pedidos.estado} y {@code pedidos.estado_pago} como ENUM nativo de MariaDB, y
 * ddl-auto: update no cambia columnas existentes: guardar un pedido CANCELADO o un pago DEVUELTO
 * fallaria. Al arrancar, cada columna que siga siendo ENUM pasa a VARCHAR (los valores guardados se
 * conservan); la entidad ya la declara VARCHAR para las bases nuevas. En H2 y en bases ya
 * actualizadas no hace nada. Mismo caso que {@link EsquemaTokensCorreo}.
 */
@Slf4j
@Component
@Order(0)
public class EsquemaEstadosPedido implements CommandLineRunner {

    /** Tabla, columna y tipo nuevo. */
    record Columna(String tabla, String columna, String tipo) {
    }

    static final List<Columna> COLUMNAS = List.of(
            new Columna("pedidos", "estado", "VARCHAR(30) NOT NULL"),
            new Columna("pedidos", "estado_pago", "VARCHAR(20) NOT NULL"));

    private static final String CONSULTA = "SELECT DATA_TYPE FROM information_schema.COLUMNS "
            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";

    private final DataSource dataSource;

    public EsquemaEstadosPedido(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(String... args) throws SQLException {
        try (Connection conexion = dataSource.getConnection()) {
            String producto = conexion.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT);
            if (!producto.contains("mariadb") && !producto.contains("mysql")) {
                return;
            }
            for (Columna c : COLUMNAS) {
                if (esEnum(conexion, c)) {
                    try (Statement sentencia = conexion.createStatement()) {
                        // Nombres fijos de esta clase, no datos de fuera
                        sentencia.execute("ALTER TABLE " + c.tabla() + " MODIFY " + c.columna() + " " + c.tipo());
                    }
                    log.info("Columna {}.{} convertida de ENUM a {}", c.tabla(), c.columna(), c.tipo());
                }
            }
        }
    }

    private static boolean esEnum(Connection conexion, Columna c) throws SQLException {
        try (PreparedStatement consulta = conexion.prepareStatement(CONSULTA)) {
            consulta.setString(1, c.tabla());
            consulta.setString(2, c.columna());
            try (ResultSet fila = consulta.executeQuery()) {
                return fila.next() && "enum".equalsIgnoreCase(fila.getString(1));
            }
        }
    }
}
