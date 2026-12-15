package com.daw2.barhub.pago;

import com.daw2.barhub.ajustes.PedidosCerradosException;
import com.daw2.barhub.auth.services.UserDetailsImpl;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.enums.TipoPedido;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Pago con tarjeta. El flujo: el navegador pide un intento de pago con los productos, lo confirma con
 * Stripe.js (los datos de la tarjeta van directos a Stripe, nunca a BarHub) y crea el pedido con el id
 * del pago, que el servidor comprueba en Stripe antes de darlo por pagado (ver VerificacionPago).
 * Stripe, a su vez, avisa de cada cobro, devolucion y contracargo en {@code POST /pagos/webhook}, con
 * una firma que se comprueba con el secreto del local (ver AvisosDePago).
 */
@Slf4j
@RestController
@RequestMapping("/pagos")
public class PagoController {

    static final String SIN_CONDICIONES = "Para pagar con tarjeta tienes que aceptar las condiciones de venta.";

    private final PagoService pagos;
    private final LimiteIntentosPago limite;
    private final PasarelaPago pasarela;
    private final AvisosDePago avisos;

    public PagoController(PagoService pagos, LimiteIntentosPago limite, PasarelaPago pasarela, AvisosDePago avisos) {
        this.pagos = pagos;
        this.limite = limite;
        this.pasarela = pasarela;
        this.avisos = avisos;
    }

    /**
     * Los productos del carrito (el precio que pueda venir se ignora) y el tipo de pedido, para comprobar
     * las reglas del local antes de cobrar. Sin tipo, solo se comprueban los productos.
     */
    public record PeticionIntento(List<DetallePedidoDto> detalles,
                                  @JsonAlias("tipo_pedido") TipoPedido tipoPedido,
                                  @JsonAlias("codigo_postal") String codigoPostal,
                                  @JsonAlias("acepta_condiciones") Boolean aceptaCondiciones) {
    }

    @GetMapping("/configuracion")
    public PagoService.Configuracion configuracion() {
        return pagos.configuracion();
    }

    @PostMapping("/intento")
    public ResponseEntity<?> intento(@RequestBody PeticionIntento peticion, Authentication autenticacion,
                                     HttpServletRequest solicitud) {
        Long usuarioId = usuarioId(autenticacion);
        if (!limite.permitir(solicitud.getRemoteAddr(), usuarioId)) {
            log.warn("Pago con tarjeta: demasiados intentos desde {} (usuario {})", solicitud.getRemoteAddr(), usuarioId);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ErrorDto.from(
                    "Demasiados intentos de pago seguidos. Espera " + limite.minutosDeEspera()
                            + " minutos o paga en el local."));
        }
        if (peticion == null || !Boolean.TRUE.equals(peticion.aceptaCondiciones())) {
            return ResponseEntity.badRequest().body(ErrorDto.from(SIN_CONDICIONES));
        }
        try {
            List<DetallePedidoDto> detalles = peticion == null || peticion.detalles() == null ? List.of() : peticion.detalles();
            TipoPedido tipo = peticion == null ? null : peticion.tipoPedido();
            String codigoPostal = peticion == null ? null : peticion.codigoPostal();
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(pagos.crearIntento(detalles, tipo, codigoPostal, usuarioId));
        } catch (PedidosCerradosException e) {
            // En pausa o fuera del horario de pedidos: no se cobra
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        } catch (PagoRechazadoException e) {
            return ResponseEntity.status(e.getEstado()).body(ErrorDto.from(e.getMessage()));
        } catch (IllegalArgumentException e) {
            // Mensajes de la validacion de las lineas, escritos para el cliente
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        }
    }

    /**
     * Avisos de Stripe (webhook). El cuerpo se lee tal cual llega, porque la firma se calcula sobre esos
     * bytes. Sin firma valida, 400; sin secreto configurado, 503 (Stripe lo reintentara).
     */
    @PostMapping("/webhook")
    public ResponseEntity<?> aviso(@RequestBody(required = false) String cuerpo,
                                   @RequestHeader(value = "Stripe-Signature", required = false) String firma) {
        try {
            avisos.procesar(pasarela.leerAviso(cuerpo, firma));
            return ResponseEntity.ok().build();
        } catch (PagoRechazadoException e) {
            return ResponseEntity.status(e.getEstado()).body(ErrorDto.from(e.getMessage()));
        }
    }

    static Long usuarioId(Authentication autenticacion) {
        return autenticacion != null && autenticacion.getPrincipal() instanceof UserDetailsImpl usuario ? usuario.getId() : null;
    }
}
