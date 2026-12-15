package com.daw2.barhub.ajustes;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.AuditoriaService;
import com.daw2.barhub.auditoria.EventoAuditoria;
import com.daw2.barhub.auditoria.ResultadoAuditoria;
import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ajustes del local de punta a punta: cualquiera los lee, solo el administrador los cambia, lo que no
 * es valido da 400 con los motivos y cada cambio queda en la auditoria. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AjustesLocalIntegrationTest {

    private static final String CLAVE = "Secreto123";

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
    private AuditoriaService auditoria;

    private LoginDePrueba login;

    @BeforeEach
    void crearUsuarios() {
        login = new LoginDePrueba(mvc, mapper);
        crear("ajustes_admin", RoleEnum.ROLE_ADMIN);
        crear("ajustes_emp", RoleEnum.ROLE_EMPLEADO);
        crear("ajustes_cli", RoleEnum.ROLE_CLIENTE);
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

    private String json(AjustesLocalDto ajustes) throws Exception {
        return mapper.writeValueAsString(ajustes);
    }

    private static AjustesLocalDto deOtroBar() {
        return new AjustesLocalDto("Bar Pepe", "Tapas y raciones en el centro.", null, null,
                "L-V 9:00-23:00", null, null, "Calle Mayor 1, 06001 Badajoz", "https://maps.app.goo.gl/AbCdEf123",
                "+34 924 000 000", null, "https://www.instagram.com/barpepe", null, null, null,
                false, true, false, false, false, false, true, false, "#0a2342", null, "Pepe Pérez", "12345678Z", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    void cualquieraLeeLosAjustesSinSesion() throws Exception {
        mvc.perform(get("/ajustes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").isString())
                .andExpect(jsonPath("$.presentacionEs").isString())
                .andExpect(jsonPath("$.cajaActiva").isBoolean());
    }

    @Test
    void soloElAdministradorLosCambia() throws Exception {
        String cuerpo = json(deOtroBar());

        mvc.perform(put("/ajustes").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/ajustes").header("Authorization", token("ajustes_cli"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
        mvc.perform(put("/ajustes").header("Authorization", token("ajustes_emp"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());

        mvc.perform(put("/ajustes").header("Authorization", token("ajustes_admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Bar Pepe"));

        mvc.perform(get("/ajustes"))
                .andExpect(jsonPath("$.nombre").value("Bar Pepe"))
                .andExpect(jsonPath("$.cajaActiva").value(false))
                .andExpect(jsonPath("$.pedidoEnMesa").value(true))
                .andExpect(jsonPath("$.pedidoDomicilio").value(false))
                .andExpect(jsonPath("$.nif").value("12345678Z"));
    }

    @Test
    void loQueNoEsValidoDa400ConLosMotivosYNoSeGuarda() throws Exception {
        AjustesLocalDto b = deOtroBar();
        AjustesLocalDto malos = new AjustesLocalDto("", b.presentacionEs(), null, null, b.horarioEs(), null, null,
                b.direccion(), "javascript:alert(1)", b.telefono(), null, "https://evil.com/barpepe", null, null, null,
                false, false, false, false, true, true, true, true, "red", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        String antes = mvc.perform(get("/ajustes")).andReturn().getResponse().getContentAsString();

        mvc.perform(put("/ajustes").header("Authorization", token("ajustes_admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(malos)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.length()").value(5));

        assertThat(mvc.perform(get("/ajustes")).andReturn().getResponse().getContentAsString()).isEqualTo(antes);
    }

    @Test
    void cadaCambioQuedaEnLaAuditoriaConLosCamposCambiados() throws Exception {
        mvc.perform(put("/ajustes").header("Authorization", token("ajustes_admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(json(deOtroBar())))
                .andExpect(status().isOk());

        Instant ahora = Instant.now();
        EventoAuditoria evento = auditoria.buscar(new AuditoriaService.Filtro(ahora.minus(1, ChronoUnit.HOURS),
                        ahora.plus(1, ChronoUnit.HOURS), "ajustes_admin", null, null), 0, 100).getContent().stream()
                .filter(e -> e.getAccion() == AccionAuditoria.AJUSTES_CAMBIADOS)
                .findFirst().orElseThrow(() -> new AssertionError("sin entrada de ajustes"));
        assertThat(evento.getResultado()).isEqualTo(ResultadoAuditoria.CORRECTO);
        // El detalle se recorta a 200 caracteres: los primeros campos cambiados siempre caben
        assertThat(evento.getDetalle()).startsWith("Cambiados: nombre, presentacionEs");
    }
}
