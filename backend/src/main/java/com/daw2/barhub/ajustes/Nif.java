package com.daw2.barhub.ajustes;

import java.util.regex.Pattern;

/**
 * Comprueba la letra o el digito de control de un NIF español: DNI (12345678Z), NIE (X1234567L), los
 * NIF K, L y M, y el de las sociedades y entidades (B12345674, P1234567D). No dice si la AEAT lo tiene
 * dado de alta, solo que no tiene una errata.
 */
public final class Nif {

    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final String LETRAS_CONTROL_ENTIDAD = "JABCDEFGHI";
    private static final Pattern DNI = Pattern.compile("^\\d{8}[A-Z]$");
    private static final Pattern NIE = Pattern.compile("^[XYZ]\\d{7}[A-Z]$");
    private static final Pattern KLM = Pattern.compile("^[KLM]\\d{7}[A-Z]$");
    private static final Pattern ENTIDAD = Pattern.compile("^[ABCDEFGHJNPQRSUVW]\\d{7}[0-9A-J]$");
    /** Entidades que llevan siempre letra de control, y las que llevan siempre cifra. */
    private static final String CON_LETRA = "NPQRSW";
    private static final String CON_CIFRA = "ABEH";

    private Nif() {
    }

    public static boolean valido(String nif) {
        if (nif == null) {
            return false;
        }
        if (DNI.matcher(nif).matches()) {
            return letraDni(Integer.parseInt(nif.substring(0, 8))) == nif.charAt(8);
        }
        if (NIE.matcher(nif).matches()) {
            int prefijo = "XYZ".indexOf(nif.charAt(0));
            return letraDni(Integer.parseInt(prefijo + nif.substring(1, 8))) == nif.charAt(8);
        }
        if (KLM.matcher(nif).matches()) {
            return letraDni(Integer.parseInt(nif.substring(1, 8))) == nif.charAt(8);
        }
        return ENTIDAD.matcher(nif).matches() && entidadValida(nif);
    }

    private static char letraDni(int numero) {
        return LETRAS_DNI.charAt(numero % 23);
    }

    private static boolean entidadValida(String nif) {
        int suma = 0;
        for (int i = 1; i <= 7; i++) {
            int cifra = nif.charAt(i) - '0';
            if (i % 2 == 1) {
                int doble = cifra * 2;
                suma += doble / 10 + doble % 10;
            } else {
                suma += cifra;
            }
        }
        int control = (10 - suma % 10) % 10;
        char tipo = nif.charAt(0);
        char ultimo = nif.charAt(8);
        boolean esCifra = ultimo == (char) ('0' + control);
        boolean esLetra = ultimo == LETRAS_CONTROL_ENTIDAD.charAt(control);
        if (CON_LETRA.indexOf(tipo) >= 0) {
            return esLetra;
        }
        if (CON_CIFRA.indexOf(tipo) >= 0) {
            return esCifra;
        }
        return esCifra || esLetra;
    }
}
