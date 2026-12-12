package com.daw2.barhub.ajustes;

import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lo que el bar desactiva en sus ajustes tambien lo rechaza el servidor: formas de pedir, pago en
 * efectivo, registro de clientes, apertura de la caja y condiciones de los pedidos a domicilio. Cada
 * prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReglasDelLocalIntegrationTest {

    private static final String CLAVE = "Secreto123";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private AjustesLocalService ajustes;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ProductoRepository productoRepository;
    @MockitoBean
    private CorreoService correo;

    private Long tortilla;
    private Long cerveza;

    @BeforeEach
    void crearEmpleado() {
        Role role = roleRepository.findByName(RoleEnum.ROLE_EMPLEADO)
                .orElseGet(() -> roleRepository.saveAndFlush(Role.builder().name(RoleEnum.ROLE_EMPLEADO).build()));
        userRepository.saveAndFlush(User.builder()
                .username("reglas_emp")
                .email("reglas_emp@test.local")
                .password(passwordEncoder.encode(CLAVE))
                .nombre("Prueba")
                .apellido1("Tests")
                .roles(new HashSet<>(Set.of(role)))
                .build());
        tortilla = producto("Tortilla de reglas", 4.5, TipoProducto.TAPA);
        cerveza = producto("Cerveza de reglas", 2.5, TipoProducto.BEBIDA);
    }

    private Long producto(String nombre, double precio, TipoProducto tipo) {
        Producto producto = new Producto();
        producto.setNombre(nombre);
        producto.setPrecio(precio);
        producto.setTipoProducto(tipo);
        return productoRepository.saveAndFlush(producto).getId();
    }

    /** Pedido en efectivo, sin sesión, con estas líneas (id del producto y cantidad, por parejas). */
    private String pedidoCon(String tipo, long... lineas) throws Exception {
        List<Map<String, Object>> detalles = new java.util.ArrayList<>();
        for (int i = 0; i < lineas.length; i += 2) {
            detalles.add(Map.of("id_producto", lineas[i], "cantidad", lineas[i + 1]));
        }
        return mapper.writeValueAsString(Map.of(
                "tipoPedido", tipo,
                "direccionEnvio", "Calle Mayor 1, 06001 Badajoz",
                "telefonoContacto", "600000000",
                "metodoPago", "EFECTIVO",
                "detalles", detalles));
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    /** Guarda los ajustes de demostracion con los cambios indicados. */
    private void ajustesCon(Map<String, Object> cambios) {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        try {
            for (int i = 0; i < componentes.length; i++) {
                tipos[i] = componentes[i].getType();
                String nombre = componentes[i].getName();
                valores[i] = cambios.containsKey(nombre) ? cambios.get(nombre) : componentes[i].getAccessor().invoke(base);
            }
            ajustes.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private String pedido(String tipo, String metodoPago) throws Exception {
        return mapper.writeValueAsString(Map.of(
                "tipoPedido", tipo,
                "direccionEnvio", "Calle Mayor 1, 06001 Badajoz",
                "telefonoContacto", "600000000",
                "metodoPago", metodoPago));
    }

    @Test
    void conTodoActivadoElPedidoPasaLasReglasDelLocal() throws Exception {
        // Sin productos: el error ya es el de las lineas, asi que las reglas del local lo han dejado pasar
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido("RECOGER", "EFECTIVO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El pedido debe incluir al menos un producto."));
    }

    @Test
    void sinDomicilioNoSeAceptanPedidosADomicilio() throws Exception {
        ajustesCon(Map.of("pedidoDomicilio", false));

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido("DOMICILIO", "EFECTIVO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este local no hace pedidos a domicilio."));
    }

    @Test
    void aDomicilioHayQueLlegarAlPedidoMinimoYSoloADomicilio() throws Exception {
        ajustesCon(Map.of("domicilioMinimo", new BigDecimal("10"), "domicilioExigeComida", false));

        // Dos tortillas: 9 €
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("DOMICILIO", tortilla, 2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El pedido mínimo a domicilio es de 10,00 €."));
        // Tres: 13,50 €
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("DOMICILIO", tortilla, 3)))
                .andExpect(status().isCreated());
        // Para recoger no hay mínimo
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("RECOGER", tortilla, 1)))
                .andExpect(status().isCreated());
    }

    @Test
    void siElLocalLoPideUnPedidoADomicilioNoPuedeSerSoloDeBebidas() throws Exception {
        ajustesCon(Map.of("domicilioMinimo", new BigDecimal("0"), "domicilioExigeComida", true));

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("DOMICILIO", cerveza, 6)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Un pedido a domicilio no puede ser solo de bebidas: añade algo de comer."));
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(pedidoCon("DOMICILIO", cerveza, 6, tortilla, 1)))
                .andExpect(status().isCreated());
        // Para recoger, solo bebidas vale
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("RECOGER", cerveza, 2)))
                .andExpect(status().isCreated());

        ajustesCon(Map.of("domicilioExigeComida", false));
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoCon("DOMICILIO", cerveza, 6)))
                .andExpect(status().isCreated());
    }

    @Test
    void sinPedidosParaRecogerNiEnMesaTampoco() throws Exception {
        // Sin pedidos en mesa tampoco hay cuenta por comensal: la necesita
        ajustesCon(Map.of("pedidoRecoger", false, "pedidoEnMesa", false, "cuentaPorComensal", false));

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido("RECOGER", "EFECTIVO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este local no acepta pedidos para recoger."));
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("tipoPedido", "MESA", "idMesa", 1, "metodoPago", "EFECTIVO"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este local no acepta pedidos en mesa desde la carta."));
    }

    @Test
    void soloConTarjetaNoSeAceptaElEfectivo() throws Exception {
        ajustesCon(Map.of("pagoEfectivo", false));

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido("RECOGER", "EFECTIVO")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Este local solo acepta el pago con tarjeta en la app."));
    }

    @Test
    void sinCuentasDeClienteNoHayRegistro() throws Exception {
        ajustesCon(Map.of("cuentasCliente", false));

        mvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of(
                        "username", "reglas_cli", "email", "reglas_cli@test.local", "password", CLAVE,
                        "nombre", "Prueba", "apellido1", "Tests"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Este local no tiene cuentas de cliente: puedes pedir sin registrarte."));
        assertThat(userRepository.existsByUsername("reglas_cli")).isFalse();
    }

    @Test
    void sinLaCajaDeBarHubNoSePuedeAbrir() throws Exception {
        ajustesCon(Map.of("cajaActiva", false));
        String token = "Bearer " + new LoginDePrueba(mvc, mapper).token("reglas_emp", CLAVE);

        mvc.perform(post("/caja/abrir").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"montoInicial\": 100}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "La caja está desactivada en los ajustes del local: el cobro se hace con el TPV del bar."));
    }
}
