package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.IngredienteRepository;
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
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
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
 * Catalogo de ingredientes y agotados: cada nombre esta una vez y lo comparten los productos; uno fijo
 * agotado agota el producto y uno quitable agotado se quita solo del pedido. Con la funcion apagada
 * los ingredientes son solo informativos. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IngredientesIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private ProductoServiceImpl productoService;
    @Autowired
    private IngredienteRepository ingredientes;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @MockitoBean
    private CorreoService correo;

    private static final RequestPostProcessor CAMARERO = user("ingr_emp").roles("EMPLEADO");
    private static final RequestPostProcessor ADMIN = user("ingr_admin").roles("ADMIN");

    private Long tortilla;
    private Long gazpacho;

    @BeforeEach
    void preparar() {
        tortilla = producto("Tortilla de ingredientes", 4.0,
                new IngredienteProducto("Patata ingr", false), new IngredienteProducto("Cebolla ingr", true));
        // La misma cebolla, escrita de otra forma: es la misma del catalogo
        gazpacho = producto("Gazpacho de ingredientes", 3.5,
                new IngredienteProducto("Tomate ingr", false), new IngredienteProducto("  cebolla   INGR ", true));
    }

    private Long producto(String nombre, double precio, IngredienteProducto... suyos) {
        Producto p = new Producto();
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setTipoProducto(TipoProducto.TAPA);
        p.indicarIngredientes(List.of(suyos));
        return productoService.save(p).getId();
    }

    /** Los ajustes de siempre con el stock y los ingredientes encendidos o apagados. */
    private void funciones(boolean stock, boolean ingredientes) throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = switch (componentes[i].getName()) {
                case "stockProductos" -> Boolean.valueOf(stock);
                case "ingredientesProveedores" -> Boolean.valueOf(ingredientes);
                default -> componentes[i].getAccessor().invoke(base);
            };
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
    }

    private Long id(String nombre) {
        return ingredientes.buscarPorNombre(nombre).orElseThrow().getId();
    }

    private MockHttpServletResponse estado(String ingrediente, String estado) throws Exception {
        return mvc.perform(put("/ingredientes/" + id(ingrediente) + "/estado").with(CAMARERO)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"" + estado + "\"}"))
                .andReturn().getResponse();
    }

    /** Un pedido para recoger en efectivo, sin cuenta, de una unidad de cada producto. */
    private MockHttpServletResponse pedir(Long... productos) throws Exception {
        Map<String, Object> pedido = new HashMap<>(Map.of(
                "tipo_pedido", "RECOGER", "telefono_contacto", "600000000", "metodo_pago", "EFECTIVO",
                "detalles", java.util.Arrays.stream(productos).map(p -> Map.of("id_producto", p, "cantidad", 1)).toList()));
        return mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(pedido)))
                .andReturn().getResponse();
    }

    private static String json(MockHttpServletResponse respuesta) throws Exception {
        return respuesta.getContentAsString(StandardCharsets.UTF_8);
    }

    /** El campo de un elemento de una lista JSON, buscado por su id. */
    private static Object campo(String lista, Long id, String campo) {
        List<Object> valores = JsonPath.read(lista, "$[?(@.id == " + id + ")]." + campo);
        assertThat(valores).hasSize(1);
        return valores.get(0);
    }

    @Test
    void cadaNombreEstaUnaVezEnElCatalogoYLoCompartenLosProductos() {
        assertThat(ingredientes.findAll())
                .extracting(i -> i.getNombre())
                .filteredOn(n -> n.toLowerCase().contains("ingr"))
                .containsExactlyInAnyOrder("Patata ingr", "Cebolla ingr", "Tomate ingr");
        Producto gazpachoGuardado = productoService.findById(gazpacho);
        assertThat(gazpachoGuardado.getIngredientes().get(1).getNombre()).isEqualTo("Cebolla ingr");
    }

    @Test
    void unProductoNoPuedeLlevarDosVecesElMismoIngrediente() {
        Producto repetido = new Producto();
        repetido.setNombre("Repetido de ingredientes");
        repetido.setPrecio(1.0);
        repetido.setTipoProducto(TipoProducto.TAPA);
        repetido.indicarIngredientes(List.of(new IngredienteProducto("Tomate ingr", false),
                new IngredienteProducto("TOMATE INGR", true)));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> productoService.save(repetido))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("está repetido");
    }

    @Test
    void unIngredienteFijoAgotadoAgotaElProducto() throws Exception {
        funciones(true, true);
        assertThat(estado("Patata ingr", "AGOTADO").getStatus()).isEqualTo(200);

        MockHttpServletResponse respuesta = pedir(tortilla);
        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat((String) JsonPath.read(json(respuesta), "$.message"))
                .isEqualTo("«Tortilla de ingredientes» no se puede pedir ahora: se ha acabado «Patata ingr».");
        assertThat(pedir(gazpacho).getStatus()).isEqualTo(201);

        mvc.perform(get("/productos/agotados"))
                .andExpect(jsonPath("$[?(@ == " + tortilla + ")]").isNotEmpty())
                .andExpect(jsonPath("$[?(@ == " + gazpacho + ")]").isEmpty());
        String carta = json(mvc.perform(get("/productos/")).andReturn().getResponse());
        assertThat(campo(carta, tortilla, "agotado")).isEqualTo(true);
        assertThat(campo(carta, gazpacho, "agotado")).isEqualTo(false);
        String stock = json(mvc.perform(get("/stock").with(CAMARERO)).andReturn().getResponse());
        assertThat(campo(stock, tortilla, "ingredienteAgotado")).isEqualTo("Patata ingr");
        assertThat(campo(stock, tortilla, "sinExistencias")).isEqualTo(true);

        // Queda poco no cambia nada en la carta
        estado("Patata ingr", "QUEDA_POCO");
        assertThat(pedir(tortilla).getStatus()).isEqualTo(201);
    }

    @Test
    void unIngredienteQuitableAgotadoSeQuitaSoloDelPedido() throws Exception {
        funciones(true, true);
        estado("Cebolla ingr", "AGOTADO");

        mvc.perform(get("/productos/ingredientes-agotados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@ == 'Cebolla ingr')]").isNotEmpty());
        mvc.perform(get("/productos/" + tortilla))
                .andExpect(jsonPath("$.agotado").value(false))
                .andExpect(jsonPath("$.ingredientes[1].nombre").value("Cebolla ingr"))
                .andExpect(jsonPath("$.ingredientes[1].agotado").value(true))
                .andExpect(jsonPath("$.ingredientes[0].agotado").value(false));

        MockHttpServletResponse respuesta = pedir(tortilla, gazpacho);
        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat((List<Object>) JsonPath.read(json(respuesta), "$.detalles[*].sin[*]"))
                .containsExactly("Cebolla ingr", "Cebolla ingr");
    }

    @Test
    void conLaFuncionApagadaLosIngredientesSonSoloInformativos() throws Exception {
        funciones(true, true);
        estado("Patata ingr", "AGOTADO");
        estado("Cebolla ingr", "AGOTADO");
        funciones(true, false);

        mvc.perform(get("/ingredientes").with(CAMARERO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("solo informativos")));
        MockHttpServletResponse respuesta = pedir(tortilla);
        assertThat(respuesta.getStatus()).isEqualTo(201);
        assertThat((List<Object>) JsonPath.read(json(respuesta), "$.detalles[0].sin")).isEmpty();
        mvc.perform(get("/productos/ingredientes-agotados")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/productos/" + tortilla))
                .andExpect(jsonPath("$.agotado").value(false))
                .andExpect(jsonPath("$.ingredientes[0].agotado").value(false));
        // Y sin el stock, aunque la casilla siguiera marcada, tampoco cuentan
        assertThat(pedir(tortilla).getStatus()).isEqualTo(201);
    }

    @Test
    void elPersonalCambiaElEstadoYElAdministradorEditaElCatalogo() throws Exception {
        funciones(true, true);
        String lista = json(mvc.perform(get("/ingredientes").with(CAMARERO))
                .andExpect(status().isOk()).andReturn().getResponse());
        assertThat(campo(lista, id("Cebolla ingr"), "productos"))
                .isEqualTo(List.of("Gazpacho de ingredientes", "Tortilla de ingredientes"));
        assertThat(campo(lista, id("Cebolla ingr"), "estado")).isEqualTo("DISPONIBLE");

        mvc.perform(post("/ingredientes").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Perejil ingr\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/ingredientes").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"  Perejil   ingr \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Perejil ingr"))
                .andExpect(jsonPath("$.productos.length()").value(0));
        mvc.perform(post("/ingredientes").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"perejil INGR\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/ingredientes").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Sal, pimienta\"}")).andExpect(status().isBadRequest());

        // Renombrar cambia el nombre en todos los productos; a uno que ya existe, no
        mvc.perform(put("/ingredientes/" + id("Cebolla ingr")).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Tomate ingr\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/ingredientes/" + id("Cebolla ingr")).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Cebolleta ingr\"}")).andExpect(status().isOk());
        mvc.perform(get("/productos/" + gazpacho)).andExpect(jsonPath("$.ingredientes[1].nombre").value("Cebolleta ingr"));

        // Borrar solo lo que no lleva ningun producto
        mvc.perform(delete("/ingredientes/" + id("Tomate ingr")).with(ADMIN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("lo lleva 1 producto")));
        mvc.perform(delete("/ingredientes/" + id("Perejil ingr")).with(CAMARERO)).andExpect(status().isForbidden());
        mvc.perform(delete("/ingredientes/" + id("Perejil ingr")).with(ADMIN)).andExpect(status().isNoContent());
        assertThat(ingredientes.buscarPorNombre("Perejil ingr")).isEmpty();

        estado("Cebolleta ingr", "QUEDA_POCO");
        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.INGREDIENTE_ESTADO_CAMBIADO)
                .extracting(e -> e.getDetalle())
                .contains("Cebolleta ingr: Disponible a Queda poco");
        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.INGREDIENTE_EDITADO)
                .extracting(e -> e.getDetalle())
                .contains("Nuevo: Perejil ingr", "Cebolla ingr a Cebolleta ingr", "Borrado: Perejil ingr");
    }

    @Test
    void elCatalogoEsSoloDelPersonal() throws Exception {
        funciones(true, true);
        mvc.perform(get("/ingredientes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ingredientes").with(user("ingr_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(put("/ingredientes/" + id("Patata ingr") + "/estado").with(user("ingr_cli").roles("CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"AGOTADO\"}")).andExpect(status().isForbidden());
        assertThat(estado("Patata ingr", "NO_EXISTE").getStatus()).isEqualTo(400);
    }
}
