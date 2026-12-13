package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.PedidosCerradosException;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.MotivoCancelacion;
import com.daw2.barhub.pago.PagoRechazadoException;
import com.daw2.barhub.service.PedidoService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@Slf4j
@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    private static final String NO_ENCONTRADO = "Pedido no encontrado.";

    private final PedidoService pedidoService;

    /** Lo que envia el personal al cancelar: el motivo, de la lista, y una nota opcional. */
    public record PeticionCancelacion(MotivoCancelacion motivo, String nota) {
    }

    /** Lo que envia el cliente al cancelar: el token de su enlace (con sesion no hace falta). */
    public record CancelacionCliente(String token) {
    }

    /** El pedido cancelado y, si hace falta, que tiene que hacer el personal con el dinero. */
    public record PedidoCancelado(PedidoDto pedido, String aviso) {
    }

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @GetMapping({"", "/"})
    public ResponseEntity<List<PedidoDto>> index() {
        return ResponseEntity.ok(PedidoDto.from(pedidoService.findAll()));
    }

    @GetMapping("/pendientes-efectivo")
    public ResponseEntity<List<PedidoDto>> getPendientesEfectivo() {
        List<Pedido> pedidos = pedidoService.findPedidosPendientesEfectivo();
        return ResponseEntity.ok(PedidoDto.from(pedidos));
    }

    @GetMapping("/mis-pedidos")
    public ResponseEntity<?> misPedidos(Authentication authentication) {
        try {
            String username = authentication.getName();
            List<Pedido> pedidos = pedidoService.findByUsername(username);
            return ResponseEntity.ok(pedidos.stream().map(this::paraQuienLoHizo).toList());
        } catch (Exception e) {
            log.error("Error al obtener los pedidos del usuario", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ErrorDto.from("No se pudieron cargar tus pedidos."));
        }
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody PedidoDto pedidoDto, Authentication authentication) {
        try {
            String username = (authentication != null && authentication.isAuthenticated() && !authentication.getName().equals("anonymousUser"))
                    ? authentication.getName()
                    : null;

            // --- VALIDACIONES DE TIPO DE PEDIDO Y REQUERIMIENTOS ---
            if (pedidoDto.getTipoPedido() == null) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ErrorDto.from("Es obligatorio especificar el tipo de pedido (MESA, DOMICILIO o RECOGER)."));
            }

            String tipoPedidoStr = pedidoDto.getTipoPedido().toString().toUpperCase();

            // 1. Si es pedido en MESA (Local), obligatoriamente debe incluir idMesa
            if ("MESA".equals(tipoPedidoStr) || "LOCAL".equals(tipoPedidoStr)) {
                if (pedidoDto.getIdMesa() == null) {
                    log.warn("Peticion invalida: Para pedidos en local/mesa es obligatorio seleccionar una mesa.");
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                            .body(ErrorDto.from("Para pedidos en local es obligatorio seleccionar una mesa."));
                }
            }
            // 2. Si es a DOMICILIO, validar direccion de envio
            else if ("DOMICILIO".equals(tipoPedidoStr)
                    && (pedidoDto.getDireccionEnvio() == null || pedidoDto.getDireccionEnvio().trim().isEmpty())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ErrorDto.from("Para pedidos a domicilio la direccion de envio es obligatoria."));
            }
            // 3. Si es RECOGER, no requiere mesa ni direccion de envio

            Pedido pedidoCreado = pedidoService.crearPedidoSeguro(pedidoDto, username);
            return ResponseEntity.status(HttpStatus.CREATED).body(paraQuienLoHizo(pedidoCreado));

        } catch (IllegalArgumentException e) {
            // Mensajes escritos a proposito en el servicio para el cliente
            log.warn("Peticion invalida al crear pedido: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ErrorDto.from(e.getMessage()));
        } catch (PedidosCerradosException e) {
            // En pausa o fuera del horario de pedidos: el motivo y cuando se puede volver a pedir
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        } catch (PagoRechazadoException e) {
            log.warn("Pedido con tarjeta rechazado ({}): {}", e.getEstado().value(), e.getMessage());
            return ResponseEntity.status(e.getEstado()).body(ErrorDto.from(e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones a la vez con el mismo pago: la segunda choca con el indice unico de pago_id
            log.warn("Pedido con un pago ya usado: {}", e.getMostSpecificCause().getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorDto.from("Este pago ya tiene su pedido. Puedes verlo en el seguimiento de tus pedidos."));
        } catch (Exception e) {
            log.error("Error al procesar el pedido", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ErrorDto.from("Error interno al procesar el pedido."));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> show(@PathVariable Long id) {
        try {
            Pedido pedido = pedidoService.findById(id);
            if (pedido == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADO));
            }
            return ResponseEntity.ok(PedidoDto.from(pedido));
        } catch (Exception e) {
            log.error("Error al buscar el pedido id: {}", id, e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ErrorDto.from("No se pudo obtener el pedido."));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody PedidoDto pedidoDto) {
        try {
            Pedido pedidoActualizado = pedidoService.updateFromDto(id, pedidoDto);
            if (pedidoActualizado != null) {
                return ResponseEntity.ok(PedidoDto.from(pedidoActualizado));
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADO));
            }
        } catch (IllegalArgumentException e) {
            // Un paso que no es de su tipo, volver mas de uno o un cobro que no vale: el motivo, al personal
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (Exception e) {
            log.error("Error al actualizar el pedido id: {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ErrorDto.from("No se pudo actualizar el pedido."));
        }
    }

    /** El personal cancela un pedido, con su motivo, en cualquier paso antes de entregarlo. */
    @PostMapping("/{id}/cancelar")
    @Auditar(AccionAuditoria.PEDIDO_CANCELADO)
    public ResponseEntity<?> cancelar(@PathVariable Long id, @RequestBody PeticionCancelacion peticion,
                                      Authentication authentication) {
        try {
            PedidoService.Cancelacion hecha = pedidoService.cancelar(id,
                    peticion == null ? null : peticion.motivo(), peticion == null ? null : peticion.nota(),
                    authentication.getName());
            return ResponseEntity.ok(new PedidoCancelado(PedidoDto.from(hecha.pedido()), hecha.aviso()));
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADO));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        }
    }

    /**
     * El pedido para quien lo hizo, con el token de su enlace (?t=) o con su sesion. Sin datos de
     * contacto. Sin token valido, el mismo 404 que si no existe.
     */
    @GetMapping("/{id}/seguimiento")
    public ResponseEntity<?> seguimiento(@PathVariable Long id, @RequestParam(name = "t", required = false) String token,
                                         Authentication authentication) {
        try {
            Pedido pedido = pedidoService.seguimiento(id, token, usuarioDe(authentication));
            PedidoDto dto = paraQuienLoHizo(pedido);
            dto.setIdUser(null);
            dto.setDireccionEnvio(null);
            dto.setCodigoPostal(null);
            dto.setTelefonoContacto(null);
            dto.setTokenSeguimiento(null);
            return ResponseEntity.ok(dto);
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADO));
        }
    }

    /** Quien hizo el pedido lo cancela, mientras esta Pendiente y dentro del tiempo que da el local. */
    @PostMapping("/{id}/seguimiento/cancelar")
    @Auditar(AccionAuditoria.PEDIDO_CANCELADO)
    public ResponseEntity<?> cancelarComoCliente(@PathVariable Long id, @RequestBody(required = false) CancelacionCliente peticion,
                                                 Authentication authentication) {
        try {
            PedidoService.Cancelacion hecha = pedidoService.cancelarComoCliente(id,
                    peticion == null ? null : peticion.token(), usuarioDe(authentication));
            PedidoDto dto = PedidoDto.from(Objects.requireNonNull(hecha.pedido()));
            dto.setIdUser(null);
            dto.setDireccionEnvio(null);
            dto.setCodigoPostal(null);
            dto.setTelefonoContacto(null);
            // Al cliente no se le cuenta lo que tiene que hacer el personal con el dinero
            return ResponseEntity.ok(dto);
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADO));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        }
    }

    /** El pedido con lo que solo ve quien lo hizo: el token de su enlace y hasta cuando puede cancelarlo. */
    private PedidoDto paraQuienLoHizo(Pedido pedido) {
        PedidoDto dto = PedidoDto.from(Objects.requireNonNull(pedido));
        dto.setTokenSeguimiento(pedido.getTokenSeguimiento());
        dto.setCancelableHasta(pedidoService.cancelableHasta(pedido));
        return dto;
    }

    private static String usuarioDe(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName()) ? authentication.getName() : null;
    }
}
