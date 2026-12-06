package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.dto.MesaDto;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/mesas")
public class MesaController {

    private static final String MESA_NO_ENCONTRADA = "Mesa no encontrada.";

    @Autowired
    private MesaServiceImpl mesaService;

    @GetMapping("/")
    public List<MesaDto> index() {
        return MesaDto.from(mesaService.findAll());
    }

    @PostMapping("/")
    public ResponseEntity<?> create(@RequestBody MesaDto mesaDto) {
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
        return ResponseEntity.ok(MesaDto.from(mesa));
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
        Auditoria.detalle("Mesa " + mesa.getId() + " (" + mesa.getCodigoqr() + ")");
        return ResponseEntity.ok(new QrMesa(mesa.getId(), mesa.getTokenQr()));
    }

    @PutMapping("{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Mesa mesa) {
        try {
            Mesa mesaActualizada =  mesaService.update(id, mesa);
            return ResponseEntity.status(HttpStatus.OK).body(MesaDto.from(mesaActualizada));
        } catch (Exception e) {
            log.error("Error al procesar la peticion", e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
    }

    /** Lo que se puede cambiar desde la sala: solo el estado. Empleados y administradores (ver SecurityConfig). */
    public record CambioEstado(EstadoMesa estado) {
    }

    @PatchMapping("{id}/estado")
    public ResponseEntity<?> cambiarEstado(@PathVariable Long id, @RequestBody CambioEstado cambio) {
        if (cambio == null || cambio.estado() == null) {
            return ResponseEntity.badRequest().body(ErrorDto.from("Indica el estado: DISPONIBLE, OCUPADA o RESERVADA."));
        }
        Mesa mesa = mesaService.findById(id);
        if (mesa == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(MESA_NO_ENCONTRADA));
        }
        mesa.setEstado(cambio.estado());
        return ResponseEntity.ok(MesaDto.from(mesaService.save(mesa)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMesa(@PathVariable Long id) {
        mesaService.delete(id);
        return ResponseEntity.noContent().build(); // 204 No Content
    }
}