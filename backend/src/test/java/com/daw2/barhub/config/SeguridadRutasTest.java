package com.daw2.barhub.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comprueba la matriz de permisos de SecurityConfig: quien no debe entrar, no entra.
 * Las respuestas 401 y 403 las decide la seguridad antes de llegar a ningun controlador.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SeguridadRutasTest {

    @Autowired
    private MockMvc mvc;

    /** Pasa si la seguridad deja llegar la peticion al controlador (aunque este responda un error). */
    private void assertPermitido(MockHttpServletRequestBuilder peticion) {
        try {
            int estado = mvc.perform(peticion).andReturn().getResponse().getStatus();
            assertNotEquals(401, estado);
            assertNotEquals(403, estado);
        } catch (Exception e) {
            // La excepcion procede del controlador: la peticion paso el filtro de seguridad.
        }
    }

    // ---------- sin sesion ----------

    @Test
    void sinSesionLasRutasDeAdministracionDan401() throws Exception {
        mvc.perform(get("/usuarios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/roles")).andExpect(status().isUnauthorized());
        mvc.perform(get("/caja/actual")).andExpect(status().isUnauthorized());
        mvc.perform(get("/pedidos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/pedidos/mis-pedidos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/facturas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/facturas/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/facturas/cadena")).andExpect(status().isUnauthorized());
        mvc.perform(get("/facturas/envio")).andExpect(status().isUnauthorized());
        mvc.perform(get("/facturas/sistema")).andExpect(status().isUnauthorized());
        mvc.perform(post("/facturas/1/subsanar")).andExpect(status().isUnauthorized());
        mvc.perform(get("/correo/estado")).andExpect(status().isUnauthorized());
        // Si el personal usa o no la verificacion en dos pasos no lo sabe cualquiera
        mvc.perform(get("/ajustes/acceso")).andExpect(status().isUnauthorized());
        mvc.perform(post("/productos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinSesionSePuedenVerLaCartaYLasMesasYCrearPedidos() {
        assertPermitido(get("/productos"));
        assertPermitido(get("/mesas"));
        assertPermitido(get("/actuator/health"));
        assertPermitido(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content("{}"));
        // Pago con tarjeta: como los pedidos, tambien sin cuenta
        assertPermitido(get("/pagos/configuracion"));
        assertPermitido(post("/pagos/intento").contentType(MediaType.APPLICATION_JSON).content("{}"));
        assertPermitido(post("/pagos/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"));
        // Seguimiento y cancelacion por el enlace del pedido: el token lo comprueba el controlador
        assertPermitido(get("/pedidos/1/seguimiento"));
        assertPermitido(post("/pedidos/1/seguimiento/cancelar").contentType(MediaType.APPLICATION_JSON).content("{}"));
        // La factura de un pedido: el controlador pide el enlace del seguimiento
        assertPermitido(get("/facturas/pedido/1"));
    }

    // ---------- cliente: no puede escalar privilegios ----------

    @Test
    @WithMockUser(roles = "CLIENTE")
    void unClienteNoAccedeALaAdministracion() throws Exception {
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/roles")).andExpect(status().isForbidden());
        mvc.perform(post("/productos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/mesas/1")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void unClienteNoAccedeALaGestionDelPersonal() throws Exception {
        mvc.perform(get("/caja/actual")).andExpect(status().isForbidden());
        mvc.perform(get("/pedidos")).andExpect(status().isForbidden());
        mvc.perform(get("/detalles_pedidos/1")).andExpect(status().isForbidden());
        // La antigua gestion de /seguimientos ya no existe: cualquier ruta sin declarar se deniega
        mvc.perform(get("/seguimientos/1")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void unClientePuedeVerSusPropiosPedidos() {
        assertPermitido(get("/pedidos/mis-pedidos"));
    }

    // ---------- empleado ----------

    @Test
    @WithMockUser(roles = "EMPLEADO")
    void unEmpleadoNoAccedeALaAdministracion() throws Exception {
        mvc.perform(get("/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/roles")).andExpect(status().isForbidden());
        mvc.perform(post("/productos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/mesas/1")).andExpect(status().isForbidden());
        mvc.perform(get("/facturas/cadena")).andExpect(status().isForbidden());
        mvc.perform(get("/facturas/envio")).andExpect(status().isForbidden());
        mvc.perform(post("/facturas/1/subsanar")).andExpect(status().isForbidden());
        mvc.perform(get("/correo/estado")).andExpect(status().isForbidden());
        mvc.perform(get("/ajustes/acceso")).andExpect(status().isForbidden());
        mvc.perform(put("/ajustes/acceso").contentType(MediaType.APPLICATION_JSON).content("{\"dosPasosObligatoria\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/correo/prueba")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "EMPLEADO")
    void unEmpleadoPuedeGestionarPedidosYCaja() {
        assertPermitido(get("/pedidos"));
        assertPermitido(get("/caja/actual"));
        assertPermitido(get("/facturas"));
        assertPermitido(get("/facturas/sistema"));
    }

    // ---------- administrador ----------

    @Test
    @WithMockUser(roles = "ADMIN")
    void unAdministradorPuedeEntrarEnLaAdministracion() {
        assertPermitido(get("/usuarios"));
        assertPermitido(get("/roles"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cualquierRutaNoPrevistaQuedaDenegadaIncluidoParaElAdministrador() throws Exception {
        mvc.perform(get("/ruta-que-no-existe")).andExpect(status().isForbidden());
    }
}
