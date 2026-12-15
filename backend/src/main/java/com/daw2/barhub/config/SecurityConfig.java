package com.daw2.barhub.config;

import com.daw2.barhub.auditoria.AccesoDenegadoAuditado;
import com.daw2.barhub.auth.jwt.AuthEntryPointJwt;
import com.daw2.barhub.auth.jwt.AuthTokenFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.beans.factory.annotation.Value;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.cors.allowed-origins:http://localhost:4200}")
    private List<String> origenesPermitidos;

    private final AuthEntryPointJwt unauthorizedHandler;
    public static final String ROL_ADMIN = "ADMIN";
    public static final String ROL_EMPLEADO = "EMPLEADO";
    public static final String ROL_CLIENTE = "CLIENTE";

    public SecurityConfig(AuthEntryPointJwt unauthorizedHandler) {
        this.unauthorizedHandler = unauthorizedHandler;
    }

    @Bean
    public AuthTokenFilter authenticationJwtTokenFilter() {
        return new AuthTokenFilter();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AccesoDenegadoAuditado accesoDenegado) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler)
                        .accessDeniedHandler(accesoDenegado))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Fin de una respuesta asincrona (Server-Sent Events): la peticion ya se autorizo al abrirla
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()

                        .requestMatchers("/error").permitAll()

                        .requestMatchers("/auth/**").permitAll()
                        // El enlace del QR de cada mesa lleva su token: solo para el personal, que lo imprime
                        .requestMatchers(HttpMethod.GET, "/mesas/{id:\\d+}/qr").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/productos/**", "/mesas/**").permitAll()
                        // Ajustes del local: los lee la web publica; cambiarlos, solo el administrador (mas abajo)
                        .requestMatchers(HttpMethod.GET, "/ajustes").permitAll()

                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()

                        // Avisos de la CSP: los envia el navegador sin credenciales
                        .requestMatchers(HttpMethod.POST, "/csp-informe").permitAll()

                        .requestMatchers(HttpMethod.GET, "/usuarios/{id:\\d+}").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/usuarios/{id:\\d+}").authenticated()
                        // Seguridad de la propia cuenta: siempre sobre el usuario del token
                        .requestMatchers("/perfil/**").authenticated()

                        // --- AVISOS EN TIEMPO REAL: comandas y mesas para el personal; sus pedidos para cada cliente ---
                        .requestMatchers(HttpMethod.GET, "/eventos/personal").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/eventos/mis-pedidos").authenticated()

                        // --- PERMITIR CREACIÓN DE PEDIDOS ---
                        .requestMatchers(HttpMethod.POST, "/pedidos").permitAll()
                        // Pago con tarjeta: como los pedidos, tambien sin cuenta. El pago se comprueba al crear el pedido
                        .requestMatchers(HttpMethod.GET, "/pagos/configuracion").permitAll()
                        .requestMatchers(HttpMethod.POST, "/pagos/intento").permitAll()
                        // Avisos de Stripe: sin sesion, los autentica la firma (PagoController.aviso)
                        .requestMatchers(HttpMethod.POST, "/pagos/webhook").permitAll()
                        // Seguimiento de un pedido por su enlace, sin cuenta: el token del enlace lo comprueba el controlador
                        .requestMatchers(HttpMethod.GET, "/pedidos/{id:\\d+}/seguimiento").permitAll()
                        .requestMatchers(HttpMethod.POST, "/pedidos/{id:\\d+}/seguimiento/cancelar").permitAll()
                        // Si ahora se puede pedir de cada forma (pausa, horario) y cuanto se tarda: la carta lo ensena.
                        // Pausar y sumar minutos es del personal (/pedidos/**)
                        .requestMatchers(HttpMethod.GET, "/pedidos/disponibilidad").permitAll()
                        // La factura de un pedido: quien lo hizo la ve con el enlace de su seguimiento (lo comprueba el controlador)
                        .requestMatchers(HttpMethod.GET, "/facturas/pedido/{id:\\d+}").permitAll()
                        .requestMatchers(HttpMethod.GET, "/facturas/cadena", "/facturas/envio").hasRole(ROL_ADMIN)
                        .requestMatchers(HttpMethod.POST, "/facturas/{id:\\d+}/subsanar").hasRole(ROL_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/facturas/sistema").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers(HttpMethod.GET, "/facturas", "/facturas/{id:\\d+}").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)

                        // --- GESTIÓN DE PEDIDOS Y COMANDAS PARA EMPLEADOS / ADMINS ---
                        .requestMatchers(HttpMethod.GET, "/pedidos/mis-pedidos").hasAnyRole(ROL_CLIENTE, ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers("/pedidos/**", "/detalles_pedidos/**", "/caja/**", "/cuentas/**").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        // Pantalla de stock: unidades y agotados de los productos
                        .requestMatchers("/stock", "/stock/**").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        // Catalogo de ingredientes: el estado lo cambia el personal; el resto, solo admins (@PreAuthorize)
                        .requestMatchers("/ingredientes", "/ingredientes/**").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        // Proveedores y lista de la compra: el personal la ve, la envia y marca lo recibido; dar de alta
                        // proveedores y asignarlos, solo admins (@PreAuthorize)
                        .requestMatchers("/proveedores", "/proveedores/**").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        // Plano de la sala: el personal lo ve; dibujarlo y guardarlo, solo admins
                        .requestMatchers(HttpMethod.GET, "/plano").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers("/plano").hasRole(ROL_ADMIN)

                        // --- REGISTRO DE JORNADA: cada empleado su turno; el listado completo, solo admins ---
                        .requestMatchers(HttpMethod.GET, "/turnos").hasRole(ROL_ADMIN)
                        .requestMatchers("/turnos/actual", "/turnos/terminar").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)

                        // --- ADMINS ---
                        .requestMatchers("/auditoria/**").hasRole(ROL_ADMIN)
                        .requestMatchers("/correo/**").hasRole(ROL_ADMIN)
                        .requestMatchers(HttpMethod.PATCH, "/mesas/{id:\\d+}/estado").hasAnyRole(ROL_EMPLEADO, ROL_ADMIN)
                        .requestMatchers("/productos/**", "/mesas/**").hasRole(ROL_ADMIN) 
                        .requestMatchers("/usuarios/**", "/roles/**").hasRole(ROL_ADMIN)
                        .requestMatchers("/ajustes", "/ajustes/**").hasRole(ROL_ADMIN)

                        .anyRequest().denyAll()
                );

        http.addFilterBefore(authenticationJwtTokenFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(origenesPermitidos);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Authorization"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}