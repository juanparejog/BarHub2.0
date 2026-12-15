package com.daw2.barhub.factura;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface CadenaFacturasRepository extends JpaRepository<CadenaFacturas, Long> {

    /** La fila de la cadena, bloqueada hasta que acabe la transaccion. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CadenaFacturas c WHERE c.id = 1")
    Optional<CadenaFacturas> bloquear();
}
