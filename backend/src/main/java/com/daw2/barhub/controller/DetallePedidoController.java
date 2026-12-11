package com.daw2.barhub.controller;

import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.repository.DetallePedidoRepository;
import com.daw2.barhub.service.DetallePedidoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Lineas de pedido, solo de lectura (personal y administrador). Se crean con su pedido y no se
 * cambian ni se borran: un cambio de precio o de cantidad sin rastro descuadraria la caja.
 */
@Slf4j
@RestController
@RequestMapping("/detalles_pedidos")
public class DetallePedidoController {

    @Autowired
    private DetallePedidoRepository detallePedidoRepository;

    @Autowired
    private DetallePedidoService detallePedidoService;

    @GetMapping("/")
    public List<DetallePedidoDto> index() {
        return DetallePedidoDto.from(detallePedidoService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> show(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(DetallePedidoDto.from(detallePedidoService.findById(id)));
        } catch (Exception e) {
            log.error("Error al procesar la peticion", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ErrorDto.from("El detalle del pedido no ha sido encontrado."));
        }
    }

    @GetMapping("/pedido/{pedidoId}")
    public ResponseEntity<List<DetallePedido>> getDetallesByPedidoId(@PathVariable Long pedidoId) {
        List<DetallePedido> detalles = detallePedidoRepository.findByPedidoId(pedidoId);
        return ResponseEntity.ok(detalles);
    }
}
