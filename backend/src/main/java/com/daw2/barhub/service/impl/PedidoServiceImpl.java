package com.daw2.barhub.service.impl;

import org.springframework.security.core.GrantedAuthority;
import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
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
import com.daw2.barhub.pago.VerificacionPago;
import com.daw2.barhub.service.PedidoService;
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

    @Override
    public Pedido save(Pedido entity) {
        return pedidoRepository.save(entity);
    }

    @Override
    public List<Pedido> findAll() {
        return pedidoRepository.findAll();
    }

    @Override
    public Pedido findById(long id) {
        return pedidoRepository.findById(id);
    }

    @Override
    public void delete(long id) {
        Pedido pedido = pedidoRepository.findById(id);
        if (pedido != null) {
            pedidoRepository.delete(pedido);
        }
    }

    @Override
    @Transactional
    public Pedido update(long id, Pedido entity) {
        Pedido pedidoExistente = pedidoRepository.findById(id);

        if (pedidoExistente != null) {
            if (entity.getUser() != null && entity.getUser().getId() != null) {
                User usuario = userRepository.findById(entity.getUser().getId())
                        .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Usuario no encontrado"));
                pedidoExistente.setUser(usuario);
            }

            if (entity.getMesa() != null && entity.getMesa().getId() != null) {
                Mesa mesa = mesaRepository.findById(entity.getMesa().getId())
                        .orElseThrow(() -> new RuntimeException("Mesa no encontrada"));
                pedidoExistente.setMesa(mesa);
            }

            pedidoExistente.setFecha(entity.getFecha());
            pedidoExistente.setEstado(entity.getEstado());
            if (entity.getEstadoPago() != null) {
                pedidoExistente.setEstadoPago(entity.getEstadoPago());
            }
            pedidoExistente.setPrecioTotal(entity.getPrecioTotal());

            return pedidoRepository.save(pedidoExistente);
        } else {
            return null;
        }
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
        Pedido pedido = new Pedido();
        pedido.setUser(buscarUsuarioDelPedido(username));
        pedido.setFecha(LocalDateTime.now(ZONA_LOCAL));
        // El estado nunca lo decide el cliente
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setMetodoPago(pedidoDto.getMetodoPago());
        // El estado del pago tampoco: en efectivo se cobra en el local; con tarjeta, solo si Stripe
        // confirma un pago cobrado por este importe, de este usuario y para estos productos
        pedido.setEstadoPago(EstadoPago.PENDIENTE);

        asignarTipoDePedido(pedido, pedidoDto);
        agregarLineas(pedido, pedidoDto);
        // Con los productos ya leidos de la carta: el minimo y las bebidas de los pedidos a domicilio
        reglasDelLocal.comprobarDomicilio(pedido.getTipoPedido(), pedido.getPrecioTotal(), soloBebidas(pedido));

        if ("tarjeta".equalsIgnoreCase(pedidoDto.getMetodoPago())) {
            verificacionPago.comprobar(pedidoDto.getPagoId(), pedido.getPrecioTotal(), pedidoDto.getDetalles(),
                    pedido.getUser() == null ? null : pedido.getUser().getId());
            pedido.setPagoId(pedidoDto.getPagoId());
            pedido.setEstadoPago(EstadoPago.COMPLETADO);
        }

        return pedidoRepository.save(pedido);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalDe(List<DetallePedidoDto> detalles) {
        return totalDe(detalles, null);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalDe(List<DetallePedidoDto> detalles, TipoPedido tipo) {
        if (tipo != null) {
            reglasDelLocal.comprobarPedido(tipo, "tarjeta");
        }
        PedidoDto lineas = new PedidoDto();
        lineas.setDetalles(detalles);
        Pedido borrador = new Pedido();
        agregarLineas(borrador, lineas);
        reglasDelLocal.comprobarDomicilio(tipo, borrador.getPrecioTotal(), soloBebidas(borrador));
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
            pedido.setMesa(buscarMesaDelPedido(pedidoDto));
        } else {
            throw new IllegalArgumentException("Debes seleccionar un tipo de pedido valido (MESA, DOMICILIO o RECOGER).");
        }
    }

    private Mesa buscarMesaDelPedido(PedidoDto pedidoDto) {
        Long mesaId = (pedidoDto.getMesaId() != null) ? pedidoDto.getMesaId() : pedidoDto.getIdMesa();
        if (mesaId == null) {
            throw new IllegalArgumentException("Para pedidos en local es obligatorio seleccionar una mesa.");
        }
        Mesa mesa = mesaRepository.findById(mesaId)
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
     * puede quitar lo que el bar ha marcado como quitable; el precio no cambia.
     */
    private static String ingredientesQuitados(Producto producto, List<String> pedidos) {
        if (pedidos == null || pedidos.isEmpty()) {
            return null;
        }
        if (pedidos.size() > 20) {
            throw new IllegalArgumentException("Linea de pedido no valida.");
        }
        Map<String, String> quitables = (producto.getIngredientes() == null ? List.<IngredienteProducto>of()
                : producto.getIngredientes()).stream()
                .filter(IngredienteProducto::isQuitable)
                .map(IngredienteProducto::getNombre)
                .collect(Collectors.toMap(n -> n.toLowerCase(Locale.ROOT), Function.identity(), (a, b) -> a));
        List<String> quitados = new ArrayList<>();
        for (String pedido : pedidos) {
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

    /** La nota en una sola linea, sin caracteres de control y con espacios simples; null si queda vacia. */
    private static String notaLimpia(String nota) {
        if (nota == null) {
            return null;
        }
        String limpia = nota.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
        if (limpia.isEmpty()) {
            return null;
        }
        if (limpia.codePointCount(0, limpia.length()) > NOTA_MAXIMA) {
            throw new IllegalArgumentException("La nota de un producto no puede pasar de " + NOTA_MAXIMA + " caracteres.");
        }
        return limpia;
    }

    @Override
    @Transactional
    public Pedido updateFromDto(long id, PedidoDto pedidoDto) {
        Pedido pedidoExistente = pedidoRepository.findById(id);

        if (pedidoExistente != null) {
            if (pedidoDto.getEstado() != null) {
                pedidoExistente.setEstado(pedidoDto.getEstado());
            }
            if (pedidoDto.getEstadoPago() != null) {
                pedidoExistente.setEstadoPago(pedidoDto.getEstadoPago());
            }
            // El total no se edita: sale de los precios de la carta al crear el pedido
            if (pedidoDto.getDireccionEnvio() != null) {
                pedidoExistente.setDireccionEnvio(pedidoDto.getDireccionEnvio());
            }
            if (pedidoDto.getTelefonoContacto() != null) {
                pedidoExistente.setTelefonoContacto(pedidoDto.getTelefonoContacto());
            }
            return pedidoRepository.save(pedidoExistente);
        }
        return null;
    }

    public List<Pedido> findPedidosPendientesEfectivo() {
        return pedidoRepository.findByMetodoPagoIgnoreCaseAndEstadoPago("efectivo", EstadoPago.PENDIENTE);
    }

    public List<Pedido> findPedidosConDetallesByUsuarioId(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdWithDetalles(usuarioId);
    }

    public List<Pedido> findByUsuarioIdWithDetalles(Long usuarioId) {
        return pedidoRepository.findByUsuarioIdWithDetalles(usuarioId);
    }
}