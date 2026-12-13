package com.daw2.barhub.service;

import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.model.entity.Ingrediente;
import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.enums.EstadoIngrediente;
import com.daw2.barhub.model.repository.IngredienteRepository;
import com.daw2.barhub.tiemporeal.CambioEnTiempoReal;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Catalogo de ingredientes del local. Cada nombre esta una vez: al guardar un producto, sus
 * ingredientes se buscan por nombre (sin distinguir mayusculas) y los nuevos se anaden solos.
 *
 * <p>Con «Ingredientes y proveedores» encendido ({@link Funcion#INGREDIENTES_PROVEEDORES}), cada
 * ingrediente esta Disponible, Queda poco o Agotado. Uno agotado que no se puede quitar deja el
 * producto agotado; uno quitable hace que el producto se sirva sin el (ver StockService y el pedido).
 * Apagada, los ingredientes son solo informativos, la pantalla del catalogo no abre y su estado se
 * guarda para cuando se encienda.
 */
@Service
public class IngredienteService {

    /** Lo mismo que acepta el formulario del producto: sin comas, que separan los quitados en el pedido. */
    private static final Pattern NOMBRE_VALIDO = Pattern.compile("[^,;\\p{Cntrl}]+");
    /** Como sale el ingrediente en la auditoria, delante de su id. */
    private static final String OBJETIVO_INGREDIENTE = "Ingrediente #";

    private final IngredienteRepository ingredientes;
    private final ReglasDelLocal reglasDelLocal;
    private final ApplicationEventPublisher eventos;

    public IngredienteService(IngredienteRepository ingredientes, ReglasDelLocal reglasDelLocal,
                              ApplicationEventPublisher eventos) {
        this.ingredientes = ingredientes;
        this.reglasDelLocal = reglasDelLocal;
        this.eventos = eventos;
    }

    /**
     * Un ingrediente del catalogo como lo ve el personal, con los productos que lo llevan y a quien se
     * le pide (proveedorId y proveedor null: a nadie todavia).
     */
    public record IngredienteVista(Long id, String nombre, EstadoIngrediente estado, List<String> productos,
                                   Long proveedorId, String proveedor) {

        static IngredienteVista de(Ingrediente i, List<String> productos) {
            return new IngredienteVista(i.getId(), i.getNombre(), i.getEstado(), productos,
                    i.getProveedor() == null ? null : i.getProveedor().getId(),
                    i.getProveedor() == null ? null : i.getProveedor().getNombre());
        }
    }

    public boolean activo() {
        return reglasDelLocal.ingredientesActivos();
    }

    // ---------- productos ----------

    /**
     * Los ingredientes de un producto, cada uno con el suyo del catalogo (buscado por nombre o creado).
     * Dos que acaben siendo el mismo no se pueden guardar.
     */
    @Transactional
    public List<IngredienteProducto> enCatalogo(List<IngredienteProducto> deUnProducto) {
        if (deUnProducto == null || deUnProducto.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> vistos = new HashSet<>();
        List<IngredienteProducto> enCatalogo = new ArrayList<>();
        for (IngredienteProducto ingrediente : deUnProducto) {
            String nombre = limpio(ingrediente.getNombre());
            Ingrediente delCatalogo = ingredientes.buscarPorNombre(nombre)
                    .orElseGet(() -> ingredientes.save(new Ingrediente(nombre)));
            if (!vistos.add(delCatalogo.getId())) {
                throw new IllegalArgumentException("El ingrediente «" + delCatalogo.getNombre() + "» está repetido.");
            }
            enCatalogo.add(new IngredienteProducto(delCatalogo, ingrediente.isQuitable()));
        }
        return enCatalogo;
    }

    /** Nombres de lo agotado, para la carta abierta; vacia con la funcion apagada. */
    @Transactional(readOnly = true)
    public List<String> agotados() {
        return activo() ? ingredientes.nombresEn(EstadoIngrediente.AGOTADO) : List.of();
    }

    // ---------- pantalla de ingredientes ----------

    @Transactional(readOnly = true)
    public List<IngredienteVista> listar() {
        comprobarActivo();
        Map<Long, List<String>> productos = new HashMap<>();
        for (Object[] fila : ingredientes.productosPorIngrediente()) {
            productos.computeIfAbsent((Long) fila[0], id -> new ArrayList<>()).add((String) fila[1]);
        }
        return ingredientes.findAll().stream()
                .sorted(Comparator.comparing(Ingrediente::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(i -> IngredienteVista.de(i, productos.getOrDefault(i.getId(), List.of())))
                .toList();
    }

    /** Uno solo, como sale en la lista (despues de asignarle proveedor, por ejemplo). */
    @Transactional(readOnly = true)
    public IngredienteVista vistaDe(long id) {
        comprobarActivo();
        return vista(buscar(id));
    }

    /** Disponible, Queda poco o Agotado. Queda en la auditoria con el antes y el despues. */
    @Transactional
    public IngredienteVista cambiarEstado(long id, EstadoIngrediente estado) {
        comprobarActivo();
        if (estado == null) {
            throw new IllegalArgumentException("Indica si está disponible, queda poco o está agotado.");
        }
        Ingrediente ingrediente = buscar(id);
        EstadoIngrediente antes = ingrediente.getEstado();
        if (antes != estado) {
            ingrediente.setEstado(estado);
            Auditoria.objetivo(OBJETIVO_INGREDIENTE + id);
            Auditoria.detalle(ingrediente.getNombre() + ": " + texto(antes) + " a " + estado.texto());
            avisar(id);
        }
        return vista(ingredientes.save(ingrediente));
    }

    /** Uno nuevo en el catalogo, Disponible (tambien se crean solos al guardar un producto). */
    @Transactional
    public IngredienteVista crear(String nombre) {
        comprobarActivo();
        String limpio = limpio(nombre);
        if (ingredientes.buscarPorNombre(limpio).isPresent()) {
            throw new IllegalArgumentException("Ya hay un ingrediente «" + limpio + "».");
        }
        Ingrediente nuevo = ingredientes.save(new Ingrediente(limpio));
        Auditoria.objetivo(OBJETIVO_INGREDIENTE + nuevo.getId());
        Auditoria.detalle("Nuevo: " + limpio);
        avisar(nuevo.getId());
        return vista(nuevo);
    }

    /** Cambia el nombre en el catalogo y, con el, en todos los productos que lo llevan. */
    @Transactional
    public IngredienteVista renombrar(long id, String nombre) {
        comprobarActivo();
        String limpio = limpio(nombre);
        Ingrediente ingrediente = buscar(id);
        ingredientes.buscarPorNombre(limpio)
                .filter(otro -> !otro.getId().equals(ingrediente.getId()))
                .ifPresent(otro -> {
                    throw new IllegalArgumentException("Ya hay un ingrediente «" + otro.getNombre() + "».");
                });
        String antes = ingrediente.getNombre();
        if (!antes.equals(limpio)) {
            ingrediente.setNombre(limpio);
            Auditoria.objetivo(OBJETIVO_INGREDIENTE + id);
            Auditoria.detalle(antes + " a " + limpio);
            avisar(id);
        }
        return vista(ingredientes.save(ingrediente));
    }

    /** Solo si ya no lo lleva ningun producto: un ingrediente en uso se quita antes de los productos. */
    @Transactional
    public void borrar(long id) {
        comprobarActivo();
        Ingrediente ingrediente = buscar(id);
        long productos = ingredientes.productosQueLoLlevan(id);
        if (productos > 0) {
            throw new IllegalStateException("«" + ingrediente.getNombre() + "» lo "
                    + (productos == 1 ? "lleva 1 producto" : "llevan " + productos + " productos")
                    + ": quítalo antes de la ficha del producto.");
        }
        ingredientes.delete(ingrediente);
        Auditoria.objetivo(OBJETIVO_INGREDIENTE + id);
        Auditoria.detalle("Borrado: " + ingrediente.getNombre());
        avisar(id);
    }

    private IngredienteVista vista(Ingrediente ingrediente) {
        List<String> productos = ingredientes.productosPorIngrediente().stream()
                .filter(fila -> Objects.equals(fila[0], ingrediente.getId()))
                .map(fila -> (String) fila[1])
                .toList();
        return IngredienteVista.de(ingrediente, productos);
    }

    private void comprobarActivo() {
        if (!activo()) {
            throw new IllegalStateException(Funcion.INGREDIENTES_PROVEEDORES.desactivada());
        }
    }

    private Ingrediente buscar(long id) {
        return ingredientes.findById(id).orElseThrow(() -> new EntityNotFoundException("Ingrediente no encontrado."));
    }

    /** El nombre con espacios simples; uno vacio, largo o con comas no vale. */
    static String limpio(String nombre) {
        String limpio = nombre == null ? "" : nombre.strip().replaceAll("\\s+", " ");
        if (limpio.isEmpty() || limpio.length() > Ingrediente.MAX_NOMBRE || !NOMBRE_VALIDO.matcher(limpio).matches()) {
            throw new IllegalArgumentException("El nombre del ingrediente tiene que tener entre 1 y "
                    + Ingrediente.MAX_NOMBRE + " caracteres, sin comas.");
        }
        return limpio;
    }

    private static String texto(EstadoIngrediente estado) {
        return estado == null ? "sin estado" : estado.texto();
    }

    /** Las pantallas del personal (ingredientes y stock) se recargan cuando se confirma el cambio. */
    private void avisar(Long ingredienteId) {
        eventos.publishEvent(new CambioEnTiempoReal(CambioEnTiempoReal.INGREDIENTE, Objects.requireNonNull(ingredienteId), null));
    }
}
