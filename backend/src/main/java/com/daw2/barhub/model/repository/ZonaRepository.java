package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.Zona;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ZonaRepository extends JpaRepository<Zona, Long> {

    List<Zona> findAllByOrderByOrdenAscIdAsc();
}
