package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import com.daw2.barhub.service.IngredienteService;
import com.daw2.barhub.service.ProveedorService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;

/**
 * Catalogo de ingredientes. El personal (empleados y administradores, ver SecurityConfig) lo ve y marca
 * cada ingrediente Disponible, Queda poco o Agotado; anadir, renombrar y borrar es de administradores.
 * Con «Ingredientes y proveedores» apagado en los ajustes, cada ruta responde 409 con el motivo. Cada cambio
 * queda en la auditoria.
 */
@RestController
@RequestMapping("/ingredientes")
public class IngredienteController {

    private final IngredienteService ingredienteService;
    private final ProveedorService proveedorService;

    public IngredienteController(IngredienteService ingredienteService, ProveedorService proveedorService) {
        this.ingredienteService = ingredienteService;
        this.proveedorService = proveedorService;
    }

    public record PeticionEstado(EstadoIngrediente estado) {
    }

    public record PeticionNombre(String nombre) {
    }

    /** A quien se le pide; null, a nadie. */
    public record PeticionProveedor(Long proveedorId) {
    }

    @GetMapping({"", "/"})
    public ResponseEntity<?> listar() {
        return responder(ingredienteService::listar);
    }

    @PutMapping("/{id}/estado")
    @Auditar(AccionAuditoria.INGREDIENTE_ESTADO_CAMBIADO)
    public ResponseEntity<?> cambiarEstado(@PathVariable long id, @RequestBody PeticionEstado peticion) {
        return responder(() -> ingredienteService.cambiarEstado(id, peticion == null ? null : peticion.estado()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping({"", "/"})
    @Auditar(AccionAuditoria.INGREDIENTE_EDITADO)
    public ResponseEntity<?> crear(@RequestBody PeticionNombre peticion) {
        return responder(() -> ingredienteService.crear(peticion == null ? null : peticion.nombre()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @Auditar(AccionAuditoria.INGREDIENTE_EDITADO)
    public ResponseEntity<?> renombrar(@PathVariable long id, @RequestBody PeticionNombre peticion) {
        return responder(() -> ingredienteService.renombrar(id, peticion == null ? null : peticion.nombre()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/proveedor")
    @Auditar(AccionAuditoria.PROVEEDOR_ASIGNADO)
    public ResponseEntity<?> asignarProveedor(@PathVariable long id, @RequestBody PeticionProveedor peticion) {
        return responder(() -> {
            proveedorService.asignarIngrediente(id, peticion == null ? null : peticion.proveedorId());
            return ingredienteService.vistaDe(id);
        });
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Auditar(AccionAuditoria.INGREDIENTE_EDITADO)
    public ResponseEntity<?> borrar(@PathVariable long id) {
        ResponseEntity<?> respuesta = responder(() -> {
            ingredienteService.borrar(id);
            return null;
        });
        return respuesta.getStatusCode().is2xxSuccessful() ? ResponseEntity.noContent().build() : respuesta;
    }

    private static ResponseEntity<?> responder(Supplier<?> accion) {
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
