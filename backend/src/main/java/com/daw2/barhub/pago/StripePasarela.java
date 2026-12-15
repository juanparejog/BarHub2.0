package com.daw2.barhub.pago;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.net.Webhook;
import com.stripe.param.RefundCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Pasarela de pago con Stripe (PaymentIntents). La clave secreta solo vive en el servidor y va en
 * cada peticion (no en la variable global de la libreria). Con {@code app.pagos.solo-pruebas=true}
 * (por defecto) solo acepta claves de pruebas: con unas reales, el pago con tarjeta queda desactivado.
 * En el modo real hace falta ademas el secreto de los avisos (webhook, whsec_...): sin el, un pago
 * cobrado cuyo pedido no llega no se devolveria nunca.
 */
@Slf4j
@Component
public class StripePasarela implements PasarelaPago {

    /** Lo que llevan en medio las claves de Stripe del modo de pruebas (sk_test_..., pk_test_...). */
    private static final String MARCA_DE_PRUEBAS = "_test_";

    private final String claveSecreta;
    private final String clavePublica;
    private final String secretoAvisos;
    private final boolean disponible;

    public StripePasarela(String claveSecreta, String clavePublica, boolean soloPruebas) {
        this(claveSecreta, clavePublica, soloPruebas, "");
    }

    @Autowired
    public StripePasarela(@Value("${app.pagos.stripe.clave-secreta:}") String claveSecreta,
                          @Value("${app.pagos.stripe.clave-publica:}") String clavePublica,
                          @Value("${app.pagos.solo-pruebas:true}") boolean soloPruebas,
                          @Value("${app.pagos.stripe.secreto-avisos:}") String secretoAvisos) {
        this.claveSecreta = claveSecreta == null ? "" : claveSecreta.strip();
        this.clavePublica = clavePublica == null ? "" : clavePublica.strip();
        this.secretoAvisos = secretoAvisos == null ? "" : secretoAvisos.strip();
        String motivo = motivoNoDisponible(this.claveSecreta, this.clavePublica, soloPruebas, this.secretoAvisos);
        this.disponible = motivo == null;
        if (disponible) {
            log.info("Pago con tarjeta activado con Stripe ({}, {})", enPruebas() ? "modo de pruebas" : "modo real",
                    avisosActivos() ? "con avisos firmados" : "sin avisos: STRIPE_WEBHOOK_SECRET vacio");
        } else if (this.claveSecreta.isEmpty() && this.clavePublica.isEmpty()) {
            log.info("Pago con tarjeta desactivado: sin claves de Stripe (STRIPE_SECRET_KEY y STRIPE_PUBLISHABLE_KEY)");
        } else {
            log.warn("Pago con tarjeta desactivado: {}", motivo);
        }
    }

    /** Por que no se puede cobrar con estas claves, o null si se puede (sin mirar los avisos). */
    static String motivoNoDisponible(String secreta, String publica, boolean soloPruebas) {
        return motivoNoDisponible(secreta, publica, soloPruebas, "whsec_");
    }

    /** Por que no se puede cobrar con estas claves y este secreto de los avisos, o null si se puede. */
    static String motivoNoDisponible(String secreta, String publica, boolean soloPruebas, String secretoAvisos) {
        String motivo = motivoDeLasClaves(secreta, publica, soloPruebas);
        if (motivo != null) {
            return motivo;
        }
        if (!secretoAvisos.isEmpty() && !secretoAvisos.startsWith("whsec_")) {
            return "STRIPE_WEBHOOK_SECRET no es un secreto de firma de Stripe (whsec_...)";
        }
        if (!secreta.contains(MARCA_DE_PRUEBAS) && secretoAvisos.isEmpty()) {
            return "en el modo real hace falta STRIPE_WEBHOOK_SECRET (el secreto de firma del webhook)";
        }
        return null;
    }

    private static String motivoDeLasClaves(String secreta, String publica, boolean soloPruebas) {
        if (secreta.isEmpty() || publica.isEmpty()) {
            return "faltan STRIPE_SECRET_KEY o STRIPE_PUBLISHABLE_KEY";
        }
        if (!secreta.startsWith("sk_") && !secreta.startsWith("rk_")) {
            return "STRIPE_SECRET_KEY no es una clave secreta de Stripe (sk_... o rk_...)";
        }
        if (!publica.startsWith("pk_")) {
            return "STRIPE_PUBLISHABLE_KEY no es una clave publicable de Stripe (pk_...)";
        }
        boolean secretaDePruebas = secreta.contains(MARCA_DE_PRUEBAS);
        if (secretaDePruebas != publica.contains(MARCA_DE_PRUEBAS)) {
            return "una clave es de pruebas y la otra no";
        }
        if (soloPruebas && !secretaDePruebas) {
            return "las claves son reales y app.pagos.solo-pruebas=true (solo se admite el modo de pruebas)";
        }
        return null;
    }

    @Override
    public boolean disponible() {
        return disponible;
    }

    @Override
    public String clavePublica() {
        return disponible ? clavePublica : null;
    }

    @Override
    public boolean enPruebas() {
        return !disponible || claveSecreta.contains(MARCA_DE_PRUEBAS);
    }

    @Override
    public Intento crear(long centimos, String moneda, Map<String, String> metadatos, String descripcion) {
        PaymentIntentCreateParams parametros = PaymentIntentCreateParams.builder()
                .setAmount(centimos)
                .setCurrency(moneda)
                // Sin payment_method_types: Stripe usa los metodos de pago activos de la cuenta (la tarjeta lo
                // esta siempre) y el frontend confirma el pago con la tarjeta (Card Element)
                .putAllMetadata(metadatos)
                .setDescription(descripcion)
                .build();
        try {
            PaymentIntent intento = PaymentIntent.create(parametros, opciones());
            return new Intento(intento.getId(), intento.getClientSecret());
        } catch (StripeException e) {
            log.warn("Stripe no ha creado el intento de pago ({}): {}", e.getCode(), e.getMessage());
            throw new PagoRechazadoException(HttpStatus.BAD_GATEWAY, "No se pudo preparar el pago con tarjeta. Inténtalo de nuevo.");
        }
    }

    @Override
    public Optional<Consulta> consultar(String id) {
        try {
            PaymentIntent pago = PaymentIntent.retrieve(id, opciones());
            return Optional.of(new Consulta(pago.getId(), pago.getStatus(),
                    pago.getAmount() == null ? 0 : pago.getAmount(), pago.getCurrency(),
                    pago.getMetadata() == null ? Map.of() : pago.getMetadata()));
        } catch (InvalidRequestException e) {
            if ("resource_missing".equals(e.getCode())) {
                return Optional.empty();
            }
            log.warn("Stripe rechaza la consulta del pago: {}", e.getMessage());
            throw new PagoRechazadoException(HttpStatus.BAD_REQUEST, "El pago con tarjeta no es válido.");
        } catch (StripeException e) {
            log.warn("No se pudo consultar el pago en Stripe: {}", e.getMessage());
            throw new PagoRechazadoException(HttpStatus.BAD_GATEWAY, "No se pudo comprobar el pago con tarjeta. Inténtalo de nuevo.");
        }
    }

    @Override
    public boolean devolver(String id) {
        try {
            // Con clave de idempotencia: si se repite (un reintento, dos avisos a la vez), Stripe no devuelve dos veces
            RequestOptions opciones = RequestOptions.builder().setApiKey(claveSecreta)
                    .setIdempotencyKey("barhub-devolucion-" + id).build();
            Refund.create(RefundCreateParams.builder().setPaymentIntent(id).build(), opciones);
            log.info("Pago {} devuelto", id);
            return true;
        } catch (StripeException e) {
            // Hay que devolverlo a mano desde el panel de Stripe
            log.error("No se pudo devolver el pago {}: {}", id, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean avisosActivos() {
        return disponible && !secretoAvisos.isEmpty();
    }

    @Override
    public Aviso leerAviso(String cuerpo, String firma) {
        if (!avisosActivos()) {
            throw new PagoRechazadoException(HttpStatus.SERVICE_UNAVAILABLE, "Los avisos de Stripe no están configurados.");
        }
        if (cuerpo == null || firma == null || firma.isBlank()) {
            throw new PagoRechazadoException(HttpStatus.BAD_REQUEST, "Aviso sin firma.");
        }
        Event evento;
        try {
            // Comprueba la firma HMAC con el secreto y que el aviso no tenga mas de 5 minutos (repeticiones)
            evento = Webhook.constructEvent(cuerpo, firma, secretoAvisos);
        } catch (SignatureVerificationException | JsonParseException e) {
            log.warn("Aviso de Stripe rechazado: la firma no vale");
            throw new PagoRechazadoException(HttpStatus.BAD_REQUEST, "La firma del aviso no es válida.");
        }
        return leer(evento.getId(), evento.getType(), evento.getDataObjectDeserializer().getRawJson());
    }

    /** Lo que importa del objeto del aviso, leido del JSON tal cual (vale con cualquier version de la API). */
    static Aviso leer(String id, String tipo, String objetoJson) {
        JsonObject objeto = objetoJson == null ? new JsonObject() : JsonParser.parseString(objetoJson).getAsJsonObject();
        String pagoId = tipo != null && tipo.startsWith("payment_intent.") ? texto(objeto, "id") : texto(objeto, "payment_intent");
        JsonElement devuelto = objeto.get("refunded");
        boolean entero = devuelto != null && devuelto.isJsonPrimitive() && devuelto.getAsBoolean();
        return new Aviso(id, tipo, pagoId, entero);
    }

    private static String texto(JsonObject objeto, String campo) {
        JsonElement valor = objeto.get(campo);
        return valor != null && valor.isJsonPrimitive() ? valor.getAsString() : null;
    }

    private RequestOptions opciones() {
        return RequestOptions.builder().setApiKey(claveSecreta).build();
    }
}
