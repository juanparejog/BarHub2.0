package com.daw2.barhub.service;

import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.TipoPedido;

import java.math.BigDecimal;
import java.util.List;

public interface PedidoService {
    Pedido save(Pedido entity);

    List<Pedido> findAll();

    Pedido findById(long id);

    void delete(long id);

    Pedido update(long id, Pedido entity);

    List<Pedido> findByUsuarioIdWithDetalles(Long usuarioId);

    List<Pedido> findByUsername(String username);
    Pedido crearPedidoSeguro(PedidoDto pedidoDto, String username);

    /** Total de esas lineas con los precios de la carta; valida las lineas igual que al crear el pedido. */
    BigDecimal totalDe(List<DetallePedidoDto> detalles);

    /**
     * Lo mismo, y si llega el tipo de pedido, tambien las reglas del local para ese tipo (forma de pedir
     * aceptada, minimo y bebidas a domicilio) con pago con tarjeta: antes de cobrar, no despues.
     */
    BigDecimal totalDe(List<DetallePedidoDto> detalles, TipoPedido tipo);
    Pedido updateFromDto(long id, PedidoDto pedidoDto);

    List<Pedido> findPedidosPendientesEfectivo();
}