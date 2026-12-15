package com.daw2.barhub.service.impl;

import org.springframework.security.core.GrantedAuthority;
import com.daw2.barhub.factura.Facturacion;
import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.ajustes.PedidosCerradosException;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.MotivoCancelacion;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.enums.TipoProducto;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.pago.PasarelaPago;
import com.daw2.barhub.pago.PagoRechazadoException;
import com.daw2.barhub.pago.VerificacionPago;
import com.daw2.barhub.service.StockService;
import org.springframework.http.HttpStatus;
import com.daw2.barhub.service.CuentaService;
import com.daw2.barhub.service.PasosPedido;
import com.daw2.barhub.service.PedidoService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PedidoServiceImpl implements PedidoService {

    private static final ZoneId ZONA_LOCAL = ZoneId.of("Europe/Madrid");
    private static final int CANTIDAD_MAXIMA_POR_LINEA = 50;
    private static final int NOTA_MAXIMA = 100;
    private static final int NOTA_CANCELACION_MAXIMA = 140;
    private static final String NO_ENCONTRADO = "Pedido no encontrado.";
    private static final String EFECTIVO = "efectivo";

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private MesaRepository mesaRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private VerificacionPago verificacionPago;

    @Autowired
    private ReglasDelLocal reglasDelLocal;

    @Autowired
    private PasarelaPago pasarelaPago;

    @Autowired
    private CuentaService cuentaService;

    @Autowired
    private StockService stockService;

    @Autowired
    private Facturacion facturacion;

    @Override
    public List<Pedido> findAll() {
        return pedidoRepository.findAll();
    }

    @Override
    public Pedido findById(long id) {
        return pedidoRepository.findById(id);
    }

    @Override
    public List<Pedido> findByUsername(String username) {
        User usuario = userRepository.findByUsername(username)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Usuario no encontrado: " + username));
        return pedidoRepository.findByUsuarioIdWithDetalles(usuario.getId());
    }

    @Override
    @Transactional
    public Pedido crearPedidoSeguro(PedidoDto pedidoDto, String username) {
        // Lo primero: que el local acepte esta forma de pedir y de pagar (ajustes del local)
        reglasDelLocal.comprobarPedido(pedidoDto.getTipoPedido(), pedidoDto.getMetodoPago());
        boolean conTarjeta = "tarjeta".equalsIgnoreCase(pedidoDto.getMetodoPago());
        // Y que ahora se pueda: sin pausa y dentro del horario de pedidos. El personal puede anotar
        // pedidos igualmente. Con tarjeta se mira despues de comprobar el pago, para devolverlo si no
        boolean deCliente = !esPersonal();
        if (deCliente && !conTarjeta) {
            reglasDelLocal.comprobarAbierto(pedidoDto.getTipoPedido());
        }
        Pedido pedido = new Pedido();
        pedido.setUser(buscarUsuarioDelPedido(username));
        pedido.setFecha(LocalDateTime.now(ZONA_LOCAL));
        // El estado nunca lo decide el cliente
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setMetodoPago(pedidoDto.getMetodoPago());
        // El estado del pago tampoco: en efectivo se cobra en el local; con tarjeta, solo si Stripe
        // confirma un pago cobrado por este importe, de este usuario y para estos productos
        pedido.setEstadoPago(EstadoPago.PENDIENTE);
        // El enlace de seguimiento de quien lo pide, con o sin cuenta
        pedido.setTokenSeguimiento(TokenMesa.nuevo());

        asignarTipoDePedido(pedido, pedidoDto);
        agregarLineas(pedido, pedidoDto);
        // Con los productos ya leidos de la carta: el minimo y las bebidas de los pedidos a domicilio
        reglasDelLocal.comprobarDomicilio(pedido.getTipoPedido(), pedido.getPrecioTotal(), soloBebidas(pedido));

        if (conTarjeta) {
            verificacionPago.comprobar(pedidoDto.getPagoId(), pedido.getPrecioTotal(), pedidoDto.getDetalles(),
                    pedido.getUser() == null ? null : pedido.getUser().getId());
            pedido.setPagoId(pedidoDto.getPagoId());
            pedido.setEstadoPago(EstadoPago.COMPLETADO);
            if (deCliente) {
                comprobarAbiertoConPago(pedido);
            }
        }
        // La hora a la que deberia estar listo, con los minutos de ahora (los de serie y los de mas)
        pedido.setHoraEstimada(reglasDelLocal.horaEstimada(pedido.getTipoPedido(), pedido.getFecha()));
        // Lo ultimo, con el resto ya comprobado: las unidades bajan solo si el pedido sale adelante
        pedido.setStockDescontado(descontarStock(pedido));

        Pedido guardado = pedidoRepository.save(pedido);
        // Pagado con tarjeta: su factura, si el local las hace
        facturacion.alCambiarPago(guardado, EstadoPago.PENDIENTE);
        return guardado;
    }

    /**
     * Si entre el cobro y el pedido el local ha pausado esa forma de pedir o se ha pasado la hora, el
     * pedido no se hace y el pago con tarjeta se devuelve solo.
     */
    private void comprobarAbiertoConPago(Pedido pedido) {
        try {
            reglasDelLocal.comprobarAbierto(pedido.getTipoPedido());
        } catch (PedidosCerradosException e) {
            boolean devuelto = pasarelaPago.devolver(pedido.getPagoId());
            throw new PagoRechazadoException(HttpStatus.CONFLICT, e.getMessage() + (devuelto
                    ? " El pago con tarjeta se ha devuelto."
                    : " No se ha podido devolver el pago con tarjeta: pídeselo al personal del local."));
        }
    }

    /**
     * Descuenta las unidades del pedido si el local lleva el stock. Si de algo no hay bastante y ya
     * estaba pagado con tarjeta (se comprobo antes de cobrar, pero otro cliente pudo llevarse la ultima
     * mientras tanto), el pago se devuelve solo.
     */
    private boolean descontarStock(Pedido pedido) {
        try {
            return stockService.descontar(pedido);
        } catch (StockService.StockInsuficienteException e) {
            if (pedido.getPagoId() == null) {
                throw e;
            }
            boolean devuelto = pasarelaPago.devolver(pedido.getPagoId());
            throw new PagoRechazadoException(HttpStatus.CONFLICT, e.getMessage() + (devuelto
                    ? " El pago con tarjeta se ha devuelto."
                    : " No se ha podido devolver el pago con tarjeta: pídeselo al personal del local."));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalDe(List<DetallePedidoDto> detalles) {
        return totalDe(detalles, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalDe(List<DetallePedidoDto> detalles, TipoPedido tipo, String codigoPostal) {
        if (tipo != null) {
            reglasDelLocal.comprobarPedido(tipo, "tarjeta");
            if (!esPersonal()) {
                reglasDelLocal.comprobarAbierto(tipo);
            }
            reglasDelLocal.codigoPostal(tipo, codigoPostal);
        }
        PedidoDto lineas = new PedidoDto();
        lineas.setDetalles(detalles);
        Pedido borrador = new Pedido();
        agregarLineas(borrador, lineas);
        reglasDelLocal.comprobarDomicilio(tipo, borrador.getPrecioTotal(), soloBebidas(borrador));
        // Antes de cobrar con tarjeta: lo que esta agotado no se cobra
        stockService.comprobar(borrador);
        return borrador.getPrecioTotal();
    }

    /** Si todas las lineas son bebidas; un producto sin tipo cuenta como comida. */
    private static boolean soloBebidas(Pedido pedido) {
        return !pedido.getDetalles().isEmpty() && pedido.getDetalles().stream()
                .allMatch(d -> d.getProducto().getTipoProducto() == TipoProducto.BEBIDA);
    }

    private User buscarUsuarioDelPedido(String username) {
        String nombre = username;
        if (nombre == null) {
            Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
            nombre = (autenticacion != null) ? autenticacion.getName() : null;
        }
        if (nombre == null || nombre.equals("anonymousUser")) {
            return null;
        }
        return userRepository.findByUsername(nombre).orElse(null);
    }

    private void asignarTipoDePedido(Pedido pedido, PedidoDto pedidoDto) {
        TipoPedido tipo = pedidoDto.getTipoPedido();

        if (tipo == TipoPedido.DOMICILIO) {
            pedido.setTipoPedido(TipoPedido.DOMICILIO);
            pedido.setDireccionEnvio(pedidoDto.getDireccionEnvio());
            // Comprobado con la zona de reparto del local, si la tiene
            pedido.setCodigoPostal(reglasDelLocal.codigoPostal(tipo, pedidoDto.getCodigoPostal()));
            pedido.setTelefonoContacto(pedidoDto.getTelefonoContacto());
            pedido.setMesa(null);
        } else if (tipo == TipoPedido.RECOGER) {
            pedido.setTipoPedido(TipoPedido.RECOGER);
            pedido.setTelefonoContacto(pedidoDto.getTelefonoContacto());
            pedido.setDireccionEnvio(null);
            pedido.setMesa(null);
        } else if (tipo == TipoPedido.MESA) {
            pedido.setTipoPedido(TipoPedido.MESA);
            pedido.setDireccionEnvio(null);
            Mesa mesa = buscarMesaDelPedido(pedidoDto);
            pedido.setMesa(mesa);
            // Se suma a la cuenta abierta de la mesa o abre una; una mesa reservada no admite pedidos
            pedido.setCuenta(cuentaService.paraPedidoEnMesa(mesa));
            // El nombre del comensal solo si el local separa la cuenta por comensal
            pedido.setComensal(reglasDelLocal.cuentaPorComensal() ? CuentaService.nombreLimpio(pedidoDto.getComensal()) : null);
            pedido.setComensalId(pedido.getComensal() == null ? null : CuentaService.idComensalLimpio(pedidoDto.getComensalId()));
        } else {
            throw new IllegalArgumentException("Debes seleccionar un tipo de pedido valido (MESA, DOMICILIO o RECOGER).");
        }
    }

    private Mesa buscarMesaDelPedido(PedidoDto pedidoDto) {
        Long mesaId = (pedidoDto.getMesaId() != null) ? pedidoDto.getMesaId() : pedidoDto.getIdMesa();
        if (mesaId == null) {
            throw new IllegalArgumentException("Para pedidos en local es obligatorio seleccionar una mesa.");
        }
        // Bloqueada hasta el final: dos pedidos a la vez en una mesa libre abren una sola cuenta
        Mesa mesa = mesaRepository.bloquear(mesaId)
                .orElseThrow(() -> new IllegalArgumentException("La mesa especificada no existe"));
        // El cliente pide en una mesa con el enlace de su QR; el personal puede elegir cualquiera
        if (!esPersonal() && !TokenMesa.coincide(pedidoDto.getTokenMesa(), mesa.getTokenQr())) {
            throw new IllegalArgumentException("El QR de la mesa no es válido: escanéalo otra vez para pedir en mesa.");
        }
        return mesa;
    }

    private static boolean esPersonal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(rol -> rol.equals("ROLE_EMPLEADO") || rol.equals("ROLE_ADMIN"));
    }

    // Las lineas: el precio sale SIEMPRE de la base de datos
    private void agregarLineas(Pedido pedido, PedidoDto pedidoDto) {
        if (pedidoDto.getDetalles() == null || pedidoDto.getDetalles().isEmpty()) {
            throw new IllegalArgumentException("El pedido debe incluir al menos un producto.");
        }

        BigDecimal total = BigDecimal.ZERO;
        for (DetallePedidoDto detalleDto : pedidoDto.getDetalles()) {
            DetallePedido detalle = crearDetalle(pedido, detalleDto);
            pedido.getDetalles().add(detalle);
            total = total.add(detalle.getPrecioUnitario().multiply(BigDecimal.valueOf(detalle.getCantidad())));
        }
        pedido.setPrecioTotal(total.setScale(2, RoundingMode.HALF_UP));
    }

    private DetallePedido crearDetalle(Pedido pedido, DetallePedidoDto detalleDto) {
        Long prodId = detalleDto.getIdProducto();
        Integer cantidad = detalleDto.getCantidad();

        if (prodId == null || cantidad == null || cantidad < 1 || cantidad > CANTIDAD_MAXIMA_POR_LINEA) {
            throw new IllegalArgumentException("Linea de pedido no valida.");
        }

        Producto producto = productoRepository.findById(prodId)
                .orElseThrow(() -> new IllegalArgumentException("Producto no valido."));

        DetallePedido detalle = new DetallePedido();
        detalle.setPedido(pedido);
        detalle.setProducto(producto);
        detalle.setCantidad(cantidad);
        detalle.setPrecioUnitario(new BigDecimal(String.valueOf(producto.getPrecio()))
                .setScale(2, RoundingMode.HALF_UP));
        detalle.setSinIngredientes(ingredientesQuitados(producto, detalleDto.getSin()));
        detalle.setNota(notaLimpia(detalleDto.getNota()));
        return detalle;
    }

    /**
     * Los ingredientes que el cliente quita, con el nombre que les dio el bar y en su orden. Solo se
     * puede quitar lo que el bar ha marcado como quitable; el precio no cambia. Si el local lleva los
     * ingredientes, los quitables agotados se quitan aunque el cliente no lo pida: la cocina lo ve en
     * la comanda igual que si lo hubiera quitado el.
     */
    private String ingredientesQuitados(Producto producto, List<String> pedidos) {
        if (pedidos != null && pedidos.size() > 20) {
            throw new IllegalArgumentException("Linea de pedido no valida.");
        }
        List<String> agotados = stockService.ingredientesActivos() ? producto.quitablesAgotados() : List.of();
        if ((pedidos == null || pedidos.isEmpty()) && agotados.isEmpty()) {
            return null;
        }
        Map<String, String> quitables = quitables(producto);
        List<String> quitados = new ArrayList<>(agotados);
        for (String pedido : pedidos == null ? List.<String>of() : pedidos) {
            String nombre = pedido == null ? null : quitables.get(pedido.strip().toLowerCase(Locale.ROOT));
            if (nombre == null) {
                throw new IllegalArgumentException("No se puede quitar ese ingrediente de «" + producto.getNombre() + "».");
            }
            if (!quitados.contains(nombre)) {
                quitados.add(nombre);
            }
        }
        // En el orden de la carta, no en el que llegan
        List<String> orden = producto.getIngredientes().stream()
                .map(IngredienteProducto::getNombre).toList();
        quitados.sort((a, b) -> Integer.compare(orden.indexOf(a), orden.indexOf(b)));
        return String.join(", ", quitados);
    }

    /** Los ingredientes que se pueden quitar, por su nombre en minusculas. */
    private static Map<String, String> quitables(Producto producto) {
        List<IngredienteProducto> ingredientes = producto.getIngredientes() == null ? List.of() : producto.getIngredientes();
        return ingredientes.stream()
                .filter(IngredienteProducto::isQuitable)
                .map(IngredienteProducto::getNombre)
                .collect(Collectors.toMap(n -> n.toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));
    }

    /** La nota en una sola linea, sin caracteres de control y con espacios simples; null si queda vacia. */
    private static String notaLimpia(String nota) {
        return unaLinea(nota, NOTA_MAXIMA, "La nota de un producto");
    }

    private static String unaLinea(String texto, int maximo, String campo) {
        if (texto == null) {
            return null;
        }
        String limpia = texto.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
        if (limpia.isEmpty()) {
            return null;
        }
        if (limpia.codePointCount(0, limpia.length()) > maximo) {
            throw new IllegalArgumentException(campo + " no puede pasar de " + maximo + " caracteres.");
        }
        return limpia;
    }

    @Override
    @Transactional
    public Pedido updateFromDto(long id, PedidoDto pedidoDto) {
        Pedido pedido = pedidoRepository.findById(id);
        if (pedido == null) {
            return null;
        }
        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            if (cambiaAlgo(pedido, pedidoDto)) {
                throw new IllegalArgumentException("El pedido está cancelado: ya no se puede cambiar.");
            }
            return pedido;
        }

        EstadoPedido estadoAntes = pedido.getEstado();
        PasosPedido.Cambio paso = PasosPedido.comprobar(pedido.getTipoPedido(), estadoAntes, pedidoDto.getEstado());
        EstadoPago pagoAntes = pedido.getEstadoPago();
        AccionAuditoria cobro = cambioDeCobro(pedido, pedidoDto.getEstadoPago());

        if (paso != PasosPedido.Cambio.NINGUNO) {
            pedido.setEstado(pedidoDto.getEstado());
        }
        if (cobro != null) {
            pedido.setEstadoPago(pedidoDto.getEstadoPago());
        }
        // El total no se edita: sale de los precios de la carta al crear el pedido
        if (pedidoDto.getDireccionEnvio() != null) {
            pedido.setDireccionEnvio(pedidoDto.getDireccionEnvio());
        }
        if (pedidoDto.getTelefonoContacto() != null) {
            pedido.setTelefonoContacto(pedidoDto.getTelefonoContacto());
        }

        // A la auditoria, lo que toca al dinero o deshace un paso; el avance normal de cocina, no
        List<String> detalle = new ArrayList<>();
        if (paso == PasosPedido.Cambio.ATRAS) {
            detalle.add("Estado de " + estadoAntes + " a " + pedido.getEstado());
        }
        if (cobro != null) {
            detalle.add("Cobro de " + pagoAntes + " a " + pedido.getEstadoPago() + ", " + euros(pedido.getPrecioTotal()));
        }
        if (!detalle.isEmpty()) {
            Auditoria.accion(cobro != null ? cobro : AccionAuditoria.PEDIDO_ESTADO_ATRAS);
            Auditoria.objetivo("Pedido #" + pedido.getId());
            Auditoria.detalle(String.join(". ", detalle));
        }
        Pedido guardado = pedidoRepository.save(pedido);
        facturacion.alCambiarPago(guardado, pagoAntes);
        return guardado;
    }

    /**
     * Que cambio de cobro pide el personal: registrar el cobro en efectivo o anularlo. Los pagos con
     * tarjeta los confirma Stripe y una devolucion se hace cancelando el pedido.
     */
    private static AccionAuditoria cambioDeCobro(Pedido pedido, EstadoPago nuevo) {
        EstadoPago actual = pedido.getEstadoPago();
        if (nuevo == null || nuevo == actual) {
            return null;
        }
        if (!EFECTIVO.equalsIgnoreCase(pedido.getMetodoPago())) {
            throw new IllegalArgumentException("Los pagos con tarjeta los confirma Stripe: no se cambian a mano.");
        }
        if (actual == EstadoPago.PENDIENTE && nuevo == EstadoPago.COMPLETADO) {
            return AccionAuditoria.PEDIDO_COBRADO;
        }
        if (actual == EstadoPago.COMPLETADO && nuevo == EstadoPago.PENDIENTE) {
            return AccionAuditoria.PEDIDO_COBRO_ANULADO;
        }
        throw new IllegalArgumentException("Un pedido en efectivo solo se cobra o se anula su cobro; para devolverlo, cancélalo.");
    }

    private static boolean cambiaAlgo(Pedido pedido, PedidoDto dto) {
        return (dto.getEstado() != null && dto.getEstado() != pedido.getEstado())
                || (dto.getEstadoPago() != null && dto.getEstadoPago() != pedido.getEstadoPago())
                || (dto.getDireccionEnvio() != null && !dto.getDireccionEnvio().equals(pedido.getDireccionEnvio()))
                || (dto.getTelefonoContacto() != null && !dto.getTelefonoContacto().equals(pedido.getTelefonoContacto()));
    }

    @Override
    @Transactional
    public Cancelacion cancelar(long id, MotivoCancelacion motivo, String nota, String usuario) {
        if (motivo == null) {
            throw new IllegalArgumentException("Indica el motivo de la cancelación.");
        }
        if (motivo == MotivoCancelacion.CANCELADO_POR_EL_CLIENTE) {
            throw new IllegalArgumentException("Ese motivo es solo para cuando cancela el propio cliente.");
        }
        String notaLimpia = unaLinea(nota, NOTA_CANCELACION_MAXIMA, "La nota de la cancelación");
        Pedido pedido = pedidoRepository.findById(id);
        if (pedido == null) {
            throw new EntityNotFoundException(NO_ENCONTRADO);
        }
        return anular(pedido, motivo, notaLimpia, usuario);
    }

    @Override
    @Transactional
    public Cancelacion cancelarComoCliente(long id, String token, String usuario) {
        Pedido pedido = delCliente(id, token, usuario);
        if (cancelableHasta(pedido) == null) {
            throw new IllegalStateException("Ya no se puede cancelar desde aquí: pídeselo al personal del local.");
        }
        return anular(pedido, MotivoCancelacion.CANCELADO_POR_EL_CLIENTE, null, "cliente");
    }

    @Override
    @Transactional(readOnly = true)
    public Pedido seguimiento(long id, String token, String usuario) {
        return delCliente(id, token, usuario);
    }

    @Override
    public LocalDateTime cancelableHasta(Pedido pedido) {
        if (pedido.getEstado() != EstadoPedido.PENDIENTE || pedido.getFecha() == null) {
            return null;
        }
        int minutos = reglasDelLocal.minutosCancelacionCliente();
        if (minutos <= 0) {
            return null;
        }
        LocalDateTime hasta = pedido.getFecha().plusMinutes(minutos);
        return LocalDateTime.now(ZONA_LOCAL).isBefore(hasta) ? hasta : null;
    }

    /** El pedido si el token es el de su enlace o es de ese usuario; si no, el mismo 404 que si no existe. */
    private Pedido delCliente(long id, String token, String usuario) {
        Pedido pedido = pedidoRepository.findById(id);
        if (pedido == null) {
            throw new EntityNotFoundException(NO_ENCONTRADO);
        }
        boolean porEnlace = TokenMesa.coincide(token, pedido.getTokenSeguimiento());
        boolean porSesion = usuario != null && pedido.getUser() != null && usuario.equals(pedido.getUser().getUsername());
        if (!porEnlace && !porSesion) {
            throw new EntityNotFoundException(NO_ENCONTRADO);
        }
        return pedido;
    }

    /**
     * Cancela y devuelve el dinero: con tarjeta, en Stripe; en efectivo ya cobrado, en mano (el
     * personal lo devuelve y la caja deja de contarlo). Queda en la auditoria con su motivo.
     */
    private Cancelacion anular(Pedido pedido, MotivoCancelacion motivo, String nota, String quien) {
        if (PasosPedido.terminado(pedido.getEstado())) {
            throw new IllegalStateException(pedido.getEstado() == EstadoPedido.CANCELADO
                    ? "El pedido ya está cancelado."
                    : "El pedido ya está entregado: no se puede cancelar.");
        }
        String aviso = null;
        String pago = "";
        EstadoPago pagoAntes = pedido.getEstadoPago();
        if (pedido.getEstadoPago() == EstadoPago.COMPLETADO) {
            boolean conTarjeta = !EFECTIVO.equalsIgnoreCase(pedido.getMetodoPago());
            if (!conTarjeta) {
                pedido.setEstadoPago(EstadoPago.DEVUELTO);
                aviso = "Devuelve " + euros(pedido.getPrecioTotal()) + " en efectivo al cliente.";
                pago = " Efectivo devuelto en mano.";
            } else if (pedido.getPagoId() == null) {
                // Cobrado en la mesa con el datafono del local: se devuelve con el mismo datafono
                pedido.setEstadoPago(EstadoPago.DEVUELTO);
                aviso = "Devuelve " + euros(pedido.getPrecioTotal()) + " con el datáfono al cliente.";
                pago = " Devuelto con el datáfono.";
            } else if (pasarelaPago.devolver(pedido.getPagoId())) {
                pedido.setEstadoPago(EstadoPago.DEVUELTO);
                pago = " Pago con tarjeta devuelto.";
            } else {
                aviso = "No se ha podido devolver el pago con tarjeta: devuélvelo desde el panel de Stripe.";
                pago = " No se pudo devolver el pago con tarjeta.";
            }
        }
        pedido.setEstado(EstadoPedido.CANCELADO);
        pedido.setMotivoCancelacion(motivo);
        pedido.setNotaCancelacion(nota);
        pedido.setCanceladoEn(LocalDateTime.now(ZONA_LOCAL));
        pedido.setCanceladoPor(quien);
        // Las unidades vuelven al stock
        stockService.devolver(pedido);
        Auditoria.objetivo("Pedido #" + pedido.getId());
        Auditoria.detalle(motivo.texto() + (nota != null ? ": " + nota : "") + "." + pago);
        Pedido guardado = pedidoRepository.save(pedido);
        // Devuelto: rectificativa de su factura
        facturacion.alCambiarPago(guardado, pagoAntes);
        return new Cancelacion(guardado, aviso);
    }

    /** 12,50 €, como se escribe en España. */
    private static String euros(BigDecimal importe) {
        return String.format(Locale.forLanguageTag("es-ES"), "%.2f €", importe == null ? BigDecimal.ZERO : importe);
    }

    public List<Pedido> findPedidosPendientesEfectivo() {
        // Un pedido cancelado sin cobrar ya no se cobra
        return pedidoRepository.findByMetodoPagoIgnoreCaseAndEstadoPagoAndEstadoNot(
                EFECTIVO, EstadoPago.PENDIENTE, EstadoPedido.CANCELADO);
    }

    public List<Pedido> findPedidosConDetallesByUsuarioId(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdWithDetalles(usuarioId);
    }

    public List<Pedido> findByUsuarioIdWithDetalles(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdWithDetalles(usuarioId);
    }
}