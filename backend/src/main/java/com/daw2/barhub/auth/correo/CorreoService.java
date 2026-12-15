package com.daw2.barhub.auth.correo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;

/**
 * Envio de correos de texto. En local van a Mailpit (que los captura y no los entrega); en
 * produccion, al SMTP configurado con SPRING_MAIL_HOST y compania.
 *
 * <p>Es asincrono: la respuesta de la API no espera al SMTP, y asi "recuperar contrasena" tarda
 * lo mismo exista o no la cuenta (no se puede averiguar por el tiempo de respuesta).
 */
@Slf4j
@Service
public class CorreoService {

    /** Servidores que capturan los correos sin entregarlos (Mailpit en Docker o en local). */
    private static final Set<String> DE_PRUEBA = Set.of("mailpit", "localhost", "127.0.0.1");

    private final ObjectProvider<JavaMailSender> remitente;
    private final String desde;
    private final String servidor;
    private final int puerto;
    private final boolean cifrado;
    private final String urlPublica;

    public CorreoService(ObjectProvider<JavaMailSender> remitente,
                         @Value("${app.correo.remitente:BarHub <no-responder@barhub.local>}") String desde,
                         @Value("${spring.mail.host:}") String servidor,
                         @Value("${spring.mail.port:25}") int puerto,
                         @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}") boolean starttls,
                         @Value("${spring.mail.properties.mail.smtp.ssl.enable:false}") boolean ssl,
                         @Value("${app.url-publica:http://localhost}") String urlPublica) {
        this.remitente = remitente;
        this.desde = desde;
        this.servidor = servidor.strip();
        this.puerto = puerto;
        this.cifrado = starttls || ssl;
        this.urlPublica = urlPublica;
    }

    /** Como esta configurado el correo, para el administrador (sin usuario ni contrasena). */
    public record Estado(String servidor, int puerto, boolean real, boolean cifrado, String remitente) {
    }

    public Estado estado() {
        return new Estado(servidor.isEmpty() ? null : servidor, puerto, esReal(), cifrado, desde);
    }

    /** Si los correos salen de verdad: hay servidor y no es Mailpit. */
    public boolean esReal() {
        return !servidor.isEmpty() && !DE_PRUEBA.contains(servidor.toLowerCase());
    }

    /**
     * Envia un correo de prueba y espera al servidor: sin error, el SMTP lo ha aceptado. Devuelve el
     * motivo si no se ha podido (sin servidor, autenticacion, conexion...).
     */
    public Optional<String> probar(String para) {
        JavaMailSender servidorCorreo = remitente.getIfAvailable();
        if (servidorCorreo == null) {
            return Optional.of("No hay servidor de correo configurado (MAIL_HOST).");
        }
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(desde);
        mensaje.setTo(para);
        mensaje.setSubject("Correo de prueba de BarHub");
        mensaje.setText("Si lees esto, los correos de BarHub salen bien: confirmación de cuentas, recuperación de "
                + "contraseñas y avisos.\n\nRevisa que no haya llegado a la carpeta de correo no deseado.");
        try {
            servidorCorreo.send(mensaje);
            log.info("Correo de prueba aceptado por {}", servidor);
            return Optional.empty();
        } catch (MailException e) {
            log.error("No se pudo enviar el correo «{}»: {}", mensaje.getSubject(), e.getMessage());
            return Optional.of(e.getMostSpecificCause().getMessage() != null
                    ? e.getMostSpecificCause().getMessage() : e.getMessage());
        }
    }

    /** Al arrancar, avisa en el log si en produccion los correos no van a salir o van sin cifrar. */
    @EventListener(ApplicationReadyEvent.class)
    public void comprobarAlArrancar() {
        comprobar(urlPublica);
    }

    void comprobar(String url) {
        boolean produccion = url != null && url.startsWith("https://");
        if (produccion && !esReal()) {
            log.warn("Correo: los correos se quedan en {} y no llegan a nadie. Pon el SMTP real (MAIL_HOST...), ver docs/correo.md",
                    servidor.isEmpty() ? "ningún servidor" : servidor);
        } else if (esReal() && !cifrado) {
            log.warn("Correo: el SMTP {} va sin cifrar (MAIL_STARTTLS o MAIL_SSL): la contraseña y los correos viajan en claro", servidor);
        }
    }

    @Async
    public void enviar(String para, String asunto, String texto) {
        JavaMailSender servidor = remitente.getIfAvailable();
        if (servidor == null) {
            log.warn("Sin servidor de correo (spring.mail.host): no se envía «{}»", asunto);
            return;
        }
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(desde);
        mensaje.setTo(para);
        mensaje.setSubject(asunto);
        mensaje.setText(texto);
        try {
            servidor.send(mensaje);
        } catch (MailException e) {
            // El destinatario no se escribe en el log: es un dato personal
            log.error("No se pudo enviar el correo «{}»: {}", asunto, e.getMessage());
        }
    }
}
