package com.daw2.barhub.imagenes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImagenesSubidasTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
    static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    @TempDir
    Path carpeta;

    @Test
    void guardaUnaImagenValidaConElPrefijoYUnSufijoAleatorio() throws Exception {
        String nombre = ImagenesSubidas.guardar(new MockMultipartFile("file", "foto.png", "image/png", PNG), carpeta, "logo");

        assertThat(nombre).matches("logo-[0-9a-f]{8}\\.png");
        assertThat(Files.readAllBytes(carpeta.resolve(nombre))).isEqualTo(PNG);
    }

    @Test
    void rechazaExtensionesTiposYFirmasQueNoCoinciden() {
        assertThatThrownBy(() -> ImagenesSubidas.guardar(
                new MockMultipartFile("file", "script.svg", "image/svg+xml", PNG), carpeta, "logo"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImagenesSubidas.guardar(
                new MockMultipartFile("file", "foto.png", "text/html", PNG), carpeta, "logo"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ImagenesSubidas.guardar(
                new MockMultipartFile("file", "foto.png", "image/png", JPG), carpeta, "logo"))
                .hasMessageContaining("no es una imagen");
        assertThatThrownBy(() -> ImagenesSubidas.guardar(
                new MockMultipartFile("file", "foto.jpg", "image/jpeg", "<html>".getBytes()), carpeta, "logo"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloBorraNombresValidosDentroDeLaCarpeta() throws Exception {
        Path fuera = Files.writeString(carpeta.getParent().resolve("fuera-" + System.nanoTime() + ".png"), "x");
        Path dentro = Files.write(carpeta.resolve("logo-12345678.png"), PNG);

        ImagenesSubidas.borrar(carpeta, "../" + fuera.getFileName());
        ImagenesSubidas.borrar(carpeta, null);
        ImagenesSubidas.borrar(carpeta, "logo-12345678.png");

        assertThat(fuera).exists();
        assertThat(dentro).doesNotExist();
        Files.deleteIfExists(fuera);
    }

    @Test
    void limpiaLosTextosParaUsarlosEnElNombre() {
        assertThat(ImagenesSubidas.limpiar("Croquetas Caseras", "producto")).isEqualTo("croquetas-caseras");
        assertThat(ImagenesSubidas.limpiar("¡Oferta del día!", "producto")).isEqualTo("oferta-del-dia");
        assertThat(ImagenesSubidas.limpiar("¡¡¡", "producto")).isEqualTo("producto");
        assertThat(ImagenesSubidas.limpiar(null, "producto")).isEqualTo("producto");
        assertThat(ImagenesSubidas.limpiar("a".repeat(80), "producto")).hasSize(60);
    }
}
