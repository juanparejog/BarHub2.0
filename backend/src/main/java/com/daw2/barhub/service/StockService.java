package com.daw2.barhub.service;

import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.repository.ExistenciasProducto;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.tiemporeal.CambioEnTiempoReal;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Stock de los productos, si el local lo lleva ({@link Funcion#STOCK_PRODUCTOS}). Cada producto puede
 * estar «Agotado» a mano y, si se quiere, llevar la cuenta de sus unidades con un minimo de aviso.
 *
 * <p>Las unidades bajan al crear el pedido, en su misma transaccion y solo si quedan: el descuento es
 * una sola sentencia en la base de datos ({@code stock >= cantidad}), asi que dos clientes no se llevan
 * la ultima a la vez. Vuelven al cancelarlo. Con la funcion apagada todo se puede pedir, no se descuenta
 * nada y los datos se guardan.
 */
@Service
public class StockService {

    /** Tope de unidades y del minimo, para que un error al escribir no se quede guardado. */
    public static final int MAX_UNIDADES = 99_999;
    /** Tope de un ajuste de golpe con +/-. */
    public static final int MAX_AJUSTE = 1_000;

    private final ProductoRepository productos;
    private final ReglasDelLocal reglasDelLocal;
    private final ApplicationEventPublisher eventos;

    public StockService(ProductoRepository productos, ReglasDelLocal reglasDelLocal, ApplicationEventPublisher eventos) {
        this.productos = productos;
        this.reglasDelLocal = reglasDelLocal;
        this.eventos = eventos;
    }

    /** El stock de un producto como lo ve el personal. */
    public record StockDto(Long id, String nombre, String tipoProducto, String imagen, boolean agotado,
                           Integer unidades, Integer minimo, boolean bajoMinimo, boolean sinExistencias) {

        static StockDto from(Producto p) {
            return from(p, p.getStock());
        }

        /** Con estas unidades en lugar de las que tenga el producto en memoria. */
        static StockDto from(Producto p, Integer unidades) {
            boolean bajo = unidades != null && p.getStockMinimo() != null && unidades <= p.getStockMinimo();
            boolean sin = p.isAgotado() || (unidades != null && unidades <= 0);
            return new StockDto(p.getId(), p.getNombre(),
                    p.getTipoProducto() == null ? null : p.getTipoProducto().name(), p.getImagen(),
                    p.isAgotado(), unidades, p.getStockMinimo(), bajo, sin);
        }
    }

    /** Lo que no se puede pedir por falta de stock, con el mensaje para el cliente. */
    public static class StockInsuficienteException extends IllegalArgumentException {
        public StockInsuficienteException(String mensaje) {
            super(mensaje);
        }
    }

    public boolean activo() {
        return reglasDelLocal.stockActivo();
    }

    // ---------- pedidos ----------

    /**
     * Comprueba, sin descontar, que hay de todo lo del pedido. Para el pago con tarjeta: lo que no se
     * va a poder pedir no se cobra.
     */
    @Transactional(readOnly = true)
    public void comprobar(Pedido pedido) {
        if (!activo()) {
            return;
        }
        for (Map.Entry<Long, Integer> linea : cantidades(pedido).entrySet()) {
            ExistenciasProducto hay = productos.existencias(linea.getKey())
                    .orElseThrow(() -> new IllegalArgumentException("Producto no valido."));
            if (hay.agotado() || (hay.stock() != null && hay.stock() < linea.getValue())) {
                throw new StockInsuficienteException(falta(hay));
            }
        }
    }

    /**
     * Descuenta las unidades del pedido. Devuelve si se ha descontado (false con la funcion apagada).
     * Si de algo no hay bastante, lanza {@link StockInsuficienteException} y, como va en la transaccion
     * del pedido, no se descuenta nada.
     */
    @Transactional
    public boolean descontar(Pedido pedido) {
        if (!activo()) {
            return false;
        }
        for (Map.Entry<Long, Integer> linea : cantidades(pedido).entrySet()) {
            if (productos.descontarStock(linea.getKey(), linea.getValue()) == 0) {
                ExistenciasProducto hay = productos.existencias(linea.getKey())
                        .orElseThrow(() -> new IllegalArgumentException("Producto no valido."));
                throw new StockInsuficienteException(falta(hay));
            }
            avisar(linea.getKey());
        }
        return true;
    }

    /** Al cancelar: vuelven las unidades que se descontaron al crearlo (si se descontaron). */
    @Transactional
    public void devolver(Pedido pedido) {
        if (!pedido.isStockDescontado()) {
            return;
        }
        for (Map.Entry<Long, Integer> linea : cantidades(pedido).entrySet()) {
            // Un producto que ya no lleva la cuenta de unidades se queda como esta
            productos.sumarStock(linea.getKey(), linea.getValue());
            avisar(linea.getKey());
        }
        pedido.setStockDescontado(false);
    }

    /** «Solo quedan 2 de Coca-Cola.» o «Tortilla está agotado.» */
    static String falta(ExistenciasProducto hay) {
        if (hay.agotado() || hay.stock() == null || hay.stock() <= 0) {
            return "«" + hay.nombre() + "» está agotado.";
        }
        return "Solo " + (hay.stock() == 1 ? "queda 1" : "quedan " + hay.stock()) + " de " + hay.nombre() + ".";
    }

    /** Unidades por producto, sumando las lineas del mismo producto, en orden de id (siempre igual: sin bloqueos cruzados). */
    private static Map<Long, Integer> cantidades(Pedido pedido) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        pedido.getDetalles().stream()
                .sorted(Comparator.comparing((DetallePedido d) -> d.getProducto().getId()))
                .forEach(d -> cantidades.merge(d.getProducto().getId(), d.getCantidad(), Integer::sum));
        return cantidades;
    }

    // ---------- carta ----------

    /** Ids de lo que la carta ensena como agotado; vacia con la funcion apagada. */
    @Transactional(readOnly = true)
    public List<Long> sinExistencias() {
        return activo() ? productos.idsSinExistencias() : List.of();
    }

    // ---------- pantalla de stock ----------

    @Transactional(readOnly = true)
    public List<StockDto> listar() {
        comprobarActivo();
        return productos.findAll().stream()
                .sorted(Comparator.comparing(Producto::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(StockDto::from)
                .toList();
    }

    /**
     * Pone las unidades (null: sin llevar la cuenta), el minimo de aviso (null: sin aviso) y si esta
     * agotado a mano. Queda en la auditoria con el antes y el despues.
     */
    @Transactional
    public StockDto ajustar(long id, Integer unidades, Integer minimo, boolean agotado) {
        comprobarActivo();
        validar(unidades, "Las unidades tienen");
        validar(minimo, "El mínimo tiene");
        Producto producto = buscar(id);
        String antes = resumen(producto);
        producto.setStock(unidades);
        producto.setStockMinimo(minimo);
        producto.setAgotado(agotado);
        String despues = resumen(producto);
        if (!antes.equals(despues)) {
            Auditoria.objetivo("Producto #" + id);
            Auditoria.detalle(producto.getNombre() + ": " + antes + " a " + despues);
            avisar(id);
        }
        return StockDto.from(productos.save(producto));
    }

    /** Suma o resta unidades (+1, -1...) sin pisar lo que se haya vendido mientras tanto. */
    @Transactional
    public StockDto sumar(long id, Integer cantidad) {
        comprobarActivo();
        if (cantidad == null || cantidad == 0 || Math.abs(cantidad) > MAX_AJUSTE) {
            throw new IllegalArgumentException("Indica cuántas unidades sumar o quitar (hasta " + MAX_AJUSTE + ").");
        }
        Producto producto = buscar(id);
        if (productos.sumarStock(id, cantidad) == 0) {
            ExistenciasProducto hay = productos.existencias(id).orElseThrow();
            throw new IllegalArgumentException(hay.stock() == null
                    ? "«" + hay.nombre() + "» no lleva la cuenta de unidades: escribe primero cuántas hay."
                    : "No quedan tantas unidades de «" + hay.nombre() + "»: hay " + hay.stock() + ".");
        }
        ExistenciasProducto hay = productos.existencias(id).orElseThrow();
        Auditoria.objetivo("Producto #" + id);
        Auditoria.detalle(hay.nombre() + ": " + (hay.stock() - cantidad) + " a " + hay.stock() + " unidades");
        avisar(id);
        // La sesion aun tiene las unidades de antes: se responde con las de la base de datos
        return StockDto.from(producto, hay.stock());
    }

    private void comprobarActivo() {
        if (!activo()) {
            throw new IllegalStateException(Funcion.STOCK_PRODUCTOS.desactivada());
        }
    }

    private Producto buscar(long id) {
        Producto producto = productos.findById(id);
        if (producto == null) {
            throw new EntityNotFoundException("Producto no encontrado.");
        }
        return producto;
    }

    private static void validar(Integer valor, String campo) {
        if (valor != null && (valor < 0 || valor > MAX_UNIDADES)) {
            throw new IllegalArgumentException(campo + " que estar entre 0 y " + MAX_UNIDADES + ".");
        }
    }

    /** «12 unidades, mínimo 3, no agotado», para la auditoria. */
    private static String resumen(Producto p) {
        return (p.getStock() == null ? "sin contar unidades" : p.getStock() + " unidades")
                + ", " + (p.getStockMinimo() == null ? "sin mínimo" : "mínimo " + p.getStockMinimo())
                + ", " + (p.isAgotado() ? "agotado" : "no agotado");
    }

    /** Las pantallas del personal (la de stock) se recargan cuando se confirma el cambio. */
    private void avisar(Long productoId) {
        eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.PRODUCTO, Objects.requireNonNull(productoId), null));
    }
}
