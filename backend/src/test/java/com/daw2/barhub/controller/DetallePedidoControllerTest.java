package com.daw2.barhub.controller;

import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.repository.DetallePedidoRepository;
import com.daw2.barhub.service.DetallePedidoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DetallePedidoControllerTest {

    @Mock
    private DetallePedidoRepository detallePedidoRepository;

    @Mock
    private DetallePedidoService detallePedidoService;

    @InjectMocks
    private DetallePedidoController controller;

    private int codigo(ResponseEntity<?> r) {
        return r.getStatusCode().value();
    }

    @Test
    void index_devuelve_una_lista_vacia_si_no_hay_detalles() {
        assertTrue(controller.index().isEmpty());
    }

    @Test
    void show_responde_400_si_no_se_encuentra() {
        when(detallePedidoService.findById(1L)).thenThrow(new RuntimeException("no existe"));
        assertEquals(400, codigo(controller.show(1L)));
    }

    @Test
    void detalles_de_un_pedido_se_leen_del_repositorio() {
        DetallePedido detalle = mock(DetallePedido.class);
        when(detallePedidoRepository.findByPedidoId(3L)).thenReturn(List.of(detalle));
        ResponseEntity<List<DetallePedido>> r = controller.getDetallesByPedidoId(3L);
        assertEquals(200, codigo(r));
        assertEquals(1, r.getBody().size());
    }
}
