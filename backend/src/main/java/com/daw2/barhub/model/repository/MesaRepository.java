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

    /** El numero mas alto que tiene una mesa (0 si ninguna tiene): la nueva lleva el siguiente. */
    @Query("SELECT COALESCE(MAX(m.numero), 0) FROM Mesa m")
    int numeroMasAlto();

    boolean existsByNumeroAndIdNot(Integer numero, Long id);

    boolean existsByNumero(Integer numero);

    boolean existsByCodigoqr(String codigoqr);

    /**
     * La mesa bloqueada hasta el final de la transaccion: dos pedidos a la vez en una mesa libre no
     * abren dos cuentas.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Mesa m WHERE m.id = :id")
    Optional<Mesa> bloquear(@Param("id") Long id);
}
