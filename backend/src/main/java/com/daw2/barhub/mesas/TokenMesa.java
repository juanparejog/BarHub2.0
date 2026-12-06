package com.daw2.barhub.mesas;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Token del QR de cada mesa. Va en el enlace del QR (?mesa=ID&t=TOKEN) y se comprueba al crear un
 * pedido en mesa: sin el, cambiando el numero de la URL se podria pedir a nombre de otra mesa.
 */
public final class TokenMesa {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private TokenMesa() {
    }

    /** 144 bits aleatorios en base64url: 24 caracteres que caben en la URL sin codificar. */
    public static String nuevo() {
        byte[] bytes = new byte[18];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Comparacion en tiempo constante; false si falta cualquiera de los dos. */
    public static boolean coincide(String recibido, String esperado) {
        if (recibido == null || esperado == null) {
            return false;
        }
        return MessageDigest.isEqual(recibido.getBytes(StandardCharsets.UTF_8), esperado.getBytes(StandardCharsets.UTF_8));
    }
}
