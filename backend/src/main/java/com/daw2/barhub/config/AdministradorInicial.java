package com.daw2.barhub.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Administrador de un bar nuevo, sin datos de demostracion. Con APP_ADMIN_INICIAL_CLAVE definida y sin
 * ningun administrador en la base de datos, lo crea al arrancar con APP_ADMIN_INICIAL_USUARIO y
 * APP_ADMIN_INICIAL_CORREO. Si ya hay uno no hace nada, asi que la variable se puede quitar del .env
 * despues del primer arranque (el script de alta de bares lo hace solo).
 */
@Slf4j
@Component
@Order(3)
public class AdministradorInicial implements CommandLineRunner {

    /** Como en el registro de clientes no basta: es la cuenta que lo puede todo en el local. */
    static final int LARGO_MINIMO = 12;

    private final CreadorAdministrador creador;
    private final String usuario;
    private final String correo;
    private final String clave;

    public AdministradorInicial(CreadorAdministrador creador,
                                @Value("${app.admin-inicial.usuario:admin}") String usuario,
                                @Value("${app.admin-inicial.correo:}") String correo,
                                @Value("${app.admin-inicial.clave:}") String clave) {
        this.creador = creador;
        this.usuario = usuario == null ? "" : usuario.strip();
        this.correo = correo == null ? "" : correo.strip();
        this.clave = clave == null ? "" : clave;
    }

    @Override
    public void run(String... args) {
        if (clave.isEmpty()) {
            return;
        }
        if (creador.hayAdministrador()) {
            log.info("Administrador inicial: ya hay un administrador, no se crea otro "
                    + "(APP_ADMIN_INICIAL_CLAVE se puede quitar del .env).");
            return;
        }
        if (clave.length() < LARGO_MINIMO || usuario.isEmpty() || usuario.length() > 20
                || !correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || correo.length() > 50) {
            log.warn("Administrador inicial: no se crea. Hacen falta APP_ADMIN_INICIAL_USUARIO (hasta 20 caracteres), "
                    + "APP_ADMIN_INICIAL_CORREO (un correo de hasta 50) y APP_ADMIN_INICIAL_CLAVE (minimo {} caracteres).",
                    LARGO_MINIMO);
            return;
        }
        creador.crear(usuario, correo, clave, "Administrador", "Local");
        log.info("Administrador inicial '{}' creado.", usuario);
    }
}
