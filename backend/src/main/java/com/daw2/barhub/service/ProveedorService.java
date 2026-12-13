package com.daw2.barhub.service;

import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.model.entity.Ingrediente;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.entity.Proveedor;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import com.daw2.barhub.model.repository.ExistenciasProducto;
import com.daw2.barhub.model.repository.IngredienteRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.model.repository.ProveedorRepository;
import com.daw2.barhub.tiemporeal.CambioEnTiempoReal;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Proveedores y lista de la compra, dentro de «Ingredientes y proveedores»
 * ({@link Funcion#INGREDIENTES_PROVEEDORES}). Cada ingrediente y cada producto con unidades puede
 * tener un proveedor. La lista de la compra junta, por proveedor, los ingredientes que quedan poco o
 * estan agotados y los productos sin unidades o bajo minimo. El navegador la envia por WhatsApp o por
 * correo con el mensaje ya escrito: BarHub no envia nada por su cuenta ni pasa datos a terceros.
 *
 * <p>Al recibir el pedido, «Recibido» suma las unidades de los productos y deja los ingredientes en
 * Disponible. Con la funcion apagada cada ruta responde 409 y los datos se guardan.
 */
@Service
public class ProveedorService {

    /** Cifras con un + delante si lleva prefijo; de 9 a 15 cifras, como un numero de WhatsApp. */
    private static final Pattern TELEFONO = Pattern.compile("\\+?\\d{9,15}");
    /** Lo que se quita de un telefono al escribirlo: espacios, guiones, puntos y parentesis. */
    private static final Pattern SEPARADORES_TELEFONO = Pattern.compile("[\\s\\-.()]");
    private static final Pattern CORREO = Pattern.compile("[^@\\s]+@[^@\\s.]+\\.[^@\\s]+");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n]]");

    /** Como sale el proveedor en la auditoria, delante de su id. */
    private static final String OBJETIVO_PROVEEDOR = "Proveedor #";

    /** Tipos de linea de la lista de la compra. */
    public static final String INGREDIENTE = "INGREDIENTE";
    public static final String PRODUCTO = "PRODUCTO";

    private final ProveedorRepository proveedores;
    private final IngredienteRepository ingredientes;
    private final ProductoRepository productos;
    private final ReglasDelLocal reglasDelLocal;
    private final ApplicationEventPublisher eventos;

    public ProveedorService(ProveedorRepository proveedores, IngredienteRepository ingredientes,
                            ProductoRepository productos, ReglasDelLocal reglasDelLocal,
                            ApplicationEventPublisher eventos) {
        this.proveedores = proveedores;
        this.ingredientes = ingredientes;
        this.productos = productos;
        this.reglasDelLocal = reglasDelLocal;
        this.eventos = eventos;
    }

    /** Un proveedor como lo ve el personal, con cuantos ingredientes y productos se le piden. */
    public record ProveedorVista(Long id, String nombre, String telefono, String correo, String notas,
                                 long ingredientes, long productos) {
    }

    /** Lo que escribe el administrador; los vacios se guardan como null. */
    public record DatosProveedor(String nombre, String telefono, String correo, String notas) {
    }

    /**
     * Una linea de la lista de la compra.
     *
     * @param tipo     {@link #INGREDIENTE} o {@link #PRODUCTO}
     * @param motivo   «Agotado», «Queda poco», «Sin unidades» o «Bajo mínimo»
     * @param unidades las que quedan (productos); null en los ingredientes, que no se cuentan
     * @param sugerido unidades que pedir, hasta el doble del minimo (productos); null en los ingredientes
     */
    public record LineaCompra(String tipo, Long id, String nombre, String motivo, Integer unidades,
                              Integer minimo, Integer sugerido) {
    }

    /** Lo que hay que pedirle a un proveedor; proveedor null: lo que aun no tiene proveedor. */
    public record GrupoCompra(ProveedorVista proveedor, List<LineaCompra> lineas) {
    }

    /** Unidades recibidas de un producto. */
    public record ProductoRecibido(Long id, Integer unidades) {
    }

    /** Lo que ha llegado: unidades por producto e ingredientes que vuelven a estar disponibles. */
    public record Recepcion(Long proveedorId, List<ProductoRecibido> productos, List<Long> ingredientes) {
    }

    /** Lo que ha cambiado al recibir, para el aviso de la pantalla («Coca-Cola +24», «Cebolla disponible»). */
    public record Recibido(List<String> cambios) {
    }

    public boolean activo() {
        return reglasDelLocal.ingredientesActivos();
    }

    // ---------- proveedores ----------

    @Transactional(readOnly = true)
    public List<ProveedorVista> listar() {
        comprobarActivo();
        Map<Long, Long> porIngredientes = contar(proveedores.ingredientesPorProveedor());
        Map<Long, Long> porProductos = contar(proveedores.productosPorProveedor());
        return proveedores.findAll().stream()
                .sorted(Comparator.comparing(Proveedor::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(p -> vista(p, porIngredientes.getOrDefault(p.getId(), 0L), porProductos.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    @Transactional
    public ProveedorVista crear(DatosProveedor datos) {
        comprobarActivo();
        Proveedor nuevo = new Proveedor();
        rellenar(nuevo, datos);
        Proveedor guardado = proveedores.save(nuevo);
        Auditoria.objetivo(OBJETIVO_PROVEEDOR + guardado.getId());
        Auditoria.detalle("Nuevo: " + guardado.getNombre());
        avisar(guardado.getId());
        return vista(guardado);
    }

    @Transactional
    public ProveedorVista editar(long id, DatosProveedor datos) {
        comprobarActivo();
        Proveedor proveedor = buscar(id);
        String antes = resumen(proveedor);
        rellenar(proveedor, datos);
        String despues = resumen(proveedor);
        if (!antes.equals(despues)) {
            Auditoria.objetivo(OBJETIVO_PROVEEDOR + id);
            Auditoria.detalle(antes + " a " + despues);
            avisar(id);
        }
        return vista(proveedores.save(proveedor));
    }

    /** Sus ingredientes y productos se quedan sin proveedor; nada mas cambia. */
    @Transactional
    public void borrar(long id) {
        comprobarActivo();
        Proveedor proveedor = buscar(id);
        String nombre = proveedor.getNombre();
        int sueltos = proveedores.soltarIngredientes(id) + proveedores.soltarProductos(id);
        proveedores.deleteById(id);
        Auditoria.objetivo(OBJETIVO_PROVEEDOR + id);
        Auditoria.detalle("Borrado: " + nombre + (sueltos > 0 ? " (" + sueltos + " sin proveedor)" : ""));
        avisar(id);
    }

    // ---------- asignar ----------

    /** A quien se le pide un ingrediente (null: a nadie). */
    @Transactional
    public Ingrediente asignarIngrediente(long ingredienteId, Long proveedorId) {
        comprobarActivo();
        Ingrediente ingrediente = ingredientes.findById(ingredienteId)
                .orElseThrow(() -> new EntityNotFoundException("Ingrediente no encontrado."));
        Proveedor nuevo = proveedorId == null ? null : buscar(proveedorId);
        Proveedor antes = ingrediente.getProveedor();
        if (!mismo(antes, nuevo)) {
            ingrediente.setProveedor(nuevo);
            Auditoria.objetivo("Ingrediente #" + ingredienteId);
            Auditoria.detalle(ingrediente.getNombre() + ": " + nombre(antes) + " a " + nombre(nuevo));
            eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.INGREDIENTE, ingredienteId, null));
        }
        return ingredientes.save(ingrediente);
    }

    /** A quien se le piden las unidades de un producto (null: a nadie). */
    @Transactional
    public Producto asignarProducto(long productoId, Long proveedorId) {
        comprobarActivo();
        Producto producto = productos.findById(productoId);
        if (producto == null) {
            throw new EntityNotFoundException("Producto no encontrado.");
        }
        Proveedor nuevo = proveedorId == null ? null : buscar(proveedorId);
        Proveedor antes = producto.getProveedor();
        if (!mismo(antes, nuevo)) {
            producto.setProveedor(nuevo);
            Auditoria.objetivo("Producto #" + productoId);
            Auditoria.detalle(producto.getNombre() + ": " + nombre(antes) + " a " + nombre(nuevo));
            eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.PRODUCTO, productoId, null));
        }
        return productos.save(producto);
    }

    // ---------- lista de la compra ----------

    /**
     * Lo que hay que pedir, por proveedor (por nombre) y al final lo que no tiene proveedor. Solo salen
     * los proveedores con algo que pedir.
     */
    @Transactional(readOnly = true)
    public List<GrupoCompra> listaDeLaCompra() {
        comprobarActivo();
        Map<Long, List<LineaCompra>> porProveedor = new LinkedHashMap<>();
        Map<Long, Proveedor> conocidos = new HashMap<>();
        List<LineaCompra> sinProveedor = new ArrayList<>();

        ingredientes.findAll().stream()
                .filter(i -> i.getEstado() == EstadoIngrediente.AGOTADO || i.getEstado() == EstadoIngrediente.QUEDA_POCO)
                .sorted(Comparator.comparing(Ingrediente::getNombre, String.CASE_INSENSITIVE_ORDER))
                .forEach(i -> anadir(i.getProveedor(), new LineaCompra(INGREDIENTE, i.getId(), i.getNombre(),
                        i.getEstado().texto(), null, null, null), porProveedor, conocidos, sinProveedor));

        productos.findAll().stream()
                .filter(ProveedorService::porPedir)
                .sorted(Comparator.comparing(Producto::getNombre, String.CASE_INSENSITIVE_ORDER))
                .forEach(p -> anadir(p.getProveedor(), new LineaCompra(PRODUCTO, p.getId(), p.getNombre(),
                        p.getStock() <= 0 ? "Sin unidades" : "Bajo mínimo", p.getStock(), p.getStockMinimo(),
                        sugerido(p.getStock(), p.getStockMinimo())), porProveedor, conocidos, sinProveedor));

        List<GrupoCompra> grupos = new ArrayList<>(porProveedor.entrySet().stream()
                .map(e -> new GrupoCompra(vista(conocidos.get(e.getKey())), e.getValue()))
                .sorted(Comparator.comparing((GrupoCompra g) -> g.proveedor().nombre(), String.CASE_INSENSITIVE_ORDER))
                .toList());
        if (!sinProveedor.isEmpty()) {
            grupos.add(new GrupoCompra(null, sinProveedor));
        }
        return grupos;
    }

    /** Un producto que lleva la cuenta de unidades y se ha quedado sin ellas o en su minimo. */
    static boolean porPedir(Producto p) {
        return p.getStock() != null
                && (p.getStock() <= 0 || (p.getStockMinimo() != null && p.getStock() <= p.getStockMinimo()));
    }

    /** Lo que falta para llegar al doble del minimo, y al menos 1: con 2 unidades y minimo 3, 4 (para tener 6). */
    static int sugerido(int unidades, Integer minimo) {
        int objetivo = minimo == null ? 0 : minimo * 2;
        return Math.max(1, objetivo - Math.max(0, unidades));
    }

    // ---------- recibido ----------

    /**
     * Ha llegado el pedido: suma las unidades de cada producto (sin pisar lo vendido mientras tanto) y
     * deja los ingredientes en Disponible. Se hace entero o no se hace: si algo no vale, no cambia nada. La pantalla
     * vuelve a pedir la lista despues (las unidades se suman en la base de datos, no en memoria).
     */
    @Transactional
    public Recibido recibir(Recepcion recepcion) {
        comprobarActivo();
        List<ProductoRecibido> deProductos = recepcion == null || recepcion.productos() == null ? List.of() : recepcion.productos();
        List<Long> deIngredientes = recepcion == null || recepcion.ingredientes() == null ? List.of() : recepcion.ingredientes();
        if (deProductos.isEmpty() && deIngredientes.isEmpty()) {
            throw new IllegalArgumentException("Marca qué ha llegado.");
        }
        Proveedor proveedor = recepcion.proveedorId() == null ? null : buscar(recepcion.proveedorId());

        // Primero se comprueba cada linea y despues se cambia: si algo no vale, no se toca nada
        List<ExistenciasProducto> aSumar = productosARecibir(deProductos);
        List<Ingrediente> aReponer = ingredientesAReponer(deIngredientes);

        List<String> hecho = new ArrayList<>();
        for (int i = 0; i < aSumar.size(); i++) {
            ExistenciasProducto hay = aSumar.get(i);
            int unidades = deProductos.get(i).unidades();
            if (productos.sumarStock(hay.id(), unidades) == 0) {
                throw new IllegalArgumentException(sinCuentaDeUnidades(hay));
            }
            hecho.add(hay.nombre() + " +" + unidades);
            eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.PRODUCTO, hay.id(), null));
        }
        for (Ingrediente ingrediente : aReponer) {
            if (ingrediente.getEstado() != EstadoIngrediente.DISPONIBLE) {
                ingrediente.setEstado(EstadoIngrediente.DISPONIBLE);
                ingredientes.save(ingrediente);
                eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.INGREDIENTE, ingrediente.getId(), null));
            }
            hecho.add(ingrediente.getNombre() + " disponible");
        }

        Auditoria.objetivo(proveedor == null ? "Sin proveedor" : OBJETIVO_PROVEEDOR + proveedor.getId());
        Auditoria.detalle((proveedor == null ? "" : proveedor.getNombre() + ": ") + String.join(", ", hecho));
        return new Recibido(hecho);
    }

    /** Los productos recibidos, comprobados: cada uno una vez, con unidades validas y llevando la cuenta. */
    private List<ExistenciasProducto> productosARecibir(List<ProductoRecibido> deProductos) {
        Set<Long> vistos = new HashSet<>();
        List<ExistenciasProducto> aSumar = new ArrayList<>();
        for (ProductoRecibido recibido : deProductos) {
            if (recibido == null || recibido.id() == null || !vistos.add(recibido.id())) {
                throw new IllegalArgumentException("Cada producto se recibe una sola vez.");
            }
            Integer unidades = recibido.unidades();
            if (unidades == null || unidades < 1 || unidades > StockService.MAX_AJUSTE) {
                throw new IllegalArgumentException("Las unidades recibidas tienen que estar entre 1 y " + StockService.MAX_AJUSTE + ".");
            }
            ExistenciasProducto hay = productos.existencias(recibido.id())
                    .orElseThrow(() -> new EntityNotFoundException("Producto no encontrado."));
            if (hay.stock() == null) {
                throw new IllegalArgumentException(sinCuentaDeUnidades(hay));
            }
            aSumar.add(hay);
        }
        return aSumar;
    }

    /** Los ingredientes recibidos, cada uno una vez y que existan. */
    private List<Ingrediente> ingredientesAReponer(List<Long> deIngredientes) {
        Set<Long> vistos = new HashSet<>();
        List<Ingrediente> aReponer = new ArrayList<>();
        for (Long id : deIngredientes) {
            if (id == null || !vistos.add(id)) {
                throw new IllegalArgumentException("Cada ingrediente se recibe una sola vez.");
            }
            aReponer.add(ingredientes.findById(id)
                    .orElseThrow(() -> new EntityNotFoundException("Ingrediente no encontrado.")));
        }
        return aReponer;
    }

    private static String sinCuentaDeUnidades(ExistenciasProducto hay) {
        return "«" + hay.nombre() + "» no lleva la cuenta de unidades: ponlas antes en Stock.";
    }

    // ---------- ayudas ----------

    private static void anadir(Proveedor proveedor, LineaCompra linea, Map<Long, List<LineaCompra>> porProveedor,
                               Map<Long, Proveedor> conocidos, List<LineaCompra> sinProveedor) {
        if (proveedor == null) {
            sinProveedor.add(linea);
            return;
        }
        conocidos.putIfAbsent(proveedor.getId(), proveedor);
        porProveedor.computeIfAbsent(proveedor.getId(), id -> new ArrayList<>()).add(linea);
    }

    private ProveedorVista vista(Proveedor p) {
        Map<Long, Long> porIngredientes = contar(proveedores.ingredientesPorProveedor());
        Map<Long, Long> porProductos = contar(proveedores.productosPorProveedor());
        return vista(p, porIngredientes.getOrDefault(p.getId(), 0L), porProductos.getOrDefault(p.getId(), 0L));
    }

    private static ProveedorVista vista(Proveedor p, long ingredientes, long productos) {
        return new ProveedorVista(p.getId(), p.getNombre(), p.getTelefono(), p.getCorreo(), p.getNotas(), ingredientes, productos);
    }

    private static Map<Long, Long> contar(List<Object[]> filas) {
        Map<Long, Long> cuenta = new HashMap<>();
        for (Object[] fila : filas) {
            cuenta.put((Long) fila[0], ((Number) fila[1]).longValue());
        }
        return cuenta;
    }

    private void rellenar(Proveedor proveedor, DatosProveedor datos) {
        if (datos == null) {
            throw new IllegalArgumentException("Faltan los datos del proveedor.");
        }
        String nombre = limpio(datos.nombre());
        if (nombre == null || nombre.length() > Proveedor.MAX_NOMBRE) {
            throw new IllegalArgumentException("El nombre del proveedor tiene que tener entre 1 y " + Proveedor.MAX_NOMBRE + " caracteres.");
        }
        proveedores.buscarPorNombre(nombre)
                .filter(otro -> !otro.getId().equals(proveedor.getId()))
                .ifPresent(otro -> {
                    throw new IllegalArgumentException("Ya hay un proveedor «" + otro.getNombre() + "».");
                });
        proveedor.setNombre(nombre);
        proveedor.setTelefono(telefono(datos.telefono()));
        proveedor.setCorreo(correo(datos.correo()));
        String notas = datos.notas() == null ? null : CONTROL.matcher(datos.notas()).replaceAll("").strip();
        if (notas != null && notas.length() > Proveedor.MAX_NOTAS) {
            throw new IllegalArgumentException("Las notas pueden tener hasta " + Proveedor.MAX_NOTAS + " caracteres.");
        }
        proveedor.setNotas(notas == null || notas.isEmpty() ? null : notas);
    }

    /** Sin espacios de mas ni caracteres de control; null si queda vacio. */
    static String limpio(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = CONTROL.matcher(texto).replaceAll("").strip().replaceAll("\\s+", " ");
        return limpio.isEmpty() ? null : limpio;
    }

    /** «+34 600 11 22 33» a «+34600112233»; null si esta vacio. */
    static String telefono(String texto) {
        String limpio = limpio(texto);
        if (limpio == null) {
            return null;
        }
        String cifras = SEPARADORES_TELEFONO.matcher(limpio).replaceAll("");
        if (!TELEFONO.matcher(cifras).matches()) {
            throw new IllegalArgumentException("El teléfono tiene que tener de 9 a 15 cifras (con + y prefijo si es de fuera de España).");
        }
        return cifras;
    }

    static String correo(String texto) {
        String limpio = limpio(texto);
        if (limpio == null) {
            return null;
        }
        if (limpio.length() > Proveedor.MAX_CORREO || !CORREO.matcher(limpio).matches()) {
            throw new IllegalArgumentException("El correo del proveedor no es válido.");
        }
        return limpio;
    }

    private static String resumen(Proveedor p) {
        return p.getNombre() + " (" + (p.getTelefono() == null ? "sin teléfono" : p.getTelefono())
                + ", " + (p.getCorreo() == null ? "sin correo" : p.getCorreo())
                + ", " + (p.getNotas() == null ? "sin notas" : "con notas") + ")";
    }

    private static boolean mismo(Proveedor a, Proveedor b) {
        return Objects.equals(a == null ? null : a.getId(), b == null ? null : b.getId());
    }

    private static String nombre(Proveedor p) {
        return p == null ? "sin proveedor" : p.getNombre();
    }

    private void comprobarActivo() {
        if (!activo()) {
            throw new IllegalStateException(Funcion.INGREDIENTES_PROVEEDORES.desactivada());
        }
    }

    private Proveedor buscar(long id) {
        return proveedores.findById(id).orElseThrow(() -> new EntityNotFoundException("Proveedor no encontrado."));
    }

    /** La pantalla de proveedores y la lista de la compra se recargan cuando se confirma el cambio. */
    private void avisar(Long proveedorId) {
        eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.PROVEEDOR, Objects.requireNonNull(proveedorId), null));
    }
}
