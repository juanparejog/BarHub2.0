package com.daw2.barhub.config;

import com.daw2.barhub.ajustes.AjustesLocalService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Bar en piloto (APP_PILOTO=true, lo pone {@code bar.sh alta ... --piloto}): la primera vez que arranca se
 * guardan sus ajustes con todo lo de cobrar y facturar apagado, antes de crear el administrador. Si el bar
 * ya tiene ajustes no se toca nada, asi que lo que cambie el administrador se respeta en cada arranque.
 */
@Slf4j
@Component
@Order(1)
@ConditionalOnProperty(name = "app.piloto.activo", havingValue = "true")
public class AjustesDelPiloto implements CommandLineRunner {

    static final String NOMBRE_POR_DEFECTO = "Mi bar";
    /** El de la columna del nombre en ajustes_local. */
    static final int LARGO_NOMBRE = 80;

    private final AjustesLocalService ajustes;
    private final String nombre;

    public AjustesDelPiloto(AjustesLocalService ajustes, @Value("${app.piloto.nombre:}") String nombre) {
        this.ajustes = ajustes;
        String limpio = nombre == null ? "" : nombre.strip();
        if (limpio.isEmpty()) {
            limpio = NOMBRE_POR_DEFECTO;
        }
        this.nombre = limpio.length() > LARGO_NOMBRE ? limpio.substring(0, LARGO_NOMBRE) : limpio;
    }

    @Override
    public void run(String... args) {
        if (ajustes.prepararPiloto(nombre)) {
            log.info("Bar en piloto: ajustes de '{}' preparados, sin caja, facturas ni cuentas de cliente.", nombre);
        } else {
            log.info("Bar en piloto: ya tiene ajustes, no se tocan.");
        }
    }
}
