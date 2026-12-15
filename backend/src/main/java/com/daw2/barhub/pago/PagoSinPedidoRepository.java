package com.daw2.barhub.pago;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

public interface PagoSinPedidoRepository extends JpaRepository<PagoSinPedido, String> {

    boolean existsByPagoIdAndDevueltoEnIsNotNull(String pagoId);

    /** Los que siguen esperando su pedido desde antes de ese momento. */
    List<PagoSinPedido> findByDevueltoEnIsNullAndCobradoEnBefore(Instant limite);

    @Transactional
    @Modifying
    @Query("DELETE FROM PagoSinPedido p WHERE p.devueltoEn < :limite")
    int borrarDevueltosAntesDe(@Param("limite") Instant limite);
}
