package com.daw2.barhub.service;

import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.factura.Facturacion;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.Cuenta;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.repository.CuentaRepository;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.model.repository.PedidoRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Cuentas de las mesas. El primer pedido en una mesa libre abre su cuenta y los siguientes se suman a
 * ella; mientras esta abierta la mesa esta ocupada. El personal cobra lo pendiente (entero o lo de un
 * comensal) en efectivo o con el datafono, y cierra la cuenta cuando esta servida y cobrada entera. Lo
 * pagado con tarjeta al pedir ya llega cobrado.
 */
@Service
public class CuentaService {

    private static final ZoneId ZONA_LOCAL = ZoneId.of("Europe/Madrid");
    private static final Pattern ID_COMENSAL = Pattern.compile("^[A-Za-z0-9-]{8,40}$");
    private static final int NOMBRE_MAXIMO = 30;
    private static final String SIN_CUENTA = "Cuenta no encontrada.";

    /** Como se cobra en la mesa: en efectivo o con el datafono del local (cuenta como tarjeta en la caja). */
    public enum MetodoCobro {
        EFECTIVO, DATAFONO
    }

    /**
     * Lo que ha pedido un comensal. La clave lo distingue de otro con el mismo nombre; vacia es lo pedido
     * sin nombre (lo de la mesa, o lo que ha pedido el camarero sin decir para quien).
     */
    public record Comensal(String clave, String nombre, BigDecimal total, BigDecimal pendiente, List<Long> pedidos) {
    }

    /** La cuenta como la ve el personal. */
    public record Resumen(Long id, Long mesaId, String mesa, LocalDateTime abiertaEn, BigDecimal total,
                          BigDecimal pagado, BigDecimal pendiente, boolean porComensal, String noSePuedeCerrar,
                          List<Comensal> comensales, List<PedidoDto> pedidos) {
    }

    private final CuentaRepository cuentaRepository;
    private final MesaRepository mesaRepository;
    private final PedidoRepository pedidoRepository;
    private final ReglasDelLocal reglasDelLocal;
    private final Facturacion facturacion;

    public CuentaService(CuentaRepository cuentaRepository, MesaRepository mesaRepository,
                         PedidoRepository pedidoRepository, ReglasDelLocal reglasDelLocal, Facturacion facturacion) {
        this.cuentaRepository = cuentaRepository;
        this.mesaRepository = mesaRepository;
        this.pedidoRepository = pedidoRepository;
        this.reglasDelLocal = reglasDelLocal;
        this.facturacion = facturacion;
    }

    /**
     * La cuenta a la que se suma un pedido nuevo en esta mesa: la abierta o una nueva. La mesa tiene
     * que venir bloqueada ({@link MesaRepository#bloquear}) para que dos pedidos a la vez no abran dos.
     *
     * @throws IllegalArgumentException si la mesa esta reservada
     */
    public Cuenta paraPedidoEnMesa(Mesa mesa) {
        if (mesa.getEstado() == EstadoMesa.RESERVADA) {
            throw new IllegalArgumentException("La mesa está reservada: avisa al camarero.");
        }
        return cuentaRepository.findFirstByMesaIdAndCerradaEnIsNull(mesa.getId()).orElseGet(() -> {
            Cuenta cuenta = new Cuenta();
            cuenta.setMesa(mesa);
            cuenta.setAbiertaEn(ahora());
            return cuentaRepository.save(cuenta);
        });
    }

    /** Ids de las mesas con la cuenta abierta: las ocupadas. */
    @Transactional(readOnly = true)
    public Set<Long> mesasOcupadas() {
        return new HashSet<>(cuentaRepository.mesasConCuentaAbierta());
    }

    @Transactional(readOnly = true)
    public boolean tieneCuentaAbierta(long mesaId) {
        return cuentaRepository.findFirstByMesaIdAndCerradaEnIsNull(mesaId).isPresent();
    }

    @Transactional(readOnly = true)
    public List<Resumen> abiertas() {
        return cuentaRepository.findByCerradaEnIsNull().stream()
                .sorted(Comparator.comparing(Cuenta::getAbiertaEn))
                .map(this::resumen)
                .toList();
    }

    @Transactional(readOnly = true)
    public Resumen ver(long id) {
        return resumen(buscar(id));
    }

    @Transactional(readOnly = true)
    public Resumen deMesa(long mesaId) {
        Cuenta cuenta = cuentaRepository.findFirstByMesaIdAndCerradaEnIsNull(mesaId)
                .orElseThrow(() -> new EntityNotFoundException("La mesa no tiene la cuenta abierta."));
        return resumen(cuenta);
    }

    /**
     * Cobra lo pendiente de la cuenta, o solo lo de un comensal si se indica su clave.
     *
     * @throws IllegalStateException si la cuenta esta cerrada o no hay nada pendiente
     */
    @Transactional
    public Resumen cobrar(long id, MetodoCobro metodo, String clave) {
        if (metodo == null) {
            throw new IllegalArgumentException("Indica cómo se cobra: EFECTIVO o DATAFONO.");
        }
        if (clave != null && !reglasDelLocal.cuentaPorComensal()) {
            throw new IllegalStateException(Funcion.CUENTA_POR_COMENSAL.desactivada());
        }
        Cuenta cuenta = abierta(id);
        List<Pedido> aCobrar = pedidoRepository.findByCuentaIdOrderByFechaAscIdAsc(cuenta.getId()).stream()
                .filter(CuentaService::pendienteDeCobro)
                .filter(p -> clave == null || clave.equals(clave(p)))
                .toList();
        if (aCobrar.isEmpty()) {
            throw new IllegalStateException(clave == null
                    ? "No queda nada por cobrar en esta cuenta."
                    : "Ese comensal no tiene nada por cobrar.");
        }
        BigDecimal importe = BigDecimal.ZERO;
        for (Pedido pedido : aCobrar) {
            pedido.setMetodoPago(metodo == MetodoCobro.DATAFONO ? "tarjeta" : "efectivo");
            pedido.setEstadoPago(EstadoPago.COMPLETADO);
            importe = importe.add(pedido.getPrecioTotal());
        }
        pedidoRepository.saveAll(aCobrar);
        // Una factura por pedido cobrado, si el local las hace
        for (Pedido pedido : aCobrar) {
            facturacion.alCambiarPago(pedido, EstadoPago.PENDIENTE);
        }
        String quien = clave == null ? "" : " de " + nombreDe(aCobrar.get(0));
        Auditoria.objetivo(etiqueta(cuenta));
        Auditoria.detalle("Cobrado" + quien + ": " + euros(importe)
                + (metodo == MetodoCobro.DATAFONO ? " con el datáfono" : " en efectivo")
                + " (" + aCobrar.size() + (aCobrar.size() == 1 ? " pedido)." : " pedidos)."));
        return resumen(cuenta);
    }

    /**
     * Cierra la cuenta: la mesa queda libre.
     *
     * @throws IllegalStateException si queda algo por servir o por cobrar
     */
    @Transactional
    public Resumen cerrar(long id, String usuario) {
        Cuenta cuenta = abierta(id);
        List<Pedido> pedidos = pedidoRepository.findByCuentaIdOrderByFechaAscIdAsc(cuenta.getId());
        String motivo = noSePuedeCerrar(pedidos);
        if (motivo != null) {
            throw new IllegalStateException(motivo);
        }
        cuenta.setCerradaEn(ahora());
        cuenta.setCerradaPor(usuario);
        cuentaRepository.save(cuenta);
        Auditoria.objetivo(etiqueta(cuenta));
        Auditoria.detalle("Total " + euros(total(pedidos)) + " en " + pedidos.size()
                + (pedidos.size() == 1 ? " pedido." : " pedidos."));
        return resumen(cuenta, pedidos);
    }

    /**
     * Pasa la cuenta y sus pedidos a otra mesa (los clientes se cambian de sitio).
     *
     * @throws IllegalStateException si la otra mesa esta reservada o tiene su propia cuenta abierta
     */
    @Transactional
    public Resumen mover(long id, Long mesaDestinoId) {
        if (mesaDestinoId == null) {
            throw new IllegalArgumentException("Indica la mesa a la que se pasa la cuenta.");
        }
        Cuenta cuenta = abierta(id);
        Mesa origen = cuenta.getMesa();
        if (origen.getId().equals(mesaDestinoId)) {
            throw new IllegalArgumentException("La cuenta ya está en esa mesa.");
        }
        Mesa destino = mesaRepository.bloquear(mesaDestinoId)
                .orElseThrow(() -> new IllegalArgumentException("La mesa especificada no existe"));
        if (destino.getEstado() == EstadoMesa.RESERVADA) {
            throw new IllegalStateException("La mesa " + destino.numeroVisible() + " está reservada.");
        }
        if (cuentaRepository.findFirstByMesaIdAndCerradaEnIsNull(destino.getId()).isPresent()) {
            throw new IllegalStateException("La mesa " + destino.numeroVisible() + " ya tiene su cuenta abierta.");
        }
        List<Pedido> pedidos = pedidoRepository.findByCuentaIdOrderByFechaAscIdAsc(cuenta.getId());
        pedidos.forEach(p -> p.setMesa(destino));
        pedidoRepository.saveAll(pedidos);
        cuenta.setMesa(destino);
        cuentaRepository.save(cuenta);
        Auditoria.objetivo("Cuenta #" + cuenta.getId());
        Auditoria.detalle("De la mesa " + origen.numeroVisible() + " a la " + destino.numeroVisible() + ".");
        return resumen(cuenta, pedidos);
    }

    /** El nombre que pone el comensal: una linea, sin espacios de mas; null si no pone nada. */
    public static String nombreLimpio(String nombre) {
        if (nombre == null) {
            return null;
        }
        String limpio = nombre.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
        if (limpio.isEmpty()) {
            return null;
        }
        if (limpio.length() > NOMBRE_MAXIMO) {
            throw new IllegalArgumentException("El nombre del comensal no puede pasar de " + NOMBRE_MAXIMO + " caracteres.");
        }
        return limpio;
    }

    /** El id del movil del comensal si tiene la forma de los que genera la web; si no, null. */
    public static String idComensalLimpio(String id) {
        return id != null && ID_COMENSAL.matcher(id).matches() ? id : null;
    }

    // --- Ayudas ---

    private Cuenta buscar(long id) {
        return cuentaRepository.conMesa(id).orElseThrow(() -> new EntityNotFoundException(SIN_CUENTA));
    }

    private Cuenta abierta(long id) {
        Cuenta cuenta = buscar(id);
        if (!cuenta.abierta()) {
            throw new IllegalStateException("La cuenta ya está cerrada.");
        }
        return cuenta;
    }

    private Resumen resumen(Cuenta cuenta) {
        return resumen(cuenta, pedidoRepository.findByCuentaIdOrderByFechaAscIdAsc(cuenta.getId()));
    }

    private Resumen resumen(Cuenta cuenta, List<Pedido> pedidos) {
        BigDecimal total = total(pedidos);
        BigDecimal pendiente = pedidos.stream().filter(CuentaService::pendienteDeCobro)
                .map(Pedido::getPrecioTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean porComensal = reglasDelLocal.cuentaPorComensal();
        Mesa mesa = cuenta.getMesa();
        return new Resumen(cuenta.getId(), mesa.getId(), mesa.numeroVisible(), cuenta.getAbiertaEn(), total,
                total.subtract(pendiente), pendiente, porComensal,
                cuenta.abierta() ? noSePuedeCerrar(pedidos) : "La cuenta ya está cerrada.",
                porComensal ? comensales(pedidos) : List.of(), PedidoDto.from(pedidos));
    }

    /** Lo de cada comensal, en el orden en que pidieron; lo pedido sin nombre, al final. */
    static List<Comensal> comensales(List<Pedido> pedidos) {
        Map<String, List<Pedido>> grupos = new LinkedHashMap<>();
        for (Pedido pedido : pedidos) {
            if (pedido.getEstado() != EstadoPedido.CANCELADO) {
                grupos.computeIfAbsent(clave(pedido), k -> new ArrayList<>()).add(pedido);
            }
        }
        List<Comensal> lista = new ArrayList<>();
        Map<String, Integer> repetidos = new LinkedHashMap<>();
        Comensal sinNombre = null;
        for (Map.Entry<String, List<Pedido>> grupo : grupos.entrySet()) {
            List<Pedido> suyos = grupo.getValue();
            String nombre = nombreDe(suyos.get(0));
            if (grupo.getKey().isEmpty()) {
                sinNombre = new Comensal("", null, total(suyos), pendiente(suyos), ids(suyos));
                continue;
            }
            int veces = repetidos.merge(nombre.toLowerCase(Locale.ROOT), 1, Integer::sum);
            lista.add(new Comensal(grupo.getKey(), veces == 1 ? nombre : nombre + " (" + veces + ")",
                    total(suyos), pendiente(suyos), ids(suyos)));
        }
        if (sinNombre != null) {
            lista.add(sinNombre);
        }
        return lista;
    }

    /**
     * Que comensal es: su nombre y, si lo tiene, su movil (dos «Juan» con su movil cada uno no se
     * mezclan, y el movil del camarero, que pide para varios, tampoco junta nombres distintos). Vacio,
     * sin nombre.
     */
    static String clave(Pedido pedido) {
        if (pedido.getComensal() == null) {
            return "";
        }
        String nombre = pedido.getComensal().toLowerCase(Locale.ROOT);
        return pedido.getComensalId() != null ? "m:" + pedido.getComensalId() + ":" + nombre : "n:" + nombre;
    }

    private static String nombreDe(Pedido pedido) {
        return pedido.getComensal() == null ? "la mesa" : pedido.getComensal();
    }

    /** Lo que falta para poder cerrar la cuenta; null si se puede. */
    static String noSePuedeCerrar(List<Pedido> pedidos) {
        boolean sinServir = pedidos.stream().anyMatch(p -> !PasosPedido.terminado(p.getEstado()));
        if (sinServir) {
            return "Quedan pedidos sin servir: sírvelos o cancélalos antes de cerrar la cuenta.";
        }
        BigDecimal pendiente = pendiente(pedidos);
        if (pendiente.signum() > 0) {
            return "Queda " + euros(pendiente) + " por cobrar.";
        }
        return null;
    }

    private static boolean pendienteDeCobro(Pedido pedido) {
        return pedido.getEstado() != EstadoPedido.CANCELADO && pedido.getEstadoPago() == EstadoPago.PENDIENTE;
    }

    private static BigDecimal total(List<Pedido> pedidos) {
        return pedidos.stream().filter(p -> p.getEstado() != EstadoPedido.CANCELADO)
                .map(Pedido::getPrecioTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal pendiente(List<Pedido> pedidos) {
        return pedidos.stream().filter(CuentaService::pendienteDeCobro)
                .map(Pedido::getPrecioTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<Long> ids(List<Pedido> pedidos) {
        return pedidos.stream().map(Pedido::getId).toList();
    }

    private static String etiqueta(Cuenta cuenta) {
        return "Mesa " + cuenta.getMesa().numeroVisible() + ", cuenta #" + cuenta.getId();
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.now(ZONA_LOCAL);
    }

    /** 12,50 €, como se escribe en España. */
    private static String euros(BigDecimal importe) {
        return String.format(Locale.forLanguageTag("es-ES"), "%.2f €", importe);
    }
}
