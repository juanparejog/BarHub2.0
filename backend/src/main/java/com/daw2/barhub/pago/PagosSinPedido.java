package com.daw2.barhub.pago;

import com.daw2.barhub.model.repository.PedidoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Pagos cobrados sin pedido. El navegador cobra con Stripe y despues crea el pedido; si entre una cosa
 * y otra el cliente cierra la pagina o se queda sin conexion, el dinero esta cobrado y el local no sabe
 * de que. El aviso firmado de Stripe (payment_intent.succeeded) anota cada pago cobrado y esta revision
 * devuelve los que, pasados {@code app.pagos.sin-pedido-minutos}, siguen sin pedido. Un pago devuelto
 * ya no vale para crear un pedido (ver VerificacionPago).
 */
@Slf4j
@Service
public class PagosSinPedido {

    /** Los devueltos se recuerdan este tiempo; despues nadie va a intentar usarlos. */
    static final Duration CONSERVAR_DEVUELTOS = Duration.ofDays(90);
    /** A partir de estos fallos al devolver, se avisa en el log como error (hay que hacerlo a mano). */
    static final int FALLOS_PARA_AVISAR = 3;

    private final PagoSinPedidoRepository repositorio;
    private final PedidoRepository pedidos;
    private final PasarelaPago pasarela;
    private final Clock reloj;
    private final Duration espera;

    public PagosSinPedido(PagoSinPedidoRepository repositorio, PedidoRepository pedidos, PasarelaPago pasarela,
                          Clock reloj, @Value("${app.pagos.sin-pedido-minutos:20}") long minutos) {
        this.repositorio = repositorio;
        this.pedidos = pedidos;
        this.pasarela = pasarela;
        this.reloj = reloj;
        this.espera = Duration.ofMinutes(Math.max(5, minutos));
    }

    /** Stripe dice que ha cobrado este pago: si aun no tiene pedido, se queda esperandolo. */
    @Transactional
    public void anotar(String pagoId) {
        if (pagoId == null || pedidos.existsByPagoId(pagoId) || repositorio.existsById(pagoId)) {
            return;
        }
        repositorio.save(new PagoSinPedido(pagoId, reloj.instant()));
    }

    /** Si este pago se devolvio por llegar sin pedido. */
    @Transactional(readOnly = true)
    public boolean devuelto(String pagoId) {
        return repositorio.existsByPagoIdAndDevueltoEnIsNotNull(pagoId);
    }

    @Scheduled(fixedDelayString = "${app.pagos.revision:PT5M}")
    public void revisar() {
        Instant ahora = reloj.instant();
        for (PagoSinPedido pago : repositorio.findByDevueltoEnIsNullAndCobradoEnBefore(ahora.minus(espera))) {
            revisar(pago, ahora);
        }
        int borrados = borrarAntiguos(ahora);
        if (borrados > 0) {
            log.info("Pagos sin pedido: {} devoluciones de hace mas de {} dias olvidadas", borrados, CONSERVAR_DEVUELTOS.toDays());
        }
    }

    private void revisar(PagoSinPedido pago, Instant ahora) {
        String id = pago.getPagoId();
        if (pedidos.existsByPagoId(id)) {
            repositorio.delete(pago);
            return;
        }
        // Primero se marca como devuelto: desde ese momento el pago ya no vale para crear el pedido
        pago.setDevueltoEn(ahora);
        repositorio.saveAndFlush(pago);
        if (pedidos.existsByPagoId(id)) {
            // El pedido ha llegado justo ahora
            repositorio.delete(pago);
            return;
        }
        if (pasarela.devolver(id)) {
            log.warn("Pago con tarjeta {} cobrado hace mas de {} minutos y sin pedido: devuelto al cliente",
                    id, espera.toMinutes());
            return;
        }
        pago.setDevueltoEn(null);
        pago.setFallos(pago.getFallos() + 1);
        repositorio.save(pago);
        if (pago.getFallos() == FALLOS_PARA_AVISAR) {
            log.error("Pago con tarjeta {} sin pedido: Stripe no acepta la devolucion tras {} intentos. "
                    + "Devuelvelo desde el panel de Stripe", id, FALLOS_PARA_AVISAR);
        }
    }

    private int borrarAntiguos(Instant ahora) {
        return repositorio.borrarDevueltosAntesDe(ahora.minus(CONSERVAR_DEVUELTOS));
    }
}
