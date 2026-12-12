package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.dto.MesaDto;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.service.CuentaService;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/mesas")
public class MesaController {

    private static final String MESA_NO_ENCONTRADA = "Mesa no encontrada.";
    private static final String CON_CUENTA = "La mesa tiene la cuenta abierta: ciérrala antes de reservarla.";

    private static final int NOTA_MAXIMA = 40;

    @Autowired
    private MesaServiceImpl mesaService;

    @Autowired
    private CuentaService cuentaService;

    /** Publico: la carta y la web lo leen. Con el estado de verdad; la nota de la reserva, solo al personal. */
    @GetMapping("/")
    public List<MesaDto> index(Authentication autenticacion) {
        return MesaDto.from(mesaService.findAll(), cuentaService.mesasOcupadas(), esPersonal(autenticacion));
    }

    @PostMapping("/")
    public ResponseEntity<?> create(@RequestBody MesaDto mesaDto) {
        String problema = mesaService.problemaConNumero(mesaDto.getNumero(), null);
        if (problema != null) {
            return ResponseEntity.badRequest().body(ErrorDto.from(problema));
        }
        try {
            Mesa mesa = mesaDto.to();
            mesaService.save(mesa);
            return ResponseEntity.status(HttpStatus.OK).body(MesaDto.from(mesa));
        } catch (Exception e) {
            log.error("Error al procesar la peticion", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ErrorDto.from("Mesa no guardada."));
        }
    }

    @GetMapping("{id}")
    public ResponseEntity<?> show(@PathVariable Long id) {
        Mesa mesa = null;
        try {
            mesa = mesaService.findById(id);
        } catch (Exception e) {
            log.warn("Mesa {} no encontrada", id);
        }
        if (mesa == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
        // El DTO: la entidad llevaria el token del QR a cualquiera (esta ruta es publica)
        return ResponseEntity.ok(MesaDto.from(mesa, cuentaService.tieneCuentaAbierta(id), false));
    }

    /** Enlace del QR de la mesa: su id y su token. Solo el personal, que es quien lo imprime (ver SecurityConfig). */
    public record QrMesa(Long mesa, String token) {
    }

    @GetMapping("{id}/qr")
    public ResponseEntity<?> qr(@PathVariable Long id) {
        Mesa mesa = mesaService.findById(id);
        if (mesa == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
        if (mesa.getTokenQr() == null) {
            mesa = mesaService.save(mesa);
        }
        return ResponseEntity.ok(new QrMesa(mesa.getId(), mesa.getTokenQr()));
    }

    /**
     * Token nuevo para el QR de la mesa: el QR impreso deja de valer y hay que imprimir el nuevo. Por
     * si se ha copiado o fotografiado el enlace. Solo el administrador.
     */
    @PostMapping("{id}/qr")
    @Auditar(AccionAuditoria.QR_MESA_RENOVADO)
    public ResponseEntity<?> renovarQr(@PathVariable Long id) {
        Mesa mesa = mesaService.findById(id);
        if (mesa == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
        mesa.setTokenQr(TokenMesa.nuevo());
        mesa = mesaService.save(mesa);
        Auditoria.detalle("Mesa " + mesa.numeroVisible() + " (" + mesa.getCodigoqr() + ")");
        return ResponseEntity.ok(new QrMesa(mesa.getId(), mesa.getTokenQr()));
    }

    @PutMapping("{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Mesa mesa) {
        if (mesa.getEstado() == EstadoMesa.RESERVADA && cuentaService.tieneCuentaAbierta(id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(CON_CUENTA));
        }
        String problema = mesaService.problemaConNumero(mesa.getNumero(), id);
        if (problema != null) {
            return ResponseEntity.badRequest().body(ErrorDto.from(problema));
        }
        try {
            Mesa mesaActualizada =  mesaService.update(id, mesa);
            return ResponseEntity.status(HttpStatus.OK).body(MesaDto.from(mesaActualizada, cuentaService.tieneCuentaAbierta(id), true));
        } catch (Exception e) {
            log.error("Error al procesar la peticion", e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
    }

    /**
     * Lo que se puede cambiar desde la sala: reservar la mesa (con una nota, «García, 21:30») o quitar la
     * reserva. Ocupada no se pone a mano: la mesa se ocupa con su primer pedido y queda libre al cerrar
     * la cuenta. Empleados y administradores (ver SecurityConfig).
     */
    public record CambioEstado(EstadoMesa estado, String nota) {
    }

    @PatchMapping("{id}/estado")
    public ResponseEntity<?> cambiarEstado(@PathVariable Long id, @RequestBody CambioEstado cambio) {
        if (cambio == null || cambio.estado() == null) {
            return ResponseEntity.badRequest().body(ErrorDto.from("Indica el estado: DISPONIBLE o RESERVADA."));
        }
        if (cambio.estado() == EstadoMesa.OCUPADA) {
            return ResponseEntity.badRequest().body(ErrorDto.from(
                    "Ocupada no se pone a mano: la mesa se ocupa con su primer pedido y se libera al cerrar la cuenta."));
        }
        String nota = cambio.nota() == null ? "" : cambio.nota().replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
        if (nota.length() > NOTA_MAXIMA) {
            return ResponseEntity.badRequest().body(ErrorDto.from(
                    "La nota de la reserva no puede pasar de " + NOTA_MAXIMA + " caracteres."));
        }
        Mesa mesa = mesaService.findById(id);
        if (mesa == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
        boolean conCuenta = cuentaService.tieneCuentaAbierta(id);
        if (cambio.estado() == EstadoMesa.RESERVADA && conCuenta) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(CON_CUENTA));
        }
        mesa.setEstado(cambio.estado());
        mesa.setNotaReserva(nota.isEmpty() ? null : nota);
        return ResponseEntity.ok(MesaDto.from(mesaService.save(mesa), conCuenta, true));
    }

    private static boolean esPersonal(Authentication autenticacion) {
        return autenticacion != null && autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(rol -> rol.equals("ROLE_EMPLEADO") || rol.equals("ROLE_ADMIN"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMesa(@PathVariable Long id) {
        mesaService.delete(id);
        return ResponseEntity.noContent().build(); // 204 No Content
    }
}