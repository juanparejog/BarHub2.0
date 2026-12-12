package com.daw2.barhub.model.repository;

import com.daw2.barhub.model.entity.ElementoPlano;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ElementoPlanoRepository extends JpaRepository<ElementoPlano, Long> {

    List<ElementoPlano> findAllByOrderByIdAsc();
}
