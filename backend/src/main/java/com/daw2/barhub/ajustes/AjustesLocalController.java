package com.daw2.barhub.ajustes;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.auditoria.Auditoria;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Ajustes del local: los lee cualquiera (portada, carta, contacto y aviso legal) y solo el
 * administrador los cambia (ver SecurityConfig).
 */
@RestController
@RequestMapping("/ajustes")
public class AjustesLocalController {

    private final AjustesLocalService service;

    public AjustesLocalController(AjustesLocalService service) {
        this.service = service;
    }

    @GetMapping
    public AjustesLocalDto obtener() {
        return service.obtener();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping
    @Auditar(AccionAuditoria.AJUSTES_CAMBIADOS)
    public ResponseEntity<?> guardar(@RequestBody AjustesLocalDto ajustes) {
        try {
            List<String> cambiados = service.guardar(ajustes);
            Auditoria.detalle(cambiados.isEmpty() ? "Sin cambios" : "Cambiados: " + String.join(", ", cambiados));
            return ResponseEntity.ok(service.obtener());
        } catch (AjustesLocalService.AjustesNoValidosException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "errores", e.getErrores()));
        }
    }
}
