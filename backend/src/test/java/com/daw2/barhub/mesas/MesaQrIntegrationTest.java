package com.daw2.barhub.mesas;

import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * QR de las mesas: el token solo lo ve el personal, no sale en ningun JSON publico, y sin el un
 * cliente no puede pedir en mesa. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MesaQrIntegrationTest {

    private static final String CLAVE = "Secreto123";
    private static final String SIN_LINEAS = "El pedido debe incluir al menos un producto.";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private MesaServiceImpl mesas;

    private LoginDePrueba login;
    private Mesa mesa;

    @BeforeEach
    void preparar() {
        login = new LoginDePrueba(mvc, mapper);
        crear("qr_admin", RoleEnum.ROLE_ADMIN);
        crear("qr_emp", RoleEnum.ROLE_EMPLEADO);
        crear("qr_cli", RoleEnum.ROLE_CLIENTE);
        Mesa nueva = new Mesa();
        nueva.setCodigoqr("QR-PRUEBA-TOKEN");
        nueva.setEstado(EstadoMesa.DISPONIBLE);
        mesa = mesas.save(nueva);
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    private void crear(String username, RoleEnum rol) {
        Role role = roleRepository.findByName(rol)
                .orElseGet(() -> roleRepository.saveAndFlush(Role.builder().name(rol).build()));
        userRepository.saveAndFlush(User.builder()
                .username(username)
                .email(username + "@test.local")
                .password(passwordEncoder.encode(CLAVE))
                .nombre("Prueba")
                .apellido1("Tests")
                .roles(new HashSet<>(Set.of(role)))
                .build());
    }

    private String token(String username) throws Exception {
        return "Bearer " + login.token(username, CLAVE);
    }

    private String pedidoEnMesa(String tokenMesa) throws Exception {
        Map<String, Object> pedido = new java.util.HashMap<>(Map.of(
                "tipo_pedido", "MESA", "id_mesa", mesa.getId(), "metodo_pago", "EFECTIVO"));
        if (tokenMesa != null) {
            pedido.put("token_mesa", tokenMesa);
        }
        return mapper.writeValueAsString(pedido);
    }

    @Test
    void cadaMesaNuevaTieneSuTokenYNoSaleEnElJsonPublico() throws Exception {
        assertThat(mesa.getTokenQr()).matches("[A-Za-z0-9_-]{24}");

        String lista = mvc.perform(get("/mesas/")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String una = mvc.perform(get("/mesas/" + mesa.getId())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(lista).doesNotContain(mesa.getTokenQr()).doesNotContain("token");
        assertThat(una).doesNotContain(mesa.getTokenQr()).doesNotContain("token");
    }

    @Test
    void elEnlaceDelQrSoloLoVeElPersonal() throws Exception {
        mvc.perform(get("/mesas/" + mesa.getId() + "/qr")).andExpect(status().isUnauthorized());
        mvc.perform(get("/mesas/" + mesa.getId() + "/qr").header("Authorization", token("qr_cli")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/mesas/" + mesa.getId() + "/qr").header("Authorization", token("qr_emp")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mesa").value(mesa.getId()))
                .andExpect(jsonPath("$.token").value(mesa.getTokenQr()));
    }

    @Test
    void unClienteSoloPideEnMesaConElTokenDeSuQr() throws Exception {
        String sinToken = mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(null)))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(sinToken, "$.message")).contains("QR de la mesa");
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(TokenMesa.nuevo())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("QR de la mesa")));

        // Con el token bueno pasa la comprobacion de la mesa: el error ya es el de las lineas
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(mesa.getTokenQr())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(SIN_LINEAS));
    }

    @Test
    void elPersonalPideEnCualquierMesaSinToken() throws Exception {
        mvc.perform(post("/pedidos").header("Authorization", token("qr_emp"))
                        .contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(SIN_LINEAS));
    }

    @Test
    void alRenovarElQrElAnteriorDejaDeValer() throws Exception {
        String anterior = mesa.getTokenQr();
        mvc.perform(post("/mesas/" + mesa.getId() + "/qr").header("Authorization", token("qr_emp")))
                .andExpect(status().isForbidden());

        String cuerpo = mvc.perform(post("/mesas/" + mesa.getId() + "/qr").header("Authorization", token("qr_admin")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String nuevo = JsonPath.read(cuerpo, "$.token");
        assertThat(nuevo).isNotEqualTo(anterior);

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(anterior)))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("QR de la mesa")));
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedidoEnMesa(nuevo)))
                .andExpect(jsonPath("$.message").value(SIN_LINEAS));
    }
}
