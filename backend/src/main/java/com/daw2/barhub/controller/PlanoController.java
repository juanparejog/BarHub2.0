package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.service.PlanoService;
import com.daw2.barhub.service.PlanoService.Plano;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;

/**
 * Plano de la sala: zonas, mesas colocadas y elementos fijos. El personal lo lee para ver las mesas
 * en el plano; solo el administrador lo guarda, entero y con la version que leyo (ver SecurityConfig y
 * {@link PlanoService}). Con «Mapa de mesas» apagado en los ajustes, responde 409 con el motivo.
 */
@Slf4j
@RestController
@RequestMapping("/plano")
public class PlanoController {

    private final PlanoService planoService;

    public PlanoController(PlanoService planoService) {
        this.planoService = planoService;
    }

    @GetMapping
    public ResponseEntity<?> leer() {
        return responder(planoService::leer);
    }

    @PutMapping
    @Auditar(AccionAuditoria.PLANO_GUARDADO)
    public ResponseEntity<?> guardar(@RequestBody Plano plano) {
        return responder(() -> planoService.guardar(plano));
    }

    private static ResponseEntity<?> responder(Supplier<?> accion) {
        try {
            return ResponseEntity.ok(accion.get());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            // Otro cambio a la vez (una mesa nueva con el mismo numero desde su pantalla)
            log.warn("Plano no guardado: {}", e.getMostSpecificCause().getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(
                    "No se ha podido guardar el plano porque algo ha cambiado a la vez. Recarga y vuelve a intentarlo."));
        }
    }
}
