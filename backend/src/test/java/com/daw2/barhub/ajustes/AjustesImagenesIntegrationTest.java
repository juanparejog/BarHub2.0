package com.daw2.barhub.ajustes;

import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Imagenes del local: solo el administrador las sube o las quita, solo imagenes de verdad, y la
 * anterior se borra del disco. Las subidas van a build/, fuera del codigo.
 */
@SpringBootTest(properties = "app.upload.local=build/test-uploads/local/")
@AutoConfigureMockMvc
@Transactional
class AjustesImagenesIntegrationTest {

    private static final String CLAVE = "Secreto123";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};
    private static final Path CARPETA = Path.of("build/test-uploads/local/").toAbsolutePath().normalize();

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

    private LoginDePrueba login;

    @BeforeEach
    void crearUsuarios() {
        login = new LoginDePrueba(mvc, mapper);
        crear("imagenes_admin", RoleEnum.ROLE_ADMIN);
        crear("imagenes_cli", RoleEnum.ROLE_CLIENTE);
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

    private static long ficheros() throws Exception {
        if (!Files.exists(CARPETA)) {
            return 0;
        }
        try (var lista = Files.list(CARPETA)) {
            return lista.count();
        }
    }

    private static MockMultipartFile png() {
        return new MockMultipartFile("file", "logo.png", "image/png", PNG);
    }

    private String logoActual() throws Exception {
        String cuerpo = mvc.perform(get("/ajustes")).andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.logo");
    }

    @Test
    void elAdministradorSubeElLogoYAlCambiarloSeBorraElAnterior() throws Exception {
        String admin = token("imagenes_admin");

        mvc.perform(multipart("/ajustes/imagenes/logo").file(png()).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo").value(matchesPattern("logo-[0-9a-f]{8}\\.png")));
        String primero = logoActual();
        assertThat(CARPETA.resolve(primero)).exists();

        mvc.perform(multipart("/ajustes/imagenes/logo").file(png()).header("Authorization", admin))
                .andExpect(status().isOk());
        String segundo = logoActual();
        assertThat(segundo).isNotEqualTo(primero);
        assertThat(CARPETA.resolve(segundo)).exists();
        assertThat(CARPETA.resolve(primero)).doesNotExist();

        mvc.perform(delete("/ajustes/imagenes/logo").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo").isEmpty());
        assertThat(CARPETA.resolve(segundo)).doesNotExist();
    }

    @Test
    void soloElAdministradorYSoloEnSusHuecos() throws Exception {
        mvc.perform(multipart("/ajustes/imagenes/logo").file(png()))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/ajustes/imagenes/logo").file(png()).header("Authorization", token("imagenes_cli")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/ajustes/imagenes/logo").header("Authorization", token("imagenes_cli")))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/ajustes/imagenes/portada").file(png()).header("Authorization", token("imagenes_admin")))
                .andExpect(status().isNotFound());
    }

    @Test
    void soloImagenesDeVerdad() throws Exception {
        long antes = ficheros();
        mvc.perform(multipart("/ajustes/imagenes/carrusel1")
                        .file(new MockMultipartFile("file", "foto.png", "image/png", "<script>alert(1)</script>".getBytes()))
                        .header("Authorization", token("imagenes_admin")))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/ajustes/imagenes/carrusel1")
                        .file(new MockMultipartFile("file", "foto.svg", "image/svg+xml", PNG))
                        .header("Authorization", token("imagenes_admin")))
                .andExpect(status().isBadRequest());
        long despues = ficheros();
        assertThat(despues).isEqualTo(antes);
    }
}
