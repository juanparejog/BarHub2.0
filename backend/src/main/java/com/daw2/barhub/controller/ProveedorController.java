package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.service.ProveedorService;
import com.daw2.barhub.service.ProveedorService.DatosProveedor;
import com.daw2.barhub.service.ProveedorService.Recepcion;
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
 * Proveedores y lista de la compra. El personal (empleados y administradores, ver SecurityConfig) ve
 * los proveedores y la lista, y marca lo recibido; dar de alta, cambiar y borrar proveedores es de
 * administradores. Con «Ingredientes y proveedores» apagado en los ajustes, todo responde 409 con el
 * motivo. Cada cambio queda en la auditoria.
 */
@RestController
@RequestMapping("/proveedores")
public class ProveedorController {

    private final ProveedorService proveedorService;

    public ProveedorController(ProveedorService proveedorService) {
        this.proveedorService = proveedorService;
    }

    @GetMapping({"", "/"})
    public ResponseEntity<?> listar() {
        return responder(proveedorService::listar);
    }

    @GetMapping("/lista-compra")
    public ResponseEntity<?> listaDeLaCompra() {
        return responder(proveedorService::listaDeLaCompra);
    }

    @PostMapping("/recibir")
    @Auditar(AccionAuditoria.COMPRA_RECIBIDA)
    public ResponseEntity<?> recibir(@RequestBody Recepcion recepcion) {
        return responder(() -> proveedorService.recibir(recepcion));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping({"", "/"})
    @Auditar(AccionAuditoria.PROVEEDOR_EDITADO)
    public ResponseEntity<?> crear(@RequestBody DatosProveedor datos) {
        return responder(() -> proveedorService.crear(datos));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    @Auditar(AccionAuditoria.PROVEEDOR_EDITADO)
    public ResponseEntity<?> editar(@PathVariable long id, @RequestBody DatosProveedor datos) {
        return responder(() -> proveedorService.editar(id, datos));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @Auditar(AccionAuditoria.PROVEEDOR_EDITADO)
    public ResponseEntity<?> borrar(@PathVariable long id) {
        ResponseEntity<?> respuesta = responder(() -> {
            proveedorService.borrar(id);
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
