package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Mesa;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MesaRepository extends JpaRepository<Mesa, Long> {
    Mesa findById(long id);

    /**
     * La mesa bloqueada hasta el final de la transaccion: dos pedidos a la vez en una mesa libre no
     * abren dos cuentas.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Mesa m WHERE m.id = :id")
    Optional<Mesa> bloquear(@Param("id") Long id);
}
