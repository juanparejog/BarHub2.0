package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.IngredienteRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.model.repository.ProveedorRepository;
import com.daw2.barhub.service.impl.ProductoServiceImpl;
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
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proveedores y lista de la compra: el administrador da de alta proveedores y dice a quien se le pide
 * cada ingrediente y cada producto; la lista junta por proveedor lo que falta y «Recibido» lo repone.
 * La pantalla entera cuelga de «Ingredientes y proveedores». Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProveedoresIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProductoServiceImpl productoService;
    @Autowired
    private ProductoRepository productos;
    @Autowired
    private IngredienteRepository ingredientes;
    @Autowired
    private ProveedorRepository proveedores;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @MockitoBean
    private CorreoService correo;

    private static final RequestPostProcessor CAMARERO = user("prov_emp").roles("EMPLEADO");
    private static final RequestPostProcessor ADMIN = user("prov_admin").roles("ADMIN");

    private Long latas;
    private Long ensalada;

    @BeforeEach
    void preparar() {
        latas = producto("Refresco de proveedores", 2, 5);
        ensalada = productoService.save(nuevo("Ensalada de proveedores", null, null,
                new IngredienteProducto("Lechuga prov", false), new IngredienteProducto("Cebolla prov", true))).getId();
    }

    private Long producto(String nombre, Integer unidades, Integer minimo) {
        return productoService.save(nuevo(nombre, unidades, minimo)).getId();
    }

    private static Producto nuevo(String nombre, Integer unidades, Integer minimo, IngredienteProducto... suyos) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setPrecio(2.0);
        p.setTipoProducto(TipoProducto.TAPA);
        p.setStock(unidades);
        p.setStockMinimo(minimo);
        p.indicarIngredientes(List.of(suyos));
        return p;
    }

    /** Los ajustes de siempre con el stock y los ingredientes encendidos o apagados. */
    private void funciones(boolean stock, boolean ingredientesYProveedores) throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = switch (componentes[i].getName()) {
                case "stockProductos" -> Boolean.valueOf(stock);
                case "ingredientesProveedores" -> Boolean.valueOf(ingredientesYProveedores);
                default -> componentes[i].getAccessor().invoke(base);
            };
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
    }

    private Long ingrediente(String nombre) {
        return ingredientes.buscarPorNombre(nombre).orElseThrow().getId();
    }

    private void estado(String nombre, EstadoIngrediente estado) {
        var i = ingredientes.buscarPorNombre(nombre).orElseThrow();
        i.setEstado(estado);
        ingredientes.saveAndFlush(i);
    }

    private Long crear(String cuerpo) throws Exception {
        String json = json(mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk()).andReturn().getResponse());
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static String json(MockHttpServletResponse respuesta) throws Exception {
        return respuesta.getContentAsString(StandardCharsets.UTF_8);
    }

    private String listaDeLaCompra() throws Exception {
        return json(mvc.perform(get("/proveedores/lista-compra").with(CAMARERO))
                .andExpect(status().isOk()).andReturn().getResponse());
    }

    @Test
    void elAdministradorDaDeAltaProveedoresYElPersonalLosVe() throws Exception {
        funciones(true, true);
        mvc.perform(post("/proveedores").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Bebidas prov\"}")).andExpect(status().isForbidden());

        Long bebidas = crear("{\"nombre\":\"  Bebidas   prov \",\"telefono\":\"+34 600 11-22-33\","
                + "\"correo\":\" pedidos@bebidas.test \",\"notas\":\"Reparte martes y viernes\"}");
        mvc.perform(get("/proveedores").with(CAMARERO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + bebidas + ")].nombre").value("Bebidas prov"))
                .andExpect(jsonPath("$[?(@.id == " + bebidas + ")].telefono").value("+34600112233"))
                .andExpect(jsonPath("$[?(@.id == " + bebidas + ")].correo").value("pedidos@bebidas.test"))
                .andExpect(jsonPath("$[?(@.id == " + bebidas + ")].notas").value("Reparte martes y viernes"));

        // Nombre repetido, telefono o correo que no valen
        mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"BEBIDAS PROV\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otro prov\",\"telefono\":\"600\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("de 9 a 15 cifras")));
        mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Otro prov\",\"correo\":\"sin-arroba\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"  \"}")).andExpect(status().isBadRequest());

        mvc.perform(put("/proveedores/" + bebidas).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Bebidas del sur prov\",\"telefono\":\"\",\"correo\":\"pedidos@bebidas.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telefono").doesNotExist())
                .andExpect(jsonPath("$.notas").doesNotExist());

        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.PROVEEDOR_EDITADO)
                .extracting(e -> e.getDetalle())
                .contains("Nuevo: Bebidas prov");
    }

    @Test
    void laListaDeLaCompraJuntaPorProveedorLoQueFalta() throws Exception {
        funciones(true, true);
        Long bebidas = crear("{\"nombre\":\"Bebidas prov\",\"telefono\":\"600112233\"}");
        Long huerta = crear("{\"nombre\":\"Huerta prov\",\"correo\":\"huerta@prov.test\"}");
        Long vacio = crear("{\"nombre\":\"Sin nada prov\"}");

        mvc.perform(put("/stock/" + latas + "/proveedor").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"proveedorId\":" + bebidas + "}")).andExpect(status().isForbidden());
        mvc.perform(put("/stock/" + latas + "/proveedor").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\":" + bebidas + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proveedorId").value(bebidas))
                .andExpect(jsonPath("$.proveedor").value("Bebidas prov"));
        mvc.perform(put("/ingredientes/" + ingrediente("Lechuga prov") + "/proveedor").with(ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"proveedorId\":" + huerta + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proveedor").value("Huerta prov"));
        mvc.perform(put("/ingredientes/" + ingrediente("Lechuga prov") + "/proveedor").with(ADMIN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"proveedorId\":999999}")).andExpect(status().isNotFound());
        estado("Lechuga prov", EstadoIngrediente.AGOTADO);
        estado("Cebolla prov", EstadoIngrediente.QUEDA_POCO);

        String lista = listaDeLaCompra();
        // 2 unidades con minimo 5: bajo minimo, y se sugieren 8 para llegar a 10
        assertThat((List<Object>) JsonPath.read(lista, "$[?(@.proveedor.id == " + bebidas + ")].lineas[*].nombre"))
                .containsExactly("Refresco de proveedores");
        assertThat((List<Object>) JsonPath.read(lista, "$[?(@.proveedor.id == " + bebidas + ")].lineas[0].motivo"))
                .containsExactly("Bajo mínimo");
        assertThat((List<Object>) JsonPath.read(lista, "$[?(@.proveedor.id == " + bebidas + ")].lineas[0].sugerido"))
                .containsExactly(8);
        assertThat((List<Object>) JsonPath.read(lista, "$[?(@.proveedor.id == " + huerta + ")].lineas[*].motivo"))
                .containsExactly("Agotado");
        // Un proveedor sin nada que pedir no sale; lo que no tiene proveedor va al final
        assertThat((List<Object>) JsonPath.read(lista, "$[?(@.proveedor.id == " + vacio + ")]")).isEmpty();
        assertThat((List<Object>) JsonPath.read(lista, "$[-1].lineas[?(@.nombre == 'Cebolla prov')].motivo"))
                .containsExactly("Queda poco");
        assertThat((Object) JsonPath.read(lista, "$[-1].proveedor")).isNull();

        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.PROVEEDOR_ASIGNADO)
                .extracting(e -> e.getDetalle())
                .contains("Refresco de proveedores: sin proveedor a Bebidas prov", "Lechuga prov: sin proveedor a Huerta prov");
    }

    @Test
    void recibidoSumaLasUnidadesYDejaLosIngredientesDisponibles() throws Exception {
        funciones(true, true);
        Long bebidas = crear("{\"nombre\":\"Bebidas prov\"}");
        estado("Lechuga prov", EstadoIngrediente.AGOTADO);
        assertThat(productos.existencias(ensalada).orElseThrow().stock()).isNull();

        // Un producto que no lleva la cuenta de unidades no se puede recibir, y entonces no cambia nada
        mvc.perform(post("/proveedores/recibir").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\":" + bebidas + ",\"productos\":[{\"id\":" + latas + ",\"unidades\":24},"
                                + "{\"id\":" + ensalada + ",\"unidades\":1}],\"ingredientes\":[" + ingrediente("Lechuga prov") + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("no lleva la cuenta de unidades")));
        mvc.perform(post("/proveedores/recibir").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productos\":[{\"id\":" + latas + ",\"unidades\":0}]}")).andExpect(status().isBadRequest());
        mvc.perform(post("/proveedores/recibir").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productos\":[],\"ingredientes\":[]}")).andExpect(status().isBadRequest());

        mvc.perform(post("/proveedores/recibir").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"proveedorId\":" + bebidas + ",\"productos\":[{\"id\":" + latas + ",\"unidades\":24}],"
                                + "\"ingredientes\":[" + ingrediente("Lechuga prov") + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cambios[0]").value("Refresco de proveedores +24"))
                .andExpect(jsonPath("$.cambios[1]").value("Lechuga prov disponible"));

        assertThat(productos.existencias(latas).orElseThrow().stock()).isEqualTo(26);
        assertThat(ingredientes.buscarPorNombre("Lechuga prov").orElseThrow().getEstado()).isEqualTo(EstadoIngrediente.DISPONIBLE);
        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.COMPRA_RECIBIDA)
                .extracting(e -> e.getDetalle())
                .contains("Bebidas prov: Refresco de proveedores +24, Lechuga prov disponible");
    }

    @Test
    void borrarUnProveedorDejaSusCosasSinProveedor() throws Exception {
        funciones(true, true);
        Long bebidas = crear("{\"nombre\":\"Bebidas prov\"}");
        mvc.perform(put("/stock/" + latas + "/proveedor").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"proveedorId\":" + bebidas + "}")).andExpect(status().isOk());
        mvc.perform(get("/proveedores").with(CAMARERO))
                .andExpect(jsonPath("$[?(@.id == " + bebidas + ")].productos").value(1));

        mvc.perform(delete("/proveedores/" + bebidas).with(CAMARERO)).andExpect(status().isForbidden());
        mvc.perform(delete("/proveedores/" + bebidas).with(ADMIN)).andExpect(status().isNoContent());
        assertThat(proveedores.findById(bebidas)).isEmpty();
        mvc.perform(get("/stock").with(CAMARERO))
                .andExpect(jsonPath("$[?(@.id == " + latas + ")].proveedorId").value(org.hamcrest.Matchers.contains((Object) null)))
                .andExpect(jsonPath("$[?(@.id == " + latas + ")].unidades").value(2));
    }

    @Test
    void conLaFuncionApagadaTodoResponde409() throws Exception {
        funciones(true, false);
        mvc.perform(get("/proveedores").with(CAMARERO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("desactivados")));
        mvc.perform(get("/proveedores/lista-compra").with(CAMARERO)).andExpect(status().isConflict());
        mvc.perform(post("/proveedores").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Bebidas prov\"}")).andExpect(status().isConflict());
        mvc.perform(put("/stock/" + latas + "/proveedor").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"proveedorId\":null}")).andExpect(status().isConflict());
        // Y en la pantalla de stock no sale el proveedor
        funciones(true, false);
        mvc.perform(get("/stock").with(CAMARERO))
                .andExpect(jsonPath("$[?(@.id == " + latas + ")].proveedor").value(org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void losProveedoresSonSoloDelPersonal() throws Exception {
        funciones(true, true);
        mvc.perform(get("/proveedores")).andExpect(status().isUnauthorized());
        mvc.perform(get("/proveedores/lista-compra").with(user("prov_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(post("/proveedores/recibir").with(user("prov_cli").roles("CLIENTE")).contentType(MediaType.APPLICATION_JSON)
                .content(new tools.jackson.databind.ObjectMapper().writeValueAsString(
                        Map.of("productos", List.of(Map.of("id", latas, "unidades", 1)))))).andExpect(status().isForbidden());
    }
}
