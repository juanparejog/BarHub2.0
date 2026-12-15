package com.daw2.barhub.pago;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Que claves activan el pago con tarjeta. No llama a Stripe. */
class StripePasarelaTest {

    private static final String SECRETA_PRUEBAS = "sk_test_51Abcdefghij";
    private static final String PUBLICA_PRUEBAS = "pk_test_51Abcdefghij";

    @Test
    void conLasDosClavesDePruebasQuedaActivoEnModoDePruebas() {
        StripePasarela pasarela = new StripePasarela(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true);
        assertTrue(pasarela.disponible());
        assertTrue(pasarela.enPruebas());
        assertEquals(PUBLICA_PRUEBAS, pasarela.clavePublica());
    }

    @Test
    void sinClavesOConValoresDeEjemploQuedaDesactivadoYNoEnsenaNada() {
        StripePasarela sinClaves = new StripePasarela("", "", true);
        assertFalse(sinClaves.disponible());
        assertNull(sinClaves.clavePublica());
        // El valor de ejemplo del .env.example antiguo
        assertFalse(new StripePasarela("stripe_sk", PUBLICA_PRUEBAS, true).disponible());
        assertFalse(new StripePasarela(SECRETA_PRUEBAS, "", true).disponible());
        assertFalse(new StripePasarela(SECRETA_PRUEBAS, "sk_test_al_reves", true).disponible());
    }

    @Test
    void lasClavesRealesSoloValenSiSeQuitaElModoDePruebas() {
        assertNotNull(StripePasarela.motivoNoDisponible("sk_live_51Abc", "pk_live_51Abc", true));
        assertNull(StripePasarela.motivoNoDisponible("sk_live_51Abc", "pk_live_51Abc", false));
        // Mezclar una de pruebas con una real no vale nunca
        assertNotNull(StripePasarela.motivoNoDisponible(SECRETA_PRUEBAS, "pk_live_51Abc", false));
        assertNotNull(StripePasarela.motivoNoDisponible("sk_live_51Abc", PUBLICA_PRUEBAS, false));
        // Clave restringida de pruebas
        assertNull(StripePasarela.motivoNoDisponible("rk_test_51Abc", PUBLICA_PRUEBAS, true));
    }

    private static final String SECRETO_AVISOS = "whsec_pruebasDeBarHub0123456789";

    @Test
    void elModoRealExigeElSecretoDeLosAvisos() {
        assertNotNull(StripePasarela.motivoNoDisponible("sk_live_51Abc", "pk_live_51Abc", false, ""));
        assertNull(StripePasarela.motivoNoDisponible("sk_live_51Abc", "pk_live_51Abc", false, SECRETO_AVISOS));
        // En pruebas no hace falta, pero si se pone tiene que ser uno de Stripe
        assertNull(StripePasarela.motivoNoDisponible(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, ""));
        assertNotNull(StripePasarela.motivoNoDisponible(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, "secreto"));
        StripePasarela sinAvisos = new StripePasarela(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, "");
        assertTrue(sinAvisos.disponible());
        assertFalse(sinAvisos.avisosActivos());
    }

    /** Lo que firma Stripe: "t=segundos,v1=HMAC-SHA256(secreto, segundos.cuerpo)". */
    private static String firma(String cuerpo, long segundos, String secreto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String hmac = HexFormat.of().formatHex(mac.doFinal((segundos + "." + cuerpo).getBytes(StandardCharsets.UTF_8)));
        return "t=" + segundos + ",v1=" + hmac;
    }

    private static String aviso(String tipo, String objeto) {
        return "{\"id\":\"evt_1Prueba\",\"object\":\"event\",\"api_version\":\"2020-08-27\",\"type\":\"" + tipo
                + "\",\"livemode\":false,\"created\":1797300000,\"data\":{\"object\":" + objeto + "}}";
    }

    @Test
    void unAvisoFirmadoConElSecretoSeLee() throws Exception {
        StripePasarela pasarela = new StripePasarela(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, SECRETO_AVISOS);
        String cuerpo = aviso("charge.refunded",
                "{\"id\":\"ch_1Prueba\",\"object\":\"charge\",\"payment_intent\":\"pi_3Prueba12345678\",\"refunded\":true}");

        PasarelaPago.Aviso leido = pasarela.leerAviso(cuerpo, firma(cuerpo, System.currentTimeMillis() / 1000, SECRETO_AVISOS));

        assertEquals("evt_1Prueba", leido.id());
        assertEquals("charge.refunded", leido.tipo());
        assertEquals("pi_3Prueba12345678", leido.pagoId());
        assertTrue(leido.devueltoEntero());
    }

    @Test
    void sinFirmaConOtroSecretoOAntiguoNoSeAcepta() throws Exception {
        StripePasarela pasarela = new StripePasarela(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, SECRETO_AVISOS);
        String cuerpo = aviso("payment_intent.succeeded", "{\"id\":\"pi_3Prueba12345678\",\"object\":\"payment_intent\"}");
        long ahora = System.currentTimeMillis() / 1000;

        assertEquals(400, assertThrows(PagoRechazadoException.class, () -> pasarela.leerAviso(cuerpo, null)).getEstado().value());
        assertEquals(400, assertThrows(PagoRechazadoException.class,
                () -> pasarela.leerAviso(cuerpo, firma(cuerpo, ahora, "whsec_otroSecreto"))).getEstado().value());
        // Una firma buena de hace una hora: alguien repite un aviso viejo
        assertEquals(400, assertThrows(PagoRechazadoException.class,
                () -> pasarela.leerAviso(cuerpo, firma(cuerpo, ahora - 3600, SECRETO_AVISOS))).getEstado().value());
        // El cuerpo cambiado despues de firmar
        String firmaBuena = firma(cuerpo, ahora, SECRETO_AVISOS);
        assertEquals(400, assertThrows(PagoRechazadoException.class,
                () -> pasarela.leerAviso(cuerpo.replace("pi_3Prueba12345678", "pi_3Otro123456789"), firmaBuena)).getEstado().value());
        // Sin secreto configurado no se lee ningun aviso
        StripePasarela sinSecreto = new StripePasarela(SECRETA_PRUEBAS, PUBLICA_PRUEBAS, true, "");
        assertEquals(503, assertThrows(PagoRechazadoException.class,
                () -> sinSecreto.leerAviso(cuerpo, firmaBuena)).getEstado().value());
    }

    @Test
    void delPagoSeLeeSuIdYDeUnCargoSuPago() {
        assertEquals("pi_3A12345678", StripePasarela.leer("evt_1", "payment_intent.succeeded", "{\"id\":\"pi_3A12345678\"}").pagoId());
        PasarelaPago.Aviso parcial = StripePasarela.leer("evt_2", "charge.refunded",
                "{\"id\":\"ch_1\",\"payment_intent\":\"pi_3A12345678\",\"refunded\":false}");
        assertEquals("pi_3A12345678", parcial.pagoId());
        assertFalse(parcial.devueltoEntero());
        assertNull(StripePasarela.leer("evt_3", "charge.dispute.created", "{\"id\":\"dp_1\",\"payment_intent\":null}").pagoId());
    }
}
