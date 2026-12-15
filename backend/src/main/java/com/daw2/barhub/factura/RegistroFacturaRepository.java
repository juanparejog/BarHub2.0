package com.daw2.barhub.factura;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

public interface RegistroFacturaRepository extends JpaRepository<RegistroFactura, Long> {

    List<RegistroFactura> findByPedidoIdOrderByIdAsc(Long pedidoId);

    List<RegistroFactura> findByNumSerieOrderByIdAsc(String numSerie);

    Page<RegistroFactura> findAllByOrderByIdDesc(Pageable pagina);

    /** Toda la cadena en orden, para comprobarla sin cargarla entera en memoria. */
    Stream<RegistroFactura> findAllByOrderByIdAsc();

    /** Los siguientes por enviar, en el orden de la cadena: como mucho 1000, lo que admite un envio. */
    List<RegistroFactura> findTop1000ByEstadoEnvioOrderByIdAsc(EstadoEnvio estado);

    long countByEstadoEnvio(EstadoEnvio estado);

    List<RegistroFactura> findByEstadoEnvioInOrderByIdAsc(Collection<EstadoEnvio> estados);
}
