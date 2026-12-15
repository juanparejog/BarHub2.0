package com.daw2.barhub.auth.correo;

import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.model.dto.ErrorDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * El correo de la aplicacion visto por el administrador: si sale de verdad (SMTP real) o se queda en
 * Mailpit, y un correo de prueba a su propia direccion para comprobar el SMTP sin esperar a que alguien
 * se registre.
 */
@RestController
@RequestMapping("/correo")
public class CorreoController {

    /** Una prueba cada 30 segundos: es para comprobar el SMTP, no para mandar correos. */
    static final Duration ENTRE_PRUEBAS = Duration.ofSeconds(30);

    private final CorreoService correo;
    private final UserRepository usuarios;
    private final Clock reloj;
    private Instant ultimaPrueba = Instant.EPOCH;

    public CorreoController(CorreoService correo, UserRepository usuarios, Clock reloj) {
        this.correo = correo;
        this.usuarios = usuarios;
        this.reloj = reloj;
    }

    @GetMapping("/estado")
    public CorreoService.Estado estado() {
        return correo.estado();
    }

    /** Envia un correo de prueba al administrador que lo pide y dice si el SMTP lo ha aceptado. */
    @PostMapping("/prueba")
    public ResponseEntity<?> prueba(Authentication authentication) {
        String para = usuarios.findByUsername(authentication.getName()).map(u -> u.getEmail()).orElse(null);
        if (para == null || para.isBlank()) {
            return ResponseEntity.badRequest().body(ErrorDto.from("Tu cuenta no tiene correo: ponlo en tu perfil."));
        }
        synchronized (this) {
            Instant ahora = reloj.instant();
            if (ahora.isBefore(ultimaPrueba.plus(ENTRE_PRUEBAS))) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ErrorDto.from("Espera unos segundos antes de mandar otra prueba."));
            }
            ultimaPrueba = ahora;
        }
        Optional<String> error = correo.probar(para);
        if (error.isPresent()) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(ErrorDto.from("El servidor de correo no lo ha aceptado: " + error.get()));
        }
        return ResponseEntity.ok(Map.of("enviadoA", para, "real", correo.esReal()));
    }
}
