package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.service.CuentaService;
import com.daw2.barhub.service.CuentaService.MetodoCobro;
import com.daw2.barhub.service.CuentaService.Resumen;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Supplier;

/**
 * Cuentas de las mesas para el personal (ver SecurityConfig): verlas, cobrarlas (entera o lo de un
 * comensal), cerrarlas y pasarlas a otra mesa. Los errores salen con su motivo: 404 si no existe, 400
 * si la peticion esta mal y 409 si la cuenta no esta para eso (cerrada, nada que cobrar, sin servir).
 */
@RestController
@RequestMapping("/cuentas")
public class CuentaController {

    private final CuentaService cuentaService;

    public CuentaController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    /** Que cobrar: lo pendiente entero o, con la clave de un comensal, solo lo suyo. */
    public record PeticionCobro(MetodoCobro metodo, String comensal) {
    }

    public record PeticionMover(Long mesa) {
    }

    @GetMapping("/abiertas")
    public List<Resumen> abiertas() {
        return cuentaService.abiertas();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> ver(@PathVariable long id) {
        return responder(() -> cuentaService.ver(id));
    }

    @GetMapping("/mesa/{mesaId}")
    public ResponseEntity<?> deMesa(@PathVariable long mesaId) {
        return responder(() -> cuentaService.deMesa(mesaId));
    }

    @PostMapping("/{id}/cobrar")
    @Auditar(AccionAuditoria.MESA_CUENTA_COBRADA)
    public ResponseEntity<?> cobrar(@PathVariable long id, @RequestBody PeticionCobro peticion) {
        String comensal = peticion == null || peticion.comensal() == null || peticion.comensal().isBlank()
                ? null : peticion.comensal();
        return responder(() -> cuentaService.cobrar(id, peticion == null ? null : peticion.metodo(), comensal));
    }

    @PostMapping("/{id}/cerrar")
    @Auditar(AccionAuditoria.MESA_CUENTA_CERRADA)
    public ResponseEntity<?> cerrar(@PathVariable long id, Authentication autenticacion) {
        return responder(() -> cuentaService.cerrar(id, autenticacion.getName()));
    }

    @PostMapping("/{id}/mover")
    @Auditar(AccionAuditoria.MESA_CUENTA_MOVIDA)
    public ResponseEntity<?> mover(@PathVariable long id, @RequestBody PeticionMover peticion) {
        return responder(() -> cuentaService.mover(id, peticion == null ? null : peticion.mesa()));
    }

    private static ResponseEntity<?> responder(Supplier<Resumen> accion) {
        try {
            return ResponseEntity.ok(accion.get());
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        }
    }
}
