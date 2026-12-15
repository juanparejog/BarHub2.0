package com.daw2.barhub.pago;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de intentos de pago con tarjeta: como mucho {@code app.pagos.intentos.maximo} intentos por IP
 * y por cuenta en cada ventana de {@code app.pagos.intentos.ventana}. Frena a quien use la carta para
 * probar tarjetas robadas (cada intento es una peticion a Stripe con la cuenta del local) sin molestar a
 * un cliente al que le rechazan la tarjeta un par de veces. En memoria, como el del login: una sola
 * instancia del backend por bar.
 */
@Component
public class LimiteIntentosPago {

    private static final int LIMITE_REGISTROS = 10_000;

    private final Clock reloj;
    private final int maximo;
    private final Duration ventana;
    private final ConcurrentHashMap<String, Ventana> intentos = new ConcurrentHashMap<>();

    public LimiteIntentosPago(Clock reloj,
                              @Value("${app.pagos.intentos.maximo:10}") int maximo,
                              @Value("${app.pagos.intentos.ventana:PT10M}") Duration ventana) {
        this.reloj = reloj;
        this.maximo = Math.max(1, maximo);
        this.ventana = ventana;
    }

    /** Cuenta el intento y dice si se puede hacer: no si la IP o la cuenta ya han gastado los suyos. */
    public boolean permitir(String ip, Long usuarioId) {
        Instant ahora = reloj.instant();
        if (intentos.size() >= LIMITE_REGISTROS) {
            intentos.entrySet().removeIf(e -> e.getValue().caducada(ahora, ventana));
        }
        boolean porIp = ip == null || ip.isBlank() || contar("ip:" + ip, ahora);
        boolean porCuenta = usuarioId == null || contar("usuario:" + usuarioId, ahora);
        return porIp && porCuenta;
    }

    /** Minutos que faltan, como mucho, para poder volver a intentarlo. */
    public long minutosDeEspera() {
        return Math.max(1, ventana.toMinutes());
    }

    private boolean contar(String clave, Instant ahora) {
        Ventana actual = intentos.compute(clave, (k, v) -> {
            Ventana nueva = v == null || v.caducada(ahora, ventana) ? new Ventana(ahora) : v;
            nueva.cuenta++;
            return nueva;
        });
        return actual.cuenta <= maximo;
    }

    private static final class Ventana {
        private final Instant inicio;
        private int cuenta;

        private Ventana(Instant inicio) {
            this.inicio = inicio;
        }

        private boolean caducada(Instant ahora, Duration duracion) {
            return !ahora.isBefore(inicio.plus(duracion));
        }
    }
}
