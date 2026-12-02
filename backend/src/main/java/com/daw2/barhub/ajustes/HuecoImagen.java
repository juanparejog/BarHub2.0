package com.daw2.barhub.ajustes;

import java.util.Arrays;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Las imagenes que puede subir el local: su logo, tres fotos del carrusel y una del interior. */
public enum HuecoImagen {
    LOGO("logo", AjustesLocal::getLogo, AjustesLocal::setLogo),
    CARRUSEL1("carrusel1", AjustesLocal::getFotoCarrusel1, AjustesLocal::setFotoCarrusel1),
    CARRUSEL2("carrusel2", AjustesLocal::getFotoCarrusel2, AjustesLocal::setFotoCarrusel2),
    CARRUSEL3("carrusel3", AjustesLocal::getFotoCarrusel3, AjustesLocal::setFotoCarrusel3),
    INTERIOR("interior", AjustesLocal::getFotoInterior, AjustesLocal::setFotoInterior);

    private final String ruta;
    private final Function<AjustesLocal, String> lector;
    private final BiConsumer<AjustesLocal, String> escritor;

    HuecoImagen(String ruta, Function<AjustesLocal, String> lector, BiConsumer<AjustesLocal, String> escritor) {
        this.ruta = ruta;
        this.lector = lector;
        this.escritor = escritor;
    }

    /** Nombre en la URL (/ajustes/imagenes/{ruta}) y prefijo del fichero. */
    public String ruta() {
        return ruta;
    }

    String leer(AjustesLocal ajustes) {
        return lector.apply(ajustes);
    }

    void poner(AjustesLocal ajustes, String nombre) {
        escritor.accept(ajustes, nombre);
    }

    public static Optional<HuecoImagen> de(String ruta) {
        return Arrays.stream(values()).filter(h -> h.ruta.equals(ruta)).findFirst();
    }
}
