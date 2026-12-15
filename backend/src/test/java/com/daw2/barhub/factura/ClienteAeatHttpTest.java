package com.daw2.barhub.factura;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** El canal con la AEAT: la direccion de cada entorno, el certificado y lo que se acepta como respuesta. */
class ClienteAeatHttpTest {

    private static final Clock RELOJ = Clock.systemUTC();

    @TempDir
    Path carpeta;

    private HttpServer servidor;

    @AfterEach
    void parar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private ClienteAeatHttp cliente(String entorno, String url, Path certificado, String clave, Clock reloj) {
        return new ClienteAeatHttp(entorno, url, certificado.toString(), clave, reloj);
    }

    /** Un certificado con su clave privada en PKCS#12, como el que exporta la FNMT. */
    private Path certificado(String clave) throws Exception {
        Path p12 = carpeta.resolve("certificado.p12");
        Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "bar", "-keyalg", "RSA", "-keysize", "2048", "-validity", "30",
                "-dname", "CN=Bar de prueba", "-storetype", "PKCS12", "-keystore", p12.toString(),
                "-storepass", clave, "-keypass", clave).redirectErrorStream(true).start();
        assertThat(keytool.waitFor()).as(new String(keytool.getInputStream().readAllBytes())).isZero();
        return p12;
    }

    @Test
    void cadaEntornoTieneSuDireccion() {
        Path nada = carpeta.resolve("no.p12");
        assertThat(cliente("pruebas", "", nada, "", RELOJ).destino())
                .isEqualTo("https://prewww1.aeat.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP");
        assertThat(cliente("real", "", nada, "", RELOJ).destino())
                .isEqualTo("https://www1.agenciatributaria.gob.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP");
        assertThat(cliente("real", "https://www10.agenciatributaria.gob.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP",
                nada, "", RELOJ).destino()).startsWith("https://www10.");
    }

    @Test
    void sinCertificadoOConOtraClaveNoSePuedeEnviar() throws Exception {
        assertThat(cliente("pruebas", "", carpeta.resolve("no.p12"), "", RELOJ).problema())
                .hasValueSatisfying(p -> assertThat(p).startsWith("Falta el certificado electrónico del local"));
        Path p12 = certificado("clave-buena");
        assertThat(cliente("pruebas", "", p12, "otra", RELOJ).problema())
                .hasValueSatisfying(p -> assertThat(p).contains("APP_FACTURAS_CERTIFICADO_CLAVE"));

        ClienteAeatHttp bueno = cliente("pruebas", "", p12, "clave-buena", RELOJ);
        assertThat(bueno.problema()).isEmpty();
        assertThat(bueno.caducidadCertificado()).hasValueSatisfying(c -> assertThat(c).isAfter(Instant.now()));
        // Dentro de un año ya ha caducado
        Clock despues = Clock.fixed(Instant.now().plusSeconds(365L * 24 * 3600), ZoneOffset.UTC);
        assertThat(cliente("pruebas", "", p12, "clave-buena", despues).problema())
                .hasValueSatisfying(p -> assertThat(p).startsWith("El certificado electrónico caducó el"));
    }

    private String servir(int estado, String cuerpo, AtomicReference<String> recibido) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/ws", intercambio -> {
            recibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
                    + "|" + intercambio.getRequestHeaders().getFirst("Content-Type"));
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, bytes.length);
            try (OutputStream salida = intercambio.getResponseBody()) {
                salida.write(bytes);
            }
        });
        servidor.start();
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/ws";
    }

    @Test
    void enviaElXmlYDevuelveLaRespuestaOElSoapFault() throws Exception {
        AtomicReference<String> recibido = new AtomicReference<>();
        String respuesta = AeatSimulada.respuesta("Correcto", 60, "A-1");
        ClienteAeatHttp cliente = cliente("pruebas", servir(200, respuesta, recibido), carpeta.resolve("no.p12"), "", RELOJ);

        assertThat(cliente.enviar("<peticion/>")).isEqualTo(respuesta);
        assertThat(recibido.get()).isEqualTo("<peticion/>|text/xml; charset=UTF-8");

        parar();
        String fallo = AeatSimulada.fallo("Server", "Error interno");
        cliente = cliente("pruebas", servir(500, fallo, recibido), carpeta.resolve("no.p12"), "", RELOJ);
        assertThat(cliente.enviar("<peticion/>")).isEqualTo(fallo);
    }

    @Test
    void unaPaginaDeErrorEsUnFalloParaReintentar() throws Exception {
        ClienteAeatHttp cliente = cliente("pruebas", servir(502, "<html>Bad gateway</html>", new AtomicReference<>()),
                carpeta.resolve("no.p12"), "", RELOJ);
        assertThatThrownBy(() -> cliente.enviar("<peticion/>")).isInstanceOf(IOException.class)
                .hasMessageContaining("HTTP 502");
        Files.deleteIfExists(carpeta.resolve("no.p12"));
    }
}
