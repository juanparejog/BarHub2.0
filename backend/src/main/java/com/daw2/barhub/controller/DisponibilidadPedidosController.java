package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.DisponibilidadPedidos;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.enums.TipoPedido;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Si ahora se puede pedir de cada forma y cuanto se tarda. Lo lee cualquiera (la carta lo ensena antes
 * de llenar el carrito); la pausa y los minutos de mas los cambia el personal (empleados y
 * administradores, ver SecurityConfig) desde comandas o los ajustes, y queda en la auditoria.
 */
@RestController
@RequestMapping("/pedidos/disponibilidad")
public class DisponibilidadPedidosController {

    private static final String PEDIDOS = "Pedidos ";

    private final DisponibilidadPedidos disponibilidad;

    /** Lo que envia el personal al pausar: el motivo (lo ve el cliente) y, si quiere, la hora de vuelta (HH:MM). */
    public record PeticionPausa(String motivo, String hasta) {
    }

    /** Los minutos de mas que se tarda ahora, de 0 a 120. */
    public record PeticionMinutos(Integer minutos) {
    }

    public DisponibilidadPedidosController(DisponibilidadPedidos disponibilidad) {
        this.disponibilidad = disponibilidad;
    }

    @GetMapping({"", "/"})
    public List<DisponibilidadPedidos.Estado> estados() {
        return disponibilidad.estados();
    }

    @PutMapping("/{tipo}/pausa")
    @Auditar(AccionAuditoria.PEDIDOS_PAUSADOS)
    public ResponseEntity<?> pausar(@PathVariable String tipo, @RequestBody(required = false) PeticionPausa peticion,
                                    Authentication autenticacion) {
        return cambiar(tipo, t -> {
            DisponibilidadPedidos.Estado estado = disponibilidad.pausar(t, peticion == null ? null : peticion.motivo(),
                    peticion == null ? null : peticion.hasta(), autenticacion.getName());
            Auditoria.detalle(PEDIDOS + t + " en pausa"
                    + (estado.pausaHasta() == null ? "" : " hasta " + estado.pausaHasta())
                    + (estado.motivoPausa() == null ? "" : ": " + estado.motivoPausa()));
            return estado;
        });
    }

    @DeleteMapping("/{tipo}/pausa")
    @Auditar(AccionAuditoria.PEDIDOS_REANUDADOS)
    public ResponseEntity<?> reanudar(@PathVariable String tipo, Authentication autenticacion) {
        return cambiar(tipo, t -> {
            Auditoria.detalle(PEDIDOS + t + " reanudados");
            return disponibilidad.reanudar(t, autenticacion.getName());
        });
    }

    @PutMapping("/{tipo}/minutos-extra")
    @Auditar(AccionAuditoria.TIEMPO_ESTIMADO_CAMBIADO)
    public ResponseEntity<?> minutosExtra(@PathVariable String tipo, @RequestBody(required = false) PeticionMinutos peticion,
                                          Authentication autenticacion) {
        return cambiar(tipo, t -> {
            Integer minutos = peticion == null ? null : peticion.minutos();
            DisponibilidadPedidos.Estado estado = disponibilidad.minutosExtra(t, minutos, autenticacion.getName());
            Auditoria.detalle(PEDIDOS + t + ": " + estado.minutosExtra() + " min de más");
            return estado;
        });
    }

    /** Hace el cambio con la forma de pedir de la ruta: 404 si no existe, 400 con el motivo si no vale. */
    private ResponseEntity<?> cambiar(String tipo, Function<TipoPedido, DisponibilidadPedidos.Estado> cambio) {
        TipoPedido valor;
        try {
            valor = TipoPedido.valueOf(tipo.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from("No existe esa forma de pedir."));
        }
        try {
            return ResponseEntity.ok(cambio.apply(valor));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        }
    }
}
