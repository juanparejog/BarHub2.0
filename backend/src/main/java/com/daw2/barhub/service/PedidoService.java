package com.daw2.barhub.service;

import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.MotivoCancelacion;
import com.daw2.barhub.model.enums.TipoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Pedidos. No se borran ni se editan por partes: avanzan por los pasos de su tipo (PasosPedido), se
 * cobran o se cancelan con su motivo.
 */
public interface PedidoService {
    List<Pedido> findAll();

    Pedido findById(long id);

    List<Pedido> findByUsuarioIdWithDetalles(Long usuarioId);

    List<Pedido> findByUsername(String username);
    Pedido crearPedidoSeguro(PedidoDto pedidoDto, String username);

    /** Total de esas lineas con los precios de la carta; valida las lineas igual que al crear el pedido. */
    BigDecimal totalDe(List<DetallePedidoDto> detalles);

    /**
     * Lo mismo, y si llega el tipo de pedido, tambien las reglas del local para ese tipo (forma de pedir
     * aceptada, pausa y horario de pedidos, minimo y bebidas a domicilio y zona de reparto) con pago con
     * tarjeta: antes de cobrar, no despues.
     */
    BigDecimal totalDe(List<DetallePedidoDto> detalles, TipoPedido tipo, String codigoPostal);

    /**
     * Lo que el personal cambia de un pedido: el paso (segun su tipo), el cobro en efectivo y la
     * direccion y el telefono. Null si no existe.
     *
     * @throws IllegalArgumentException si el cambio no vale, con el motivo
     */
    Pedido updateFromDto(long id, PedidoDto pedidoDto);

    List<Pedido> findPedidosPendientesEfectivo();

    /** Resultado de cancelar: el pedido y, si el pago no se pudo devolver solo, que hacer. */
    record Cancelacion(Pedido pedido, String aviso) {
    }

    /**
     * Cancela el pedido desde el personal, con su motivo, en cualquier paso antes de entregarlo.
     * Devuelve el pago con tarjeta en Stripe; uno en efectivo ya cobrado queda como devuelto en mano.
     *
     * @throws jakarta.persistence.EntityNotFoundException si no existe
     * @throws IllegalStateException si ya esta entregado o cancelado
     */
    Cancelacion cancelar(long id, MotivoCancelacion motivo, String nota, String usuario);

    /**
     * Cancela el pedido desde quien lo hizo: con el token de su enlace o con su sesion, mientras esta
     * Pendiente y dentro de los minutos que da el local.
     *
     * @throws jakarta.persistence.EntityNotFoundException si no existe o no es suyo (mismo 404)
     * @throws IllegalStateException si ya no puede
     */
    Cancelacion cancelarComoCliente(long id, String token, String usuario);

    /**
     * El pedido para quien lo hizo: con el token de su enlace o con su sesion.
     *
     * @throws jakarta.persistence.EntityNotFoundException si no existe o no es suyo (mismo 404)
     */
    Pedido seguimiento(long id, String token, String usuario);

    /** Hasta cuando puede cancelarlo el cliente; null si ya no puede. */
    LocalDateTime cancelableHasta(Pedido pedido);
}
