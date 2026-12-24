package com.daw2.barhub.ajustes;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.AuditoriaService;
import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.auth.sesion.SesionRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La verificacion en dos pasos del personal, obligatoria u opcional segun el local, y los ajustes con los
 * que empieza un bar en piloto. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccesoYPilotoIntegrationTest {

    private static final String CLAVE = "Secreto123";
    private static final String OPCIONAL = "{\"dosPasosObligatoria\":false}";
    private static final String OBLIGATORIA = "{\"dosPasosObligatoria\":true}";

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
    @Autowired
    private SesionRepository sesiones;
    @Autowired
    private AjustesLocalService ajustes;
    @Autowired
    private AjustesLocalRepository repositorio;

    private LoginDePrueba login;

    @BeforeEach
    void crearUsuarios() {
        login = new LoginDePrueba(mvc, mapper, "192.0.2.25");
        crear("acceso_admin", RoleEnum.ROLE_ADMIN);
        crear("acceso_emp", RoleEnum.ROLE_EMPLEADO);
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

    private Map<?, ?> primerPaso(String usuario) throws Exception {
        return login.json(login.post("/auth/login", Map.of("username", usuario, "password", CLAVE)));
    }

    private ResultActions cambiar(String token, String cuerpo) throws Exception {
        return mvc.perform(put("/ajustes/acceso").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    void deSerieEsObligatoriaYNoSaleEnLosAjustesPublicos() throws Exception {
        String admin = login.token("acceso_admin", CLAVE);
        mvc.perform(get("/ajustes/acceso").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dosPasosObligatoria").value(true));
        mvc.perform(get("/ajustes")).andExpect(jsonPath("$.dosPasosObligatoria").doesNotExist());
    }

    @Test
    void opcionalElPersonalEntraConSuContrasenaYAlVolverAExigirlaLaConfigura() throws Exception {
        String admin = login.token("acceso_admin", CLAVE);
        cambiar(admin, OPCIONAL).andExpect(status().isOk()).andExpect(jsonPath("$.dosPasosObligatoria").value(false));

        Map<?, ?> empleado = primerPaso("acceso_emp");
        assertThat(empleado.get("token")).isNotNull();
        assertThat(empleado.containsKey("requiere2fa")).isFalse();

        cambiar(admin, OBLIGATORIA).andExpect(status().isOk());
        Map<?, ?> otraVez = primerPaso("acceso_emp");
        assertThat(otraVez.get("token")).isNull();
        assertThat(otraVez.get("configurar")).isEqualTo(true);

        Instant ahora = Instant.now();
        assertThat(auditoria.buscar(new AuditoriaService.Filtro(ahora.minus(1, ChronoUnit.HOURS),
                ahora.plus(1, ChronoUnit.HOURS), "acceso_admin", null, null), 0, 100).getContent())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.AJUSTES_CAMBIADOS)
                .extracting("detalle")
                .containsExactlyInAnyOrder("Verificación en dos pasos del personal: opcional",
                        "Verificación en dos pasos del personal: obligatoria");
    }

    @Test
    void aQuienYaLaTieneSeLeSiguePidiendoHastaQueSeLaQuita() throws Exception {
        String admin = login.token("acceso_admin", CLAVE);
        // Mientras es obligatoria, nadie se la puede quitar
        mvc.perform(delete("/perfil/dos-factores").header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());

        cambiar(admin, OPCIONAL).andExpect(status().isOk());
        assertThat(primerPaso("acceso_admin").get("requiere2fa")).isEqualTo(true);

        mvc.perform(delete("/perfil/dos-factores").header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        assertThat(primerPaso("acceso_admin").get("token")).isNotNull();
    }

    @Test
    void cambiarlaPideConfirmarLaIdentidadYUnValor() throws Exception {
        String admin = login.token("acceso_admin", CLAVE);
        cambiar(admin, "{}").andExpect(status().isBadRequest());

        Long id = userRepository.findByUsername("acceso_admin").orElseThrow().getId();
        sesiones.findByUsuarioIdAndRevocadaEnIsNull(id)
                .forEach(s -> s.setReautenticadaEn(Instant.now().minus(10, ChronoUnit.MINUTES)));
        sesiones.flush();
        cambiar(admin, OPCIONAL).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REAUTENTICACION_REQUERIDA"));
        assertThat(ajustes.dosPasosObligatoria()).isTrue();
    }

    @Test
    void guardarElRestoDeAjustesNoLaCambia() throws Exception {
        String admin = login.token("acceso_admin", CLAVE);
        cambiar(admin, OPCIONAL).andExpect(status().isOk());
        String actuales = mvc.perform(get("/ajustes")).andReturn().getResponse().getContentAsString();
        mvc.perform(put("/ajustes").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(actuales)).andExpect(status().isOk());
        assertThat(ajustes.dosPasosObligatoria()).isFalse();
    }

    @Test
    void unBarEnPilotoEmpiezaSinNadaDeCobrarNiFacturarYSoloLaPrimeraVez() {
        repositorio.deleteAll();
        repositorio.flush();
        assertThat(ajustes.prepararPiloto("Perrisabor")).isTrue();

        AjustesLocalDto a = ajustes.obtener();
        assertThat(a.nombre()).isEqualTo("Perrisabor");
        assertThat(a.pagoEfectivo()).isTrue();
        assertThat(a.cajaActiva()).isFalse();
        assertThat(a.facturas()).isFalse();
        assertThat(a.cuentasCliente()).isFalse();
        assertThat(ajustes.dosPasosObligatoria()).isFalse();
        // Nada del bar de demostracion a la vista, y se pueden guardar tal cual desde el formulario
        assertThat(a.carrusel()).isFalse();
        assertThat(a.telefono()).isNull();
        assertThat(a.correo()).isNull();
        assertThat(a.presentacionEs()).doesNotContain("Sinforiano");
        assertThat(a.normalizado().errores()).isEmpty();

        // En el siguiente arranque mandan los ajustes del bar
        ajustes.cambiarDosPasosObligatoria(true);
        assertThat(ajustes.prepararPiloto("Otro nombre")).isFalse();
        assertThat(ajustes.obtener().nombre()).isEqualTo("Perrisabor");
        assertThat(ajustes.dosPasosObligatoria()).isTrue();
    }
}
