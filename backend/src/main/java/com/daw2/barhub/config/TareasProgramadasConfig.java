package com.daw2.barhub.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activa las tareas programadas: el latido del tiempo real, el cierre de turnos olvidados y las
 * limpiezas nocturnas de sesiones, enlaces de correo y auditoria. Los tests las desactivan con
 * {@code app.tareas-programadas: false} y llaman a cada tarea directamente; asi no se disparan solas
 * mientras se apaga el contexto, con la base de datos de pruebas ya borrada.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.tareas-programadas", havingValue = "true", matchIfMissing = true)
public class TareasProgramadasConfig {
}
