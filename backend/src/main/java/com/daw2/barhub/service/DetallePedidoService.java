package com.daw2.barhub.service;

import com.daw2.barhub.model.entity.DetallePedido;

import java.util.List;

/**
 * Lineas de pedido, solo de lectura: se crean con su pedido, con el precio de la carta, y ya no se
 * cambian (para corregir un pedido se cancela y se hace otro).
 */
public interface DetallePedidoService {
    List<DetallePedido> findAll();

    DetallePedido findById(long id);
}
