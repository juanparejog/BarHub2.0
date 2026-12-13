package com.daw2.barhub.controller;

import com.daw2.barhub.ajustes.AjustesLocal;
import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.enums.FormaMesa;
import com.daw2.barhub.model.enums.TipoElementoPlano;
import com.daw2.barhub.model.enums.TipoZona;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.service.PlanoService.ElementoDelPlano;
import com.daw2.barhub.service.PlanoService.MesaDelPlano;
import com.daw2.barhub.service.PlanoService.Plano;
import com.daw2.barhub.service.PlanoService.ZonaPlano;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Plano de la sala: el administrador lo guarda entero (zonas, mesas colocadas y elementos fijos) con la
 * version que leyo; el personal lo lee. El plano entero cuelga de «Mapa de mesas». Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlanoIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private MesaServiceImpl mesaService;
    @Autowired
    private MesaRepository mesas;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @Autowired
    private AjustesLocalService ajustesLocal;
    @MockitoBean
    private CorreoService correo;

    private static final RequestPostProcessor CAMARERO = user("plano_emp").roles("EMPLEADO");
    private static final RequestPostProcessor ADMIN = user("plano_admin").roles("ADMIN");

    private Mesa una;
    private Mesa otra;

    @BeforeEach
    void preparar() {
        una = mesa("PLANO-A");
        otra = mesa("PLANO-B");
    }

    private Mesa mesa(String codigo) {
        Mesa mesa = new Mesa();
        mesa.setCodigoqr(codigo);
        mesa.setEstado(EstadoMesa.DISPONIBLE);
        return mesaService.save(mesa);
    }

    /** Los ajustes de siempre con el mapa de mesas encendido o apagado. */
    private void mapa(boolean encendido) throws Exception {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
            valores[i] = componentes[i].getName().equals("mapaMesas") ? Boolean.valueOf(encendido)
                    : componentes[i].getAccessor().invoke(base);
        }
        ajustesLocal.guardar(AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores));
    }

    private Plano leer() throws Exception {
        String json = mvc.perform(get("/plano").with(CAMARERO)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return mapper.readValue(json, Plano.class);
    }

    private ResultActions guardar(Plano plano) throws Exception {
        return mvc.perform(put("/plano").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(plano)));
    }

    private static ZonaPlano zona(String clave, String nombre) {
        return new ZonaPlano(null, clave, nombre, 0, 24, 16, null);
    }

    private static MesaDelPlano colocada(Mesa mesa, String zona, int x, int y) {
        return new MesaDelPlano(mesa.getId(), null, null, zona, x, y, 2, 2, FormaMesa.CUADRADA, 0, 4);
    }

    private static MesaDelPlano de(Plano plano, Mesa mesa) {
        return plano.mesas().stream().filter(m -> m.id().equals(mesa.getId())).findFirst().orElseThrow();
    }

    /** Un plano con la sala y la terraza, las dos mesas en la sala, una mesa nueva en la terraza y la barra. */
    private Plano dibujar() throws Exception {
        Plano antes = leer();
        List<MesaDelPlano> suyas = new ArrayList<>(List.of(
                colocada(una, "sala", 0, 2),
                new MesaDelPlano(otra.getId(), null, null, "sala", 4, 2, 4, 2, FormaMesa.ALARGADA, 90, 6),
                new MesaDelPlano(null, null, null, "terraza", 1, 1, 2, 2, FormaMesa.REDONDA, 0, 2)));
        Plano nuevo = new Plano(antes.version(), List.of(zona("sala", "Sala"),
                        new ZonaPlano(null, "terraza", "Terraza", 1, 24, 16, TipoZona.TERRAZA)),
                List.of(new ElementoDelPlano(null, "sala", TipoElementoPlano.BARRA, 0, 0, 10, 1, 0)), suyas);
        String json = guardar(nuevo).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return mapper.readValue(json, Plano.class);
    }

    @Test
    void conElMapaApagadoNoSeLeeNiSeGuarda() throws Exception {
        mapa(false);
        mvc.perform(get("/plano").with(CAMARERO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("mapa de mesas está desactivado")));
        guardar(new Plano("x", List.of(), List.of(), List.of())).andExpect(status().isConflict());
    }

    @Test
    void soloElPersonalLoLeeYSoloElAdministradorLoGuarda() throws Exception {
        mapa(true);
        mvc.perform(get("/plano")).andExpect(status().isUnauthorized());
        mvc.perform(get("/plano").with(user("plano_cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(put("/plano").with(CAMARERO).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(leer())))
                .andExpect(status().isForbidden());
    }

    @Test
    void elAdministradorDibujaElPlanoYElCamareroLoVe() throws Exception {
        mapa(true);
        Plano antes = leer();
        Plano guardado = dibujar();

        assertThat(guardado.version()).isNotEqualTo(antes.version());
        assertThat(guardado.zonas()).extracting(ZonaPlano::nombre).containsExactly("Sala", "Terraza");
        // Sin tipo, la zona es interior; la terraza se dibuja como terraza
        assertThat(guardado.zonas()).extracting(ZonaPlano::tipo).containsExactly(TipoZona.INTERIOR, TipoZona.TERRAZA);
        String sala = guardado.zonas().get(0).clave();
        assertThat(guardado.elementos()).singleElement()
                .satisfies(e -> assertThat(e.zona()).isEqualTo(sala))
                .satisfies(e -> assertThat(e.tipo()).isEqualTo(TipoElementoPlano.BARRA));
        assertThat(de(guardado, otra).forma()).isEqualTo(FormaMesa.ALARGADA);
        assertThat(de(guardado, otra).giro()).isEqualTo(90);
        assertThat(de(guardado, otra).plazas()).isEqualTo(6);

        // La mesa nueva sale con el siguiente numero, su codigo y su token de QR
        MesaDelPlano nueva = guardado.mesas().stream().filter(m -> !m.id().equals(una.getId())
                && !m.id().equals(otra.getId()) && guardado.zonas().get(1).clave().equals(m.zona())).findFirst().orElseThrow();
        assertThat(nueva.numero()).isGreaterThan(otra.getNumero());
        assertThat(nueva.codigoqr()).isEqualTo("M" + nueva.numero());
        assertThat(mesas.findById(nueva.id()).orElseThrow().getTokenQr()).isNotBlank();

        // El camarero lee lo mismo
        Plano visto = leer();
        assertThat(visto.version()).isEqualTo(guardado.version());
        assertThat(de(visto, una).zona()).isEqualTo(sala);

        assertThat(auditoria.findAll())
                .filteredOn(e -> e.getAccion() == AccionAuditoria.PLANO_GUARDADO)
                .extracting(e -> e.getDetalle())
                .anyMatch(d -> d != null && d.contains("2 zonas") && d.contains("1 elemento") && d.contains("1 mesa nueva"));
    }

    @Test
    void conUnaVersionViejaNoSeGuardaYSeAvisa() throws Exception {
        mapa(true);
        Plano viejo = leer();
        dibujar();

        guardar(new Plano(viejo.version(), List.of(zona("z", "Comedor")), List.of(), List.of()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Otro administrador ha cambiado el plano")));
        assertThat(leer().zonas()).extracting(ZonaPlano::nombre).containsExactly("Sala", "Terraza");
    }

    @Test
    void loQueNoCabeOSeMontaNoSeGuarda() throws Exception {
        mapa(true);
        String version = leer().version();
        List<ZonaPlano> sala = List.of(new ZonaPlano(null, "s", "Sala", 0, 10, 8, null));

        guardar(new Plano(version, sala, List.of(), List.of(colocada(una, "s", 9, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("se sale de la zona")));
        guardar(new Plano(version, sala, List.of(), List.of(colocada(una, "s", 0, 0), colocada(otra, "s", 1, 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("se monta sobre la mesa " + una.getNumero())));
        guardar(new Plano(version, List.of(zona("a", "Sala"), zona("b", "sala")), List.of(), List.of()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("dos zonas que se llaman")));
        guardar(new Plano(version, sala, List.of(), List.of(
                new MesaDelPlano(una.getId(), otra.getNumero(), null, null, 0, 0, 2, 2, FormaMesa.CUADRADA, 0, 4))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("dos mesas con el número " + otra.getNumero())));
        guardar(new Plano(version, sala, List.of(), List.of(
                new MesaDelPlano(una.getId(), null, null, "s", 0, 0, 2, 2, FormaMesa.CUADRADA, 45, 4))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("0 o 90 grados")));

        // Girada, una mesa alargada de 4x2 ocupa 2x4: en una zona de 8 de alto cabe desde la fila 4
        guardar(new Plano(version, sala, List.of(), List.of(
                new MesaDelPlano(una.getId(), null, null, "s", 0, 4, 4, 2, FormaMesa.ALARGADA, 90, 6))))
                .andExpect(status().isOk());
    }

    @Test
    void dosMesasSeCambianElNumeroYAlBorrarUnaZonaSusMesasQuedanSinColocar() throws Exception {
        mapa(true);
        Plano guardado = dibujar();
        int deUna = una.getNumero();
        int deOtra = otra.getNumero();
        ZonaPlano sala = guardado.zonas().get(0);

        // Solo queda la sala; la mesa nueva de la terraza no viene y se queda sin colocar
        Plano cambiado = new Plano(guardado.version(), List.of(sala), List.of(), List.of(
                new MesaDelPlano(una.getId(), deOtra, null, sala.clave(), 0, 2, 2, 2, FormaMesa.CUADRADA, 0, 4),
                new MesaDelPlano(otra.getId(), deUna, null, sala.clave(), 4, 2, 2, 2, FormaMesa.REDONDA, 0, 2)));
        String json = guardar(cambiado).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Plano despues = mapper.readValue(json, Plano.class);

        assertThat(de(despues, una).numero()).isEqualTo(deOtra);
        assertThat(de(despues, otra).numero()).isEqualTo(deUna);
        assertThat(despues.zonas()).extracting(ZonaPlano::nombre).containsExactly("Sala");
        assertThat(despues.elementos()).isEmpty();
        assertThat(despues.mesas()).filteredOn(m -> m.zona() == null).isNotEmpty();
    }

    @Test
    void cadaMesaNuevaLlevaSuNumeroYNoSeRepite() throws Exception {
        assertThat(otra.getNumero()).isEqualTo(una.getNumero() + 1);
        mvc.perform(get("/mesas/" + una.getId())).andExpect(jsonPath("$.numero").value(una.getNumero()));

        mvc.perform(post("/mesas/").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoqr\":\"PLANO-C\",\"numero\":" + una.getNumero() + ",\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Ya hay otra mesa con el número")));
        mvc.perform(post("/mesas/").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoqr\":\"PLANO-C\",\"estado\":\"DISPONIBLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value(otra.getNumero() + 1));
    }
}
