package com.daw2.barhub.imagenes;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Imagenes que se suben desde la app (productos, fotos de perfil y fotos del local): solo jpg, png o
 * webp, comprobando la extension, el tipo y la firma del fichero; nombre propio con un sufijo
 * aleatorio y siempre dentro de su carpeta. El tamano maximo lo pone spring.servlet.multipart.
 */
@Slf4j
public final class ImagenesSubidas {

    private static final Set<String> EXTENSIONES = Set.of("jpg", "jpeg", "png", "webp");

    /** Nombre de una imagen guardada: sin rutas, con su extension. */
    public static final Pattern NOMBRE_VALIDO =
            Pattern.compile("^[a-z0-9](?:[a-z0-9_-]|\\.(?!(?:jpg|jpeg|png|webp)$)){0,100}\\.(?:jpg|jpeg|png|webp)$", Pattern.CASE_INSENSITIVE);

    private ImagenesSubidas() {
    }

    /** Un texto como prefijo de nombre de fichero: minusculas, sin tildes y solo letras, numeros y guiones. */
    public static String limpiar(String texto, String porDefecto) {
        if (texto == null || texto.isBlank()) {
            return porDefecto;
        }
        String limpio = Normalizer.normalize(texto.toLowerCase(Locale.ROOT).trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}", "")
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("(^-)|(-$)", "");
        if (limpio.length() > 60) {
            limpio = limpio.substring(0, 60).replaceAll("-$", "");
        }
        return limpio.isEmpty() ? porDefecto : limpio;
    }

    /**
     * Comprueba la imagen y la guarda en la carpeta como {@code prefijo-xxxxxxxx.ext}.
     *
     * @return el nombre del fichero guardado
     * @throws IllegalArgumentException si no es una imagen permitida
     */
    public static String guardar(MultipartFile file, Path carpeta, String prefijo) throws IOException {
        String original = file.getOriginalFilename();
        String extension = (original != null && original.contains("."))
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)
                : "";
        String tipo = file.getContentType();
        if (!EXTENSIONES.contains(extension) || tipo == null || !tipo.startsWith("image/")) {
            throw new IllegalArgumentException("Formato de imagen no permitido (jpg, png o webp)");
        }

        byte[] cabecera;
        try (InputStream in = file.getInputStream()) {
            cabecera = in.readNBytes(12);
        }
        if (!cabeceraCoincide(cabecera, extension)) {
            throw new IllegalArgumentException("El archivo no es una imagen valida");
        }

        // Sufijo aleatorio: no se pisan ficheros ni se sirve una imagen antigua desde la cache
        String nombreFinal = prefijo + "-" + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
        Files.createDirectories(carpeta);
        Path destino = carpeta.resolve(nombreFinal).normalize();
        if (!destino.startsWith(carpeta) || !NOMBRE_VALIDO.matcher(nombreFinal).matches()) {
            throw new IllegalArgumentException("Nombre de archivo no valido");
        }
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, destino, StandardCopyOption.REPLACE_EXISTING);
        }
        return nombreFinal;
    }

    /** Borra una imagen por nombre, solo si es un nombre valido y queda dentro de la carpeta. */
    public static void borrar(Path carpeta, String nombre) {
        if (nombre == null || nombre.isBlank() || !NOMBRE_VALIDO.matcher(nombre).matches()) {
            return;
        }
        Path ruta = carpeta.resolve(nombre).normalize();
        if (ruta.startsWith(carpeta)) {
            borrarFichero(ruta);
        }
    }

    /** Borra un fichero ya guardado (por ejemplo, si al final no se usa). Sin errores si no existe. */
    public static void borrarFichero(Path ruta) {
        if (ruta == null) {
            return;
        }
        try {
            if (Files.deleteIfExists(ruta)) {
                log.info("Imagen {} eliminada del disco.", ruta.getFileName());
            }
        } catch (IOException e) {
            log.warn("No se pudo borrar {}", ruta.getFileName(), e);
        }
    }

    /** Comprueba los primeros bytes (firma) del fichero segun la extension declarada. */
    static boolean cabeceraCoincide(byte[] h, String extension) {
        if (h.length < 12) {
            return false;
        }
        return switch (extension) {
            case "jpg", "jpeg" -> (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
            case "png" -> (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
            case "webp" -> h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            default -> false;
        };
    }
}
