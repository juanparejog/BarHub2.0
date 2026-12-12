package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.RitmoPedidos;
import com.daw2.barhub.model.enums.TipoPedido;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RitmoPedidosRepository extends JpaRepository<RitmoPedidos, TipoPedido> {
}
