package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Cuenta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CuentaRepository extends JpaRepository<Cuenta, Long> {

    Optional<Cuenta> findFirstByMesaIdAndCerradaEnIsNull(Long mesaId);

    @EntityGraph(attributePaths = "mesa")
    List<Cuenta> findByCerradaEnIsNull();

    @EntityGraph(attributePaths = "mesa")
    @Query("SELECT c FROM Cuenta c WHERE c.id = :id")
    Optional<Cuenta> conMesa(@Param("id") Long id);

    /** Mesas con la cuenta abierta: las ocupadas. */
    @Query("SELECT c.mesa.id FROM Cuenta c WHERE c.cerradaEn IS NULL")
    List<Long> mesasConCuentaAbierta();
}
