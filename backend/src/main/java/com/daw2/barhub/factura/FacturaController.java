package com.daw2.barhub.factura;

import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.service.PedidoService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Facturas y libro de registros. El personal ve todas y las reimprime; quien hizo el pedido ve las suyas
 * con el enlace de su seguimiento (o con su sesion). La comprobacion de la cadena es del administrador.
 */
@RestController
@RequestMapping("/facturas")
public class FacturaController {

    private static final int POR_PAGINA = 50;
    private static final String NO_ENCONTRADA = "Factura no encontrada.";
    private static final Set<String> PERSONAL = Set.of("ROLE_EMPLEADO", "ROLE_ADMIN");

    private final Facturacion facturacion;
    private final RegistroFacturaRepository registros;
    private final PedidoService pedidos;
    private final EnvioAeat envio;
    private final SistemaInformatico sistema;
    private final boolean entornoReal;

    public FacturaController(Facturacion facturacion, RegistroFacturaRepository registros, PedidoService pedidos,
                             EnvioAeat envio, SistemaInformatico sistema,
                             @Value("${app.facturas.entorno:pruebas}") String entorno) {
        this.facturacion = facturacion;
        this.registros = registros;
        this.pedidos = pedidos;
        this.envio = envio;
        this.sistema = sistema;
        this.entornoReal = "real".equalsIgnoreCase(entorno.strip());
    }

    /** El libro de registros, del mas nuevo al mas antiguo, de 50 en 50. */
    @GetMapping
    public Map<String, Object> libro(@RequestParam(defaultValue = "0") int pagina) {
        Page<RegistroFactura> pagina0 = registros.findAllByOrderByIdDesc(PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
        return Map.of("registros", pagina0.map(RegistroResumenDto::from).getContent(), "hayMas", pagina0.hasNext());
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<?> factura(@PathVariable long id) {
        return registros.findById(id)
                .filter(r -> r.getTipoRegistro() == TipoRegistro.ALTA)
                .<ResponseEntity<?>>map(r -> ResponseEntity.ok(dto(r)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADA)));
    }

    /** Las facturas de un pedido (la factura y, si se devolvio, su rectificativa). */
    @GetMapping("/pedido/{id:\\d+}")
    public ResponseEntity<?> delPedido(@PathVariable long id, @RequestParam(name = "t", required = false) String token,
                                       Authentication authentication) {
        if (!esPersonal(authentication)) {
            try {
                pedidos.seguimiento(id, token, usuarioDe(authentication));
            } catch (EntityNotFoundException e) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(NO_ENCONTRADA));
            }
        }
        // Una subsanacion es otro registro de la misma factura: se da solo el ultimo de cada una
        Map<String, RegistroFactura> ultimas = new LinkedHashMap<>();
        registros.findByPedidoIdOrderByIdAsc(id).stream()
                .filter(r -> r.getTipoRegistro() == TipoRegistro.ALTA)
                .forEach(r -> ultimas.put(r.getNumSerie(), r));
        List<FacturaDto> facturas = ultimas.values().stream().map(this::dto).toList();
        return ResponseEntity.ok(facturas);
    }

    /** Como va el envio a la AEAT y lo que hay que subsanar. */
    @GetMapping("/envio")
    public Map<String, Object> envio() {
        List<RegistroResumenDto> porSubsanar = facturacion.porSubsanar().stream().map(RegistroResumenDto::from).toList();
        return Map.of("envio", envio.resumen(porSubsanar.size()), "porSubsanar", porSubsanar);
    }

    /** Corrige un registro rechazado (o aceptado con errores) con otro nuevo, que se envia solo. */
    @PostMapping("/{id:\\d+}/subsanar")
    public ResponseEntity<?> subsanar(@PathVariable long id) {
        try {
            return ResponseEntity.ok(RegistroResumenDto.from(facturacion.subsanar(id)));
        } catch (EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorDto.from(e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorDto.from(e.getMessage()));
        }
    }

    /** BarHub como sistema de facturacion y su declaracion responsable (para verla dentro de la app). */
    @GetMapping("/sistema")
    public SistemaInformatico.Declaracion sistema() {
        return sistema.declaracion();
    }

    @GetMapping("/cadena")
    public Facturacion.Comprobacion cadena() {
        return facturacion.comprobarCadena();
    }

    private FacturaDto dto(RegistroFactura r) {
        return FacturaDto.from(r, facturacion.anulada(r), entornoReal);
    }

    private static boolean esPersonal(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).anyMatch(PERSONAL::contains);
    }

    private static String usuarioDe(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName()) ? authentication.getName() : null;
    }
}
