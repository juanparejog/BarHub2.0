package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.service.ProveedorService;
import com.daw2.barhub.service.StockService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;

/**
 * Pantalla de stock del personal (empleados y administradores, ver SecurityConfig). Con «Stock de
 * productos» apagado en los ajustes, todo responde 409 con el motivo. Cada ajuste queda en la auditoria.
 * Elegir a que proveedor se le pide cada producto es de administradores y necesita «Ingredientes y
 * proveedores».
 */
@RestController
@RequestMapping("/stock")
public class StockController {

    private final StockService stockService;
    private final ProveedorService proveedorService;

    public StockController(StockService stockService, ProveedorService proveedorService) {
        this.stockService = stockService;
        this.proveedorService = proveedorService;
    }

    /** Unidades (null: sin contar), minimo (null: sin aviso) y si esta agotado a mano. */
    public record PeticionStock(Integer unidades, Integer minimo, Boolean agotado) {
    }

    /** Unidades que sumar (o quitar, en negativo). */
    public record PeticionSumar(Integer cantidad) {
    }

    /** A quien se le piden las unidades; null, a nadie. */
    public record PeticionProveedor(Long proveedorId) {
    }

    @GetMapping({"", "/"})
    public ResponseEntity<?> listar() {
        return responder(stockService::listar);
    }

    @PutMapping("/{id}")
    @Auditar(AccionAuditoria.STOCK_AJUSTADO)
    public ResponseEntity<?> ajustar(@PathVariable long id, @RequestBody PeticionStock peticion) {
        if (peticion == null) {
            return ResponseEntity.badRequest().body(ErrorDto.from("Faltan los datos del stock."));
        }
        return responder(() -> stockService.ajustar(id, peticion.unidades(), peticion.minimo(),
                Boolean.TRUE.equals(peticion.agotado())));
    }

    @PostMapping("/{id}/sumar")
    @Auditar(AccionAuditoria.STOCK_AJUSTADO)
    public ResponseEntity<?> sumar(@PathVariable long id, @RequestBody PeticionSumar peticion) {
        return responder(() -> stockService.sumar(id, peticion == null ? null : peticion.cantidad()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/proveedor")
    @Auditar(AccionAuditoria.PROVEEDOR_ASIGNADO)
    public ResponseEntity<?> asignarProveedor(@PathVariable long id, @RequestBody PeticionProveedor peticion) {
        return responder(() -> {
            proveedorService.asignarProducto(id, peticion == null ? null : peticion.proveedorId());
            return stockService.vistaDe(id);
        });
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
