package com.daw2.barhub.factura;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Optional;

/**
 * El servicio VERI*FACTU por HTTPS con el certificado electronico del bar (PKCS#12, el que exporta el
 * navegador o la FNMT como .p12/.pfx). La AEAT identifica a quien envia por ese certificado: tiene que
 * ser el del titular del local o el de alguien a quien haya apoderado.
 */
@Component
public class ClienteAeatHttp implements ClienteAeat {

    /** Remision voluntaria de sistemas VERI*FACTU, con certificado de persona o de representante. */
    static final String PRUEBAS = "https://prewww1.aeat.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP";
    static final String REAL = "https://www1.agenciatributaria.gob.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP";

    private static final Duration CONEXION = Duration.ofSeconds(30);
    private static final Duration RESPUESTA = Duration.ofMinutes(2);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.of("Europe/Madrid"));

    private final URI destino;
    private final Path certificado;
    private final char[] clave;
    private final Clock reloj;

    /** El certificado leido y cuando se modifico el fichero: si se cambia (renovacion), se vuelve a leer. */
    private record Cargado(long modificado, SSLContext contexto, X509Certificate cert) {
    }

    private Cargado cargado;

    public ClienteAeatHttp(@Value("${app.facturas.entorno:pruebas}") String entorno,
                           @Value("${app.facturas.envio.url:}") String url,
                           @Value("${app.facturas.certificado.archivo:/run/barhub/certificado/certificado.p12}") String certificado,
                           @Value("${app.facturas.certificado.clave:}") String clave,
                           Clock reloj) {
        String elegido = url.isBlank() ? ("real".equalsIgnoreCase(entorno.strip()) ? REAL : PRUEBAS) : url.strip();
        this.destino = URI.create(elegido);
        this.certificado = Path.of(certificado);
        this.clave = clave.toCharArray();
        this.reloj = reloj;
    }

    @Override
    public String destino() {
        return destino.toString();
    }

    @Override
    public Optional<String> problema() {
        if (!"https".equalsIgnoreCase(destino.getScheme())) {
            // Solo para pruebas locales contra un servidor simulado
            return Optional.empty();
        }
        try {
            X509Certificate cert = contexto().cert();
            if (cert.getNotAfter().toInstant().isBefore(reloj.instant())) {
                return Optional.of("El certificado electrónico caducó el " + DIA.format(cert.getNotAfter().toInstant())
                        + ": hay que renovarlo.");
            }
            return Optional.empty();
        } catch (IOException e) {
            return Optional.of(e.getMessage());
        }
    }

    @Override
    public String enviar(String peticion) throws IOException {
        HttpClient.Builder cliente = HttpClient.newBuilder().connectTimeout(CONEXION);
        if ("https".equalsIgnoreCase(destino.getScheme())) {
            cliente.sslContext(contexto().contexto());
        }
        HttpRequest pedir = HttpRequest.newBuilder(destino)
                .timeout(RESPUESTA)
                .header("Content-Type", "text/xml; charset=UTF-8")
                .header("SOAPAction", "\"\"")
                .POST(HttpRequest.BodyPublishers.ofString(peticion, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> respuesta;
        try (HttpClient http = cliente.build()) {
            respuesta = http.send(pedir, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Envío interrumpido", e);
        }
        String cuerpo = respuesta.body() == null ? "" : respuesta.body();
        // Un SOAP Fault llega con 500; cualquier otra cosa (502 de un proxy, pagina de error) es un fallo
        if ((respuesta.statusCode() == 200 || respuesta.statusCode() == 500) && cuerpo.contains("Envelope")) {
            return cuerpo;
        }
        throw new IOException("La AEAT ha contestado HTTP " + respuesta.statusCode() + " sin una respuesta del servicio");
    }

    private synchronized Cargado contexto() throws IOException {
        if (!Files.isReadable(certificado)) {
            throw new IOException("Falta el certificado electrónico del local: no se puede leer " + certificado + ".");
        }
        long modificado = Files.getLastModifiedTime(certificado).toMillis();
        if (cargado != null && cargado.modificado() == modificado) {
            return cargado;
        }
        try (InputStream entrada = Files.newInputStream(certificado)) {
            KeyStore almacen = KeyStore.getInstance("PKCS12");
            almacen.load(entrada, clave);
            X509Certificate cert = null;
            for (String alias : Collections.list(almacen.aliases())) {
                if (almacen.isKeyEntry(alias) && almacen.getCertificate(alias) instanceof X509Certificate x) {
                    cert = x;
                    break;
                }
            }
            if (cert == null) {
                throw new IOException("El certificado " + certificado + " no lleva la clave privada: expórtalo con ella.");
            }
            KeyManagerFactory claves = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            claves.init(almacen, clave);
            SSLContext contexto = SSLContext.getInstance("TLS");
            contexto.init(claves.getKeyManagers(), null, null);
            cargado = new Cargado(modificado, contexto, cert);
            return cargado;
        } catch (GeneralSecurityException | IOException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("El certificado")) {
                throw (IOException) e;
            }
            throw new IOException("No se puede abrir el certificado " + certificado
                    + " (¿clave APP_FACTURAS_CERTIFICADO_CLAVE incorrecta?): " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Instant> caducidadCertificado() {
        if (!"https".equalsIgnoreCase(destino.getScheme())) {
            return Optional.empty();
        }
        try {
            return Optional.of(contexto().cert().getNotAfter().toInstant());
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
