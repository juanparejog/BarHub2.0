package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import com.jayway.jsonpath.JsonPath;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cuenta de una mesa de principio a fin: el primer pedido la abre y ocupa la mesa, cada comensal ve lo
 * suyo, se cobra por separado, no se cierra con algo sin servir o sin cobrar, se pasa a otra mesa y al
 * cerrarla la mesa queda libre. Y una mesa reservada no admite pedidos. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CuentaMesaIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private MesaServiceImpl mesas;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @MockitoBean
    private CorreoService correo;

    private static final RequestPostProcessor CAMARERA = user("cuenta_emp").roles("EMPLEADO");

    private Long bravas;
    private Long cerveza;
    private Mesa mesa;
    private Mesa otra;

    @BeforeEach
    void preparar() {
        bravas = producto("Bravas de la cuenta", 5.0, TipoProducto.TAPA);
        cerveza = producto("Caña de la cuenta", 2.0, TipoProducto.BEBIDA);
        mesa = mesa("CUENTA-1");
        otra = mesa("CUENTA-2");
    }

    private Long producto(String nombre, double precio, TipoProducto tipo) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setTipoProducto(tipo);
        return productoRepository.saveAndFlush(p).getId();
    }

    private Mesa mesa(String codigo) {
        Mesa m = new Mesa();
        m.setCodigoqr(codigo);
        m.setEstado(EstadoMesa.DISPONIBLE);
        return mesas.save(m);
    }

    /** Un cliente pide desde el QR de la mesa, con su nombre y el id de su movil. */
    private String pedir(Mesa enMesa, String comensal, String movil, Long producto, int cantidad) throws Exception {
        Map<String, Object> pedido = new HashMap<>(Map.of(
                "tipo_pedido", "MESA", "id_mesa", enMesa.getId(), "token_mesa", enMesa.getTokenQr(),
                "metodo_pago", "EFECTIVO",
                "detalles", List.of(Map.of("id_producto", producto, "cantidad", cantidad))));
        if (comensal != null) {
            pedido.put("comensal", comensal);
        }
        if (movil != null) {
            pedido.put("comensal_id", movil);
        }
        return mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(pedido)))
                .andReturn().getResponse().getContentAsString();
    }

    private String json(MockHttpServletRequestBuilder peticion, Object cuerpo) throws Exception {
        return mvc.perform(peticion.with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(cuerpo)))
                .andReturn().getResponse().getContentAsString();
    }

    private String estadoDe(Mesa m) throws Exception {
        String lista = mvc.perform(get("/mesas/")).andReturn().getResponse().getContentAsString();
        List<String> estados = JsonPath.read(lista, "$[?(@.id == " + m.getId() + ")].estado");
        return estados.get(0);
    }

    private void servir(Object pedidoId) throws Exception {
        json(put("/pedidos/" + pedidoId), Map.of("estado", "SERVIDO"));
    }

    @Test
    void elPrimerPedidoAbreLaCuentaYOcupaLaMesa_ylosSiguientesSeSuman() throws Exception {
        assertThat(estadoDe(mesa)).isEqualTo("DISPONIBLE");
        pedir(mesa, "Juan", "movil-de-juan-1234", bravas, 1);
        pedir(mesa, "Pepe", "movil-de-pepe-1234", cerveza, 2);
        pedir(mesa, null, null, cerveza, 1);

        assertThat(estadoDe(mesa)).isEqualTo("OCUPADA");
        String cuenta = mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidos.length()").value(3))
                .andExpect(jsonPath("$.total").value(11.0))
                .andExpect(jsonPath("$.pendiente").value(11.0))
                .andExpect(jsonPath("$.porComensal").value(true))
                .andExpect(jsonPath("$.comensales[0].nombre").value("Juan"))
                .andExpect(jsonPath("$.comensales[0].total").value(5.0))
                .andExpect(jsonPath("$.comensales[1].nombre").value("Pepe"))
                .andExpect(jsonPath("$.comensales[2].nombre").doesNotExist())
                .andExpect(jsonPath("$.noSePuedeCerrar").value(containsString("sin servir")))
                .andReturn().getResponse().getContentAsString();
        List<Object> comensales = JsonPath.read(cuenta, "$.pedidos[*].comensal");
        assertThat(comensales).containsExactly("Juan", "Pepe", null);

        // Ocupada no se pone a mano, y una mesa con la cuenta abierta no se reserva
        mvc.perform(patch("/mesas/" + mesa.getId() + "/estado").with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"OCUPADA\"}")).andExpect(status().isBadRequest());
        mvc.perform(patch("/mesas/" + mesa.getId() + "/estado").with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"RESERVADA\"}")).andExpect(status().isConflict());
    }

    @Test
    void seCobraPorComensalYNoSeCierraHastaQueEsteTodoServidoYCobrado() throws Exception {
        Object dejuan = JsonPath.read(pedir(mesa, "Juan", "movil-de-juan-1234", bravas, 1), "$.id");
        Object depepe = JsonPath.read(pedir(mesa, "Pepe", "movil-de-pepe-1234", cerveza, 2), "$.id");
        String cuenta = mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA)).andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(cuenta, "$.id");
        String claveJuan = JsonPath.read(cuenta, "$.comensales[0].clave");

        String cobrada = json(post("/cuentas/" + id + "/cobrar"), Map.of("metodo", "EFECTIVO", "comensal", claveJuan));
        assertThat(((Number) JsonPath.read(cobrada, "$.pendiente")).doubleValue()).isEqualTo(4.0);
        assertThat(((Number) JsonPath.read(cobrada, "$.comensales[0].pendiente")).doubleValue()).isZero();
        // Lo de Juan ya esta cobrado: no se cobra dos veces
        mvc.perform(post("/cuentas/" + id + "/cobrar").with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("metodo", "EFECTIVO", "comensal", claveJuan))))
                .andExpect(status().isConflict());

        servir(dejuan);
        servir(depepe);
        mvc.perform(post("/cuentas/" + id + "/cerrar").with(CAMARERA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("por cobrar")));

        // El resto con el datafono: cuenta como tarjeta, sin pago de Stripe
        String todo = json(post("/cuentas/" + id + "/cobrar"), Map.of("metodo", "DATAFONO"));
        List<Object> metodos = JsonPath.read(todo, "$.pedidos[*].metodo_pago");
        assertThat(metodos).containsExactly("efectivo", "tarjeta");
        mvc.perform(post("/cuentas/" + id + "/cerrar").with(CAMARERA)).andExpect(status().isOk());

        assertThat(estadoDe(mesa)).isEqualTo("DISPONIBLE");
        mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA)).andExpect(status().isNotFound());
        assertThat(auditoria.findAll()).anyMatch(e -> e.getAccion() == AccionAuditoria.MESA_CUENTA_COBRADA)
                .anyMatch(e -> e.getAccion() == AccionAuditoria.MESA_CUENTA_CERRADA);

        // El siguiente pedido en la mesa abre una cuenta nueva
        pedir(mesa, "Ana", null, cerveza, 1);
        String nueva = mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA)).andReturn().getResponse().getContentAsString();
        assertThat((Integer) JsonPath.read(nueva, "$.id")).isNotEqualTo(id);
    }

    @Test
    void laCuentaSePasaAOtraMesaLibre() throws Exception {
        pedir(mesa, "Juan", null, bravas, 1);
        pedir(otra, "Eva", null, bravas, 1);
        Mesa tercera = mesa("CUENTA-3");
        Integer id = JsonPath.read(mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA))
                .andReturn().getResponse().getContentAsString(), "$.id");

        // A una mesa con su propia cuenta, no
        mvc.perform(post("/cuentas/" + id + "/mover").with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                .content("{\"mesa\":" + otra.getId() + "}")).andExpect(status().isConflict());

        String movida = json(post("/cuentas/" + id + "/mover"), Map.of("mesa", tercera.getId()));
        assertThat((Integer) JsonPath.read(movida, "$.mesaId")).isEqualTo(tercera.getId().intValue());
        List<Object> mesasDeLosPedidos = JsonPath.read(movida, "$.pedidos[*].id_mesa");
        assertThat(mesasDeLosPedidos).containsOnly(tercera.getId().intValue());
        assertThat(estadoDe(mesa)).isEqualTo("DISPONIBLE");
        assertThat(estadoDe(tercera)).isEqualTo("OCUPADA");
    }

    @Test
    void unaMesaReservadaNoAdmitePedidosHastaQuitarLaReserva() throws Exception {
        String reservada = json(patch("/mesas/" + mesa.getId() + "/estado"), Map.of("estado", "RESERVADA", "nota", "  García,\n21:30 "));
        assertThat((String) JsonPath.read(reservada, "$.nota_reserva")).isEqualTo("García, 21:30");
        // La nota es para el personal: la lista publica no la lleva
        assertThat(mvc.perform(get("/mesas/")).andReturn().getResponse().getContentAsString()).doesNotContain("García");

        assertThat((String) JsonPath.read(pedir(mesa, "Juan", null, bravas, 1), "$.message")).contains("reservada");

        json(patch("/mesas/" + mesa.getId() + "/estado"), Map.of("estado", "DISPONIBLE"));
        assertThat((Object) JsonPath.read(pedir(mesa, "Juan", null, bravas, 1), "$.id")).isNotNull();
    }

    @Test
    void sinLaCuentaPorComensalElNombreNoSeGuardaYLaCuentaSeCobraEntera() throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = componentes[i].getName().equals("cuentaPorComensal") ? Boolean.FALSE
                    : componentes[i].getAccessor().invoke(base);
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));

        assertThat((Object) JsonPath.read(pedir(mesa, "Juan", "movil-de-juan-1234", bravas, 1), "$.comensal")).isNull();
        String cuenta = mvc.perform(get("/cuentas/mesa/" + mesa.getId()).with(CAMARERA))
                .andExpect(jsonPath("$.porComensal").value(false))
                .andExpect(jsonPath("$.comensales.length()").value(0))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(cuenta, "$.id");
        mvc.perform(post("/cuentas/" + id + "/cobrar").with(CAMARERA).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("metodo", "EFECTIVO", "comensal", "n:juan"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("por comensal")));
    }

    @Test
    void lasCuentasSonSoloDelPersonal() throws Exception {
        mvc.perform(get("/cuentas/abiertas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/abiertas").with(user("cuenta_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/cuentas/abiertas").with(CAMARERA)).andExpect(status().isOk());
    }
}
