package com.daw2.barhub.ajustes;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.EventoAuditoriaRepository;
import com.daw2.barhub.auth.correo.CorreoService;
import com.daw2.barhub.auth.dosfactores.LoginDePrueba;
import com.daw2.barhub.auth.models.Role;
import com.daw2.barhub.auth.models.RoleEnum;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.RoleRepository;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.entity.RitmoPedidos;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.model.repository.RitmoPedidosRepository;
import com.daw2.barhub.pago.PasarelaPago;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ajustes de pedidos: la pausa por forma de pedir (con su hora de vuelta), el horario de pedidos, el
 * tiempo estimado con sus minutos de mas y la zona de reparto. El servidor lo comprueba entero para los
 * clientes; el personal puede seguir anotando pedidos. Cada prueba se deshace al terminar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AjustesPedidosIntegrationTest {

    private static final String CLAVE = "Secreto123";
    private static final String DISPONIBILIDAD = "/pedidos/disponibilidad";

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
    @Autowired
    private RitmoPedidosRepository ritmos;
    @Autowired
    private EventoAuditoriaRepository auditoria;
    @MockitoBean
    private CorreoService correo;
    @MockitoBean
    private PasarelaPago pasarela;

    private Long tortilla;
    private String empleado;

    @BeforeEach
    void preparar() throws Exception {
        Role role = roleRepository.findByName(RoleEnum.ROLE_EMPLEADO)
                .orElseGet(() -> roleRepository.saveAndFlush(Role.builder().name(RoleEnum.ROLE_EMPLEADO).build()));
        userRepository.saveAndFlush(User.builder()
                .username("ritmo_emp")
                .email("ritmo_emp@test.local")
                .password(passwordEncoder.encode(CLAVE))
                .nombre("Prueba")
                .apellido1("Tests")
                .roles(new HashSet<>(Set.of(role)))
                .build());
        Producto producto = new Producto();
        producto.setNombre("Tortilla del ritmo");
        producto.setPrecio(4.5);
        producto.setTipoProducto(TipoProducto.TAPA);
        tortilla = productoRepository.saveAndFlush(producto).getId();
        empleado = "Bearer " + new LoginDePrueba(mvc, mapper).token("ritmo_emp", CLAVE);
        when(pasarela.disponible()).thenReturn(true);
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

    /** Pedido de tres tortillas (13,50 €: pasa el minimo a domicilio de la demostracion). */
    private String pedido(String tipo, String metodoPago, String codigoPostal) throws Exception {
        Map<String, Object> cuerpo = new HashMap<>(Map.of(
                "tipoPedido", tipo,
                "direccionEnvio", "Calle Mayor 1, 06001 Badajoz",
                "telefonoContacto", "600000000",
                "metodoPago", metodoPago,
                "detalles", List.of(Map.of("id_producto", tortilla, "cantidad", 3))));
        if (codigoPostal != null) {
            cuerpo.put("codigo_postal", codigoPostal);
        }
        return mapper.writeValueAsString(cuerpo);
    }

    private MockHttpServletRequestBuilder pedir(String tipo, String codigoPostal) throws Exception {
        return post("/pedidos").contentType(MediaType.APPLICATION_JSON).content(pedido(tipo, "EFECTIVO", codigoPostal));
    }

    /** Un horario en el que hoy y mañana no se pide: solo pasado mañana, por la mañana. */
    private static List<List<FranjaHoraria>> horarioDePasadoManana() {
        LocalDate pasadoManana = LocalDate.now(DisponibilidadPedidos.MADRID).plusDays(2);
        List<List<FranjaHoraria>> dias = new ArrayList<>();
        for (int i = 0; i < HorarioPedidos.DIAS_SEMANA; i++) {
            dias.add(i == pasadoManana.getDayOfWeek().getValue() - 1
                    ? List.of(new FranjaHoraria("10:00", "12:00")) : List.of());
        }
        return dias;
    }

    @Test
    void cualquieraVeSiSePuedePedirYCuantoSeTarda() throws Exception {
        mvc.perform(get(DISPONIBILIDAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].tipo").value("MESA"))
                .andExpect(jsonPath("$[0].abierto").value(true))
                .andExpect(jsonPath("$[0].minutos").doesNotExist())
                .andExpect(jsonPath("$[1].tipo").value("RECOGER"))
                .andExpect(jsonPath("$[1].minutos").value(20))
                .andExpect(jsonPath("$[2].tipo").value("DOMICILIO"))
                .andExpect(jsonPath("$[2].minutos").value(40));
    }

    @Test
    void soloElPersonalPausaYEnPausaElClienteNoPuedePedir() throws Exception {
        String pausa = "{\"motivo\":\"Sin repartidor\",\"hasta\":\"\"}";
        mvc.perform(put(DISPONIBILIDAD + "/DOMICILIO/pausa").contentType(MediaType.APPLICATION_JSON).content(pausa))
                .andExpect(status().isUnauthorized());

        mvc.perform(put(DISPONIBILIDAD + "/domicilio/pausa").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content(pausa))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.abierto").value(false))
                .andExpect(jsonPath("$.cerrado").value("PAUSA"))
                .andExpect(jsonPath("$.motivoPausa").value("Sin repartidor"));

        mvc.perform(pedir("DOMICILIO", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ahora mismo no aceptamos pedidos a domicilio: Sin repartidor."));
        // Lo demas sigue abierto, y el personal puede anotar el pedido igualmente
        mvc.perform(pedir("RECOGER", null)).andExpect(status().isCreated());
        mvc.perform(pedir("DOMICILIO", null).header("Authorization", empleado)).andExpect(status().isCreated());
        assertThat(auditoria.findAll()).anyMatch(e -> e.getAccion() == AccionAuditoria.PEDIDOS_PAUSADOS
                && "ritmo_emp".equals(e.getUsuario()));

        mvc.perform(delete(DISPONIBILIDAD + "/DOMICILIO/pausa").header("Authorization", empleado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.abierto").value(true));
        mvc.perform(pedir("DOMICILIO", null)).andExpect(status().isCreated());
    }

    @Test
    void unaPausaConHoraSeAcabaSolaAlLlegarLaHora() throws Exception {
        mvc.perform(put(DISPONIBILIDAD + "/RECOGER/pausa").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"hasta\":\"25:00\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(DISPONIBILIDAD + "/RECOGER/pausa").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"hasta\":\"21:30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pausaHasta", startsWith(""))) // hoy o mañana, segun la hora de la prueba
                .andExpect(jsonPath("$.abre").exists());

        RitmoPedidos ritmo = ritmos.findById(TipoPedido.RECOGER).orElseThrow();
        ritmo.setPausaHasta(LocalDateTime.now(DisponibilidadPedidos.MADRID).minusMinutes(1));
        ritmos.saveAndFlush(ritmo);

        mvc.perform(pedir("RECOGER", null)).andExpect(status().isCreated());
    }

    @Test
    void fueraDelHorarioDePedidosElClienteNoPuedePedir() throws Exception {
        ajustesCon(Map.of("horarioPedidos", horarioDePasadoManana()));

        mvc.perform(get(DISPONIBILIDAD))
                .andExpect(jsonPath("$[1].abierto").value(false))
                .andExpect(jsonPath("$[1].cerrado").value("HORARIO"))
                .andExpect(jsonPath("$[1].abre").exists());
        mvc.perform(pedir("RECOGER", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", startsWith(
                        "Ahora no se pueden hacer pedidos para recoger: estamos fuera del horario de pedidos. Se puede pedir el ")));
        mvc.perform(pedir("RECOGER", null).header("Authorization", empleado)).andExpect(status().isCreated());
    }

    @Test
    void cadaPedidoGuardaSuHoraEstimadaConLosMinutosDeMas() throws Exception {
        mvc.perform(put(DISPONIBILIDAD + "/RECOGER/minutos-extra").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutos\":500}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(DISPONIBILIDAD + "/RECOGER/minutos-extra").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutos\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutos").value(30))
                .andExpect(jsonPath("$.minutosExtra").value(10));

        String respuesta = mvc.perform(pedir("RECOGER", null))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Map<?, ?> creado = mapper.readValue(respuesta, Map.class);
        LocalDateTime fecha = LocalDateTime.parse((String) creado.get("fecha"));
        LocalDateTime estimada = LocalDateTime.parse((String) creado.get("hora_estimada"));
        assertThat(ChronoUnit.SECONDS.between(fecha.atZone(DisponibilidadPedidos.MADRID), estimada.atZone(DisponibilidadPedidos.MADRID)))
                .isBetween(29L * 60, 30L * 60);

        // En mesa la demostracion no da estimacion
        ajustesCon(Map.of("minutosRecoger", 0));
        mvc.perform(pedir("RECOGER", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hora_estimada").doesNotExist());
    }

    @Test
    void aDomicilioSoloSeRepartePorLaZonaDelLocal() throws Exception {
        ajustesCon(Map.of("codigosPostales", List.of("06002", " 06001", "06001")));
        assertThat(ajustes.obtener().codigosPostales()).containsExactly("06001", "06002");

        mvc.perform(pedir("DOMICILIO", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Escribe el código postal de la entrega: solo repartimos en algunas zonas."));
        mvc.perform(pedir("DOMICILIO", "6001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El código postal tiene que tener cinco cifras."));
        mvc.perform(pedir("DOMICILIO", "28001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No repartimos en el código postal 28001."));
        mvc.perform(pedir("DOMICILIO", "06001"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo_postal").value("06001"));
        // Para recoger no hace falta
        mvc.perform(pedir("RECOGER", null)).andExpect(status().isCreated());

        // Antes de cobrar con tarjeta: fuera de la zona no se cobra
        mvc.perform(post("/pagos/intento").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acepta_condiciones\":true,\"tipo_pedido\":\"DOMICILIO\",\"codigo_postal\":\"28001\",\"detalles\":"
                                + "[{\"id_producto\":" + tortilla + ",\"cantidad\":3}]}"))
                .andExpect(status().isBadRequest());
        verify(pasarela, never()).crear(anyLong(), anyString(), anyMap(), anyString());
    }

    @Test
    void enPausaNoSeCobra() throws Exception {
        mvc.perform(put(DISPONIBILIDAD + "/RECOGER/pausa").header("Authorization", empleado)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"Cocina llena\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/pagos/intento").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acepta_condiciones\":true,\"tipo_pedido\":\"RECOGER\",\"detalles\":[{\"id_producto\":" + tortilla + ",\"cantidad\":3}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ahora mismo no aceptamos pedidos para recoger: Cocina llena."));
        verify(pasarela, never()).crear(anyLong(), anyString(), anyMap(), anyString());
    }

    @Test
    void losAjustesDePedidosSeGuardanSoloSiSonValidos() {
        AjustesLocalDto base = AjustesLocalDto.from(AjustesLocal.porDefecto());
        assertThat(base.horarioPedidos()).isNull();
        assertThat(base.minutosRecoger()).isEqualTo(20);
        assertThat(base.minutosDomicilio()).isEqualTo(40);
        assertThat(base.codigosPostales()).isEmpty();

        ajustesCon(Map.of("horarioPedidos", horarioDePasadoManana(), "cierreAntesMinutos", 15));
        assertThat(ajustes.obtener().horarioPedidos()).isEqualTo(horarioDePasadoManana());
        assertThat(ajustes.obtener().cierreAntesMinutos()).isEqualTo(15);

        Map<String, Object> malos = Map.of("cierreAntesMinutos", 500, "minutosDomicilio", -5,
                "codigosPostales", List.of("06001", "Badajoz"));
        try {
            ajustesCon(malos);
            throw new AssertionError("Se han guardado unos ajustes de pedidos que no valen");
        } catch (AjustesLocalService.AjustesNoValidosException e) {
            assertThat(e.getErrores()).containsExactly(
                    "Los minutos antes del cierre tienen que ser de 0 a 120.",
                    "El tiempo estimado de cada forma de pedir tiene que ser de 0 a 180 minutos.",
                    "Estos códigos postales no tienen cinco cifras: Badajoz.");
        }
    }
}
