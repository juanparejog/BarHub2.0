package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalRepository;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Stock de productos: las unidades bajan al pedir y solo si quedan, vuelven al cancelar, lo agotado no
 * se puede pedir y la pantalla de stock del personal queda en la auditoria. Con la funcion apagada
 * todo se puede pedir y la pantalla responde 409. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StockIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @Autowired
    private AjustesLocalRepository ajustesRepository;
    @MockitoBean
    private CorreoService correo;

    private static final RequestPostProcessor CAMARERO = user("stock_emp").roles("EMPLEADO");

    private Long cocacola;
    private Long tortilla;

    @BeforeEach
    void preparar() throws Exception {
        cocacola = producto("Coca-Cola del stock", 2.0, TipoProducto.BEBIDA);
        tortilla = producto("Tortilla del stock", 4.0, TipoProducto.TAPA);
    }

    private Long producto(String nombre, double precio, TipoProducto tipo) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setTipoProducto(tipo);
        return productoRepository.saveAndFlush(p).getId();
    }

    /** Los ajustes de siempre con «Stock de productos» encendido o apagado. */
    private void stock(boolean activo) throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = componentes[i].getName().equals("stockProductos") ? Boolean.valueOf(activo)
                    : componentes[i].getAccessor().invoke(base);
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
    }

    /** Un pedido para recoger en efectivo, sin cuenta. */
    private MockHttpServletResponse pedir(Map<Long, Integer> lineas) throws Exception {
        Map<String, Object> pedido = new HashMap<>(Map.of(
                "tipo_pedido", "RECOGER", "telefono_contacto", "600000000", "metodo_pago", "EFECTIVO",
                "detalles", lineas.entrySet().stream()
                        .map(l -> Map.of("id_producto", l.getKey(), "cantidad", l.getValue())).toList()));
        return mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(pedido)))
                .andReturn().getResponse();
    }

    private MockHttpServletResponse ajustar(Long id, Integer unidades, Integer minimo, boolean agotado) throws Exception {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("unidades", unidades);
        cuerpo.put("minimo", minimo);
        cuerpo.put("agotado", agotado);
        return mvc.perform(put("/stock/" + id).with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(cuerpo))).andReturn().getResponse();
    }

    private MockHttpServletResponse sumar(Long id, int cantidad) throws Exception {
        return mvc.perform(post("/stock/" + id + "/sumar").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"cantidad\":" + cantidad + "}")).andReturn().getResponse();
    }

    private Integer unidades(Long id) {
        return productoRepository.existencias(id).orElseThrow().stock();
    }

    /** El campo de un elemento de una lista JSON, buscado por su id. */
    private static Object campo(String lista, Long id, String campo) {
        List<Object> valores = JsonPath.read(lista, "$[?(@.id == " + id + ")]." + campo);
        assertThat(valores).hasSize(1);
        return valores.get(0);
    }

    private static String mensaje(MockHttpServletResponse respuesta) throws Exception {
        return JsonPath.read(respuesta.getContentAsString(StandardCharsets.UTF_8), "$.message");
    }

    @Test
    void lasUnidadesBajanAlPedirSoloSiQuedanYVuelvenAlCancelar() throws Exception {
        stock(true);
        assertThat(ajustar(cocacola, 3, 1, false).getStatus()).isEqualTo(200);

        MockHttpServletResponse primero = pedir(Map.of(cocacola, 2));
        assertThat(primero.getStatus()).isEqualTo(201);
        assertThat(unidades(cocacola)).isEqualTo(1);

        MockHttpServletResponse sinBastantes = pedir(Map.of(cocacola, 2));
        assertThat(sinBastantes.getStatus()).isEqualTo(400);
        assertThat(mensaje(sinBastantes)).isEqualTo("Solo queda 1 de Coca-Cola del stock.");
        assertThat(unidades(cocacola)).isEqualTo(1);

        Integer id = JsonPath.read(primero.getContentAsString(), "$.id");
        mvc.perform(post("/pedidos/{id}/cancelar", id).with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"CLIENTE_SE_HA_IDO\"}"))
                .andExpect(status().isOk());
        assertThat(unidades(cocacola)).isEqualTo(3);
    }

    /**
     * Sin la transaccion de la prueba: el pedido va en la suya, como en produccion, y hay que ver que se
     * deshace entera. Lo que guarda se borra al terminar.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void siDeUnaLineaNoHayBastanteNoSeDescuentaNada() throws Exception {
        boolean habiaAjustes = ajustesRepository.existsById(AjustesLocal.FILA_UNICA);
        try {
            stock(true);
            ajustar(cocacola, 5, null, false);
            ajustar(tortilla, 1, null, false);

            MockHttpServletResponse respuesta = pedir(Map.of(cocacola, 2, tortilla, 2));

            assertThat(respuesta.getStatus()).isEqualTo(400);
            assertThat(unidades(cocacola)).isEqualTo(5);
            assertThat(unidades(tortilla)).isEqualTo(1);
        } finally {
            if (habiaAjustes) {
                stock(false);
            } else {
                ajustesRepository.deleteById(AjustesLocal.FILA_UNICA);
            }
            productoRepository.deleteAllById(List.of(cocacola, tortilla));
            auditoria.deleteAll(auditoria.findAll().stream()
                    .filter(e -> e.getAccion() == AccionAuditoria.STOCK_AJUSTADO).toList());
        }
    }

    @Test
    void loAgotadoNoSePuedePedirYLaCartaLoMarca() throws Exception {
        stock(true);
        ajustar(tortilla, null, null, true);

        MockHttpServletResponse respuesta = pedir(Map.of(tortilla, 1));
        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(mensaje(respuesta)).isEqualTo("«Tortilla del stock» está agotado.");

        mvc.perform(get("/productos/agotados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@ == " + tortilla + ")]").isNotEmpty())
                .andExpect(jsonPath("$[?(@ == " + cocacola + ")]").isEmpty());
        String carta = mvc.perform(get("/productos/")).andReturn().getResponse().getContentAsString();
        assertThat(campo(carta, tortilla, "agotado")).isEqualTo(true);
        assertThat(campo(carta, cocacola, "agotado")).isEqualTo(false);
        // Sin unidades (aunque no este marcado) tambien cuenta como agotado
        ajustar(cocacola, 0, null, false);
        mvc.perform(get("/productos/" + cocacola)).andExpect(jsonPath("$.agotado").value(true));
    }

    @Test
    void sumarYRestarNoPisanLoVendidoYNoBajanDeCero() throws Exception {
        stock(true);
        assertThat(sumar(cocacola, 1).getStatus()).isEqualTo(400);
        assertThat(mensaje(sumar(cocacola, 1))).contains("no lleva la cuenta de unidades");

        ajustar(cocacola, 2, 5, false);
        MockHttpServletResponse mas = sumar(cocacola, 1);
        assertThat(mas.getStatus()).isEqualTo(200);
        assertThat((Integer) JsonPath.read(mas.getContentAsString(), "$.unidades")).isEqualTo(3);
        assertThat((Boolean) JsonPath.read(mas.getContentAsString(), "$.bajoMinimo")).isTrue();

        assertThat(sumar(cocacola, -1).getStatus()).isEqualTo(200);
        assertThat(unidades(cocacola)).isEqualTo(2);
        MockHttpServletResponse demasiado = sumar(cocacola, -5);
        assertThat(demasiado.getStatus()).isEqualTo(400);
        assertThat(mensaje(demasiado)).contains("hay 2");
        assertThat(sumar(cocacola, 0).getStatus()).isEqualTo(400);
        assertThat(ajustar(cocacola, -1, null, false).getStatus()).isEqualTo(400);
        assertThat(unidades(cocacola)).isEqualTo(2);
    }

    @Test
    void cadaAjusteAManoQuedaEnLaAuditoriaConElAntesYElDespues() throws Exception {
        stock(true);
        ajustar(cocacola, 10, 3, false);
        sumar(cocacola, -1);

        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.STOCK_AJUSTADO)
                .extracting(e -> e.getDetalle())
                .contains("Coca-Cola del stock: sin contar unidades, sin mínimo, no agotado a 10 unidades, mínimo 3, no agotado",
                        "Coca-Cola del stock: 10 a 9 unidades");
    }

    @Test
    void conLaFuncionApagadaTodoSePuedePedirYLaPantallaNoAbre() throws Exception {
        stock(true);
        ajustar(tortilla, 1, null, true);
        stock(false);

        assertThat(pedir(Map.of(tortilla, 3)).getStatus()).isEqualTo(201);
        assertThat(unidades(tortilla)).isEqualTo(1);
        mvc.perform(get("/stock").with(CAMARERO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("desactivado")));
        assertThat(ajustar(tortilla, 5, null, false).getStatus()).isEqualTo(409);
        mvc.perform(get("/productos/agotados")).andExpect(jsonPath("$.length()").value(0));
        String carta = mvc.perform(get("/productos/")).andReturn().getResponse().getContentAsString();
        assertThat(campo(carta, tortilla, "agotado")).isEqualTo(false);
    }

    @Test
    void unPedidoHechoConLaFuncionApagadaNoDevuelveUnidadesAlCancelarlo() throws Exception {
        stock(true);
        ajustar(cocacola, 4, null, false);
        stock(false);
        Integer id = JsonPath.read(pedir(Map.of(cocacola, 2)).getContentAsString(), "$.id");
        stock(true);

        mvc.perform(post("/pedidos/{id}/cancelar", id).with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"ERROR_AL_PEDIR\"}"))
                .andExpect(status().isOk());
        assertThat(unidades(cocacola)).isEqualTo(4);
    }

    @Test
    void laPantallaDeStockEsSoloDelPersonal() throws Exception {
        stock(true);
        mvc.perform(get("/stock")).andExpect(status().isUnauthorized());
        mvc.perform(get("/stock").with(user("stock_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(put("/stock/" + cocacola).with(user("stock_cli").roles("CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"unidades\":99}")).andExpect(status().isForbidden());
        String lista = mvc.perform(get("/stock").with(CAMARERO))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(campo(lista, cocacola, "nombre")).isEqualTo("Coca-Cola del stock");
    }
}
