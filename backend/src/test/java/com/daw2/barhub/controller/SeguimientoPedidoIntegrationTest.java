package com.daw2.barhub.controller;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Seguimiento y cancelacion por el enlace del pedido, sin cuenta, y lo que ya no se puede hacer con
 * un pedido: borrarlo ni cambiar sus lineas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SeguimientoPedidoIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private PedidoRepository pedidoRepository;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @MockitoBean
    private CorreoService correo;

    private Long producto;

    @BeforeEach
    void crearProducto() {
        Producto tortilla = new Producto();
        tortilla.setNombre("Tortilla de seguimiento");
        tortilla.setPrecio(4.5);
        tortilla.setTipoProducto(TipoProducto.TAPA);
        producto = productoRepository.saveAndFlush(tortilla).getId();
    }

    /** Pide para recoger sin cuenta y devuelve el id y el token del enlace. */
    private Map<?, ?> pedirSinCuenta() throws Exception {
        String cuerpo = mapper.writeValueAsString(Map.of(
                "tipoPedido", "RECOGER", "telefonoContacto", "600000000", "metodoPago", "EFECTIVO",
                "detalles", List.of(Map.of("id_producto", producto, "cantidad", 1))));
        String respuesta = mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token_seguimiento").isString())
                .andExpect(jsonPath("$.cancelable_hasta").exists())
                .andReturn().getResponse().getContentAsString();
        return mapper.readValue(respuesta, Map.class);
    }

    @Test
    void conElEnlaceSeSigueElPedidoSinDatosDeContactoYSinElSeDa404() throws Exception {
        Map<?, ?> pedido = pedirSinCuenta();
        Object id = pedido.get("id");

        mvc.perform(get("/pedidos/{id}/seguimiento", id).param("t", (String) pedido.get("token_seguimiento")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.telefono_contacto").doesNotExist())
                .andExpect(jsonPath("$.token_seguimiento").doesNotExist());
        mvc.perform(get("/pedidos/{id}/seguimiento", id).param("t", "token-inventado-0123456"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/pedidos/{id}/seguimiento", id)).andExpect(status().isNotFound());
    }

    @Test
    void elClienteCancelaConSuEnlaceUnaSolaVezYQuedaEnLaAuditoria() throws Exception {
        Map<?, ?> pedido = pedirSinCuenta();
        Object id = pedido.get("id");
        String cancelar = mapper.writeValueAsString(Map.of("token", pedido.get("token_seguimiento")));

        mvc.perform(post("/pedidos/{id}/seguimiento/cancelar", id).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("token", "token-inventado-0123456"))))
                .andExpect(status().isNotFound());
        mvc.perform(post("/pedidos/{id}/seguimiento/cancelar", id).contentType(MediaType.APPLICATION_JSON).content(cancelar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"))
                .andExpect(jsonPath("$.motivo_cancelacion").value("CANCELADO_POR_EL_CLIENTE"));
        mvc.perform(post("/pedidos/{id}/seguimiento/cancelar", id).contentType(MediaType.APPLICATION_JSON).content(cancelar))
                .andExpect(status().isConflict());

        assertThat(auditoria.findAll()).anyMatch(e -> e.getAccion() == AccionAuditoria.PEDIDO_CANCELADO
                && ("Pedido #" + id).equals(e.getObjetivo()));
    }

    @Test
    void unPedidoNoSeBorraNiSeLeCambianLasLineasNiSeCancelaPorElPut() throws Exception {
        Long id = ((Number) pedirSinCuenta().get("id")).longValue();

        mvc.perform(delete("/pedidos/{id}", id).with(user("seg_admin").roles("ADMIN")))
                .andExpect(r -> assertThat(r.getResponse().getStatus()).isGreaterThanOrEqualTo(400));
        mvc.perform(post("/detalles_pedidos/").with(user("seg_admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(r -> assertThat(r.getResponse().getStatus()).isGreaterThanOrEqualTo(400));
        mvc.perform(put("/pedidos/{id}", id).with(user("seg_emp").roles("EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CANCELADO\"}"))
                .andExpect(status().isBadRequest());

        assertThat(pedidoRepository.findById(id).orElseThrow().getEstado()).isEqualTo(EstadoPedido.PENDIENTE);
    }

    @Test
    void elPersonalCancelaConMotivoYElPedidoNoVuelveAlCobroEnEfectivo() throws Exception {
        Long id = ((Number) pedirSinCuenta().get("id")).longValue();

        mvc.perform(post("/pedidos/{id}/cancelar", id).with(user("seg_emp").roles("EMPLEADO"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"AGOTADO\",\"nota\":\"sin huevos\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedido.estado").value("CANCELADO"))
                .andExpect(jsonPath("$.pedido.nota_cancelacion").value("sin huevos"));

        mvc.perform(get("/pedidos/pendientes-efectivo").with(user("seg_emp").roles("EMPLEADO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
    }
}
