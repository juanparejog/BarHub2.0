package com.daw2.barhub.service.impl;

import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.repository.DetallePedidoRepository;
import com.daw2.barhub.service.DetallePedidoService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DetallePedidoServiceImpl implements DetallePedidoService {

    private final DetallePedidoRepository detallePedidoRepository;

    public DetallePedidoServiceImpl(DetallePedidoRepository detallePedidoRepository) {
        this.detallePedidoRepository = detallePedidoRepository;
    }

    @Override
    public List<DetallePedido> findAll() {
        return detallePedidoRepository.findAll();
    }

    @Override
    public DetallePedido findById(long id) {
        return detallePedidoRepository.findDetallePedidoById(id);
    }
}
