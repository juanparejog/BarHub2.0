package com.daw2.barhub.auth.correo;

import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El estado del SMTP, el correo de prueba y el aviso al arrancar si en produccion no sale el correo. */
@ExtendWith(OutputCaptureExtension.class)
class CorreoServiceTest {

    @SuppressWarnings("unchecked")
    private static CorreoService correo(JavaMailSender servidor, String host, boolean starttls, boolean ssl) {
        ObjectProvider<JavaMailSender> proveedor = mock(ObjectProvider.class);
        when(proveedor.getIfAvailable()).thenReturn(servidor);
        return new CorreoService(proveedor, "Bar Pepe <no-responder@barpepe.es>", host, 587, starttls, ssl, "https://barpepe.es");
    }

    @Test
    void distingueMailpitDeUnSmtpReal() {
        assertThat(correo(null, "mailpit", false, false).estado())
                .isEqualTo(new CorreoService.Estado("mailpit", 587, false, false, "Bar Pepe <no-responder@barpepe.es>"));
        assertThat(correo(null, "", false, false).estado().real()).isFalse();
        CorreoService.Estado real = correo(null, "smtp.proveedor.es", true, false).estado();
        assertThat(real.real()).isTrue();
        assertThat(real.cifrado()).isTrue();
        assertThat(correo(null, "smtp.proveedor.es", false, true).estado().cifrado()).isTrue();
    }

    @Test
    void enProduccionAvisaSiLosCorreosNoSalenOVanSinCifrar(CapturedOutput salida) {
        correo(null, "mailpit", false, false).comprobar("https://barpepe.es");
        assertThat(salida).contains("los correos se quedan en mailpit y no llegan a nadie");
        correo(null, "smtp.proveedor.es", false, false).comprobar("https://barpepe.es");
        assertThat(salida).contains("va sin cifrar");
    }

    @Test
    void enLocalConMailpitNoAvisa(CapturedOutput salida) {
        correo(null, "mailpit", false, false).comprobar("http://localhost");
        correo(null, "smtp.proveedor.es", true, false).comprobar("https://barpepe.es");
        assertThat(salida).doesNotContain("Correo:");
    }

    @Test
    void laPruebaDiceSiElServidorLaAceptaYPorQueNo() {
        assertThat(correo(null, "", false, false).probar("admin@barpepe.es"))
                .hasValue("No hay servidor de correo configurado (MAIL_HOST).");

        JavaMailSender servidor = mock(JavaMailSender.class);
        assertThat(correo(servidor, "smtp.proveedor.es", true, false).probar("admin@barpepe.es")).isEmpty();
        verify(servidor).send(any(SimpleMailMessage.class));

        doThrow(new MailAuthenticationException("535 Authentication failed")).when(servidor).send(any(SimpleMailMessage.class));
        assertThat(correo(servidor, "smtp.proveedor.es", true, false).probar("admin@barpepe.es"))
                .hasValue("535 Authentication failed");
    }

    @Test
    void elAdministradorSeMandaUnaPruebaYNoMasDeUnaCada30Segundos() {
        CorreoService correo = mock(CorreoService.class);
        when(correo.probar("admin@barpepe.es")).thenReturn(Optional.empty(), Optional.of("Connection refused"));
        UserRepository usuarios = mock(UserRepository.class);
        User admin = new User();
        admin.setUsername("admin");
        admin.setEmail("admin@barpepe.es");
        when(usuarios.findByUsername("admin")).thenReturn(Optional.of(admin));
        Clock[] reloj = {Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC)};
        CorreoController controlador = new CorreoController(correo, usuarios, new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zona) {
                return this;
            }

            @Override
            public Instant instant() {
                return reloj[0].instant();
            }
        });
        var sesion = new UsernamePasswordAuthenticationToken("admin", null);

        assertThat(controlador.prueba(sesion).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(controlador.prueba(sesion).getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        reloj[0] = Clock.offset(reloj[0], CorreoController.ENTRE_PRUEBAS);
        assertThat(controlador.prueba(sesion).getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
