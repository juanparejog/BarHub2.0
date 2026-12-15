package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.entity.Pedido;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    boolean existsByPagoId(String pagoId);

    Optional<Pedido> findByPagoId(String pagoId);

    /** Los pedidos de una cuenta de mesa, del primero al ultimo, con sus lineas. */
    @EntityGraph(attributePaths = {"detalles", "detalles.producto", "mesa"})
    List<Pedido> findByCuentaIdOrderByFechaAscIdAsc(Long cuentaId);

    // Los controladores convierten los pedidos a DTO con sus detalles fuera de la transaccion
    // (open-in-view desactivado), asi que los detalles y sus productos vienen en la misma consulta.
    @Override
    @EntityGraph(attributePaths = {"detalles", "detalles.producto", "mesa"})
    List<Pedido> findAll();

    @EntityGraph(attributePaths = {"detalles", "detalles.producto", "mesa"})
    Pedido findById(long pedidoId);

    @Query("SELECT DISTINCT p FROM Pedido p " +
            "LEFT JOIN FETCH p.detalles d " +
            "LEFT JOIN FETCH d.producto " +
            "WHERE p.user.id = :usuarioId")
    List<Pedido> findByUsuarioIdWithDetalles(@Param("usuarioId") Long usuarioId);

    @Query("SELECT p FROM Pedido p LEFT JOIN FETCH p.detalles")
    List<Pedido> findAllWithDetalles();

    @Query("SELECT p FROM Pedido p WHERE LOWER(p.metodoPago) = 'efectivo' AND p.estadoPago = 'PENDIENTE'")
    List<Pedido> findPedidosPendientesEfectivo();

    // Consulta para la vista de cobro en efectivo: sin los cancelados
    @EntityGraph(attributePaths = {"detalles", "detalles.producto", "mesa"})
    List<Pedido> findByMetodoPagoIgnoreCaseAndEstadoPagoAndEstadoNot(String metodoPago, EstadoPago estadoPago,
                                                                     EstadoPedido estado);

    // Por la hora del cobro; los pedidos cobrados antes de existir pagado_en, por la del pedido
    @Query("SELECT COALESCE(SUM(p.precioTotal), 0) FROM Pedido p " +
            "WHERE COALESCE(p.pagadoEn, p.fecha) BETWEEN :desde AND :hasta " +
            "AND LOWER(p.metodoPago) = 'efectivo' " +
            "AND p.estadoPago = com.daw2.barhub.model.enums.EstadoPago.COMPLETADO")
    BigDecimal sumVentasEfectivoEntreFechas(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    // Por la hora del cobro; los pedidos cobrados antes de existir pagado_en, por la del pedido
    @Query("SELECT COALESCE(SUM(p.precioTotal), 0) FROM Pedido p " +
            "WHERE COALESCE(p.pagadoEn, p.fecha) BETWEEN :desde AND :hasta " +
            "AND LOWER(p.metodoPago) = 'tarjeta' " +
            "AND p.estadoPago = com.daw2.barhub.model.enums.EstadoPago.COMPLETADO")
    BigDecimal sumVentasTarjetaEntreFechas(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}