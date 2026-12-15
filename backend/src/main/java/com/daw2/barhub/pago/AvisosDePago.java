package com.daw2.barhub.pago;

import com.daw2.barhub.factura.Facturacion;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.repository.PedidoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lo que hace BarHub con cada aviso firmado de Stripe (webhook), ya comprobada la firma:
 * <ul>
 *   <li><b>payment_intent.succeeded</b>: anota el pago cobrado; si su pedido no llega, se devuelve solo
 *       ({@link PagosSinPedido}).</li>
 *   <li><b>charge.refunded</b>: si se ha devuelto el importe entero (tambien desde el panel de Stripe),
 *       el pedido pasa a pago devuelto y la caja deja de contarlo.</li>
 *   <li><b>charge.dispute.created</b>: un contracargo; se avisa en el log como error para que el local
 *       aporte pruebas en Stripe a tiempo.</li>
 * </ul>
 * Stripe puede repetir un aviso: todo lo de aqui se puede hacer dos veces sin cambiar el resultado.
 */
@Slf4j
@Service
public class AvisosDePago {

    static final String PAGO_COBRADO = "payment_intent.succeeded";
    static final String PAGO_DEVUELTO = "charge.refunded";
    static final String CONTRACARGO = "charge.dispute.created";

    private final PagosSinPedido sinPedido;
    private final PedidoRepository pedidos;
    private final Facturacion facturacion;

    public AvisosDePago(PagosSinPedido sinPedido, PedidoRepository pedidos, Facturacion facturacion) {
        this.sinPedido = sinPedido;
        this.pedidos = pedidos;
        this.facturacion = facturacion;
    }

    @Transactional
    public void procesar(PasarelaPago.Aviso aviso) {
        String tipo = aviso.tipo() == null ? "" : aviso.tipo();
        switch (tipo) {
            case PAGO_COBRADO -> sinPedido.anotar(aviso.pagoId());
            case PAGO_DEVUELTO -> devuelto(aviso);
            case CONTRACARGO -> log.error("Stripe: contracargo abierto para el pago {} ({}). Responde desde el panel "
                    + "de Stripe con el ticket y la comanda antes de la fecha limite", aviso.pagoId(), pedidoDe(aviso.pagoId()));
            default -> log.debug("Aviso de Stripe {} sin nada que hacer", tipo);
        }
    }

    private void devuelto(PasarelaPago.Aviso aviso) {
        if (aviso.pagoId() == null) {
            return;
        }
        if (!aviso.devueltoEntero()) {
            log.warn("Stripe: devolucion de una parte del pago {} ({}). El pedido sigue como pagado",
                    aviso.pagoId(), pedidoDe(aviso.pagoId()));
            return;
        }
        pedidos.findByPagoId(aviso.pagoId()).ifPresent(pedido -> {
            if (pedido.getEstadoPago() == EstadoPago.COMPLETADO) {
                pedido.setEstadoPago(EstadoPago.DEVUELTO);
                pedidos.save(pedido);
                facturacion.alCambiarPago(pedido, EstadoPago.COMPLETADO);
                log.warn("Stripe: el pago {} del pedido #{} se ha devuelto entero; el pedido queda con el pago devuelto",
                        aviso.pagoId(), pedido.getId());
            }
        });
    }

    private String pedidoDe(String pagoId) {
        return pagoId == null ? "sin pago" : pedidos.findByPagoId(pagoId).map(p -> "pedido #" + p.getId()).orElse("sin pedido");
    }
}
