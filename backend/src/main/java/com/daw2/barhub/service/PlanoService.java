package com.daw2.barhub.service;

import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.model.entity.ElementoPlano;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.entity.Zona;
import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.enums.FormaMesa;
import com.daw2.barhub.model.enums.TipoElementoPlano;
import com.daw2.barhub.model.enums.TipoZona;
import com.daw2.barhub.model.repository.ElementoPlanoRepository;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.model.repository.ZonaRepository;
import com.daw2.barhub.service.impl.MesaServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Plano de la sala ({@link Funcion#MAPA_MESAS}). El administrador lo dibuja por zonas (Sala, Terraza...):
 * cada zona es una cuadricula en la que coloca sus mesas (con forma, giro y plazas) y algunos elementos
 * fijos para orientarse (barra, puerta, pared, columna). El personal lo lee para ver las mesas en el
 * plano. Se guarda entero de una vez y con la version que se leyo: si otro administrador lo ha
 * cambiado mientras tanto, no se guarda ({@link PlanoCambiadoException}).
 *
 * <p>La version es una huella del plano tal como esta en la base de datos, asi que tambien cambia si
 * se crea o se borra una mesa desde su pantalla.
 */
@Service
public class PlanoService {

    public static final int MAX_ZONAS = 12;
    public static final int MAX_NOMBRE_ZONA = 30;
    public static final int ANCHO_MINIMO = 6;
    public static final int ANCHO_MAXIMO = 40;
    public static final int ALTO_MINIMO = 4;
    public static final int ALTO_MAXIMO = 30;
    public static final int MAX_ELEMENTOS = 300;
    /** Casillas que puede ocupar una mesa por cada lado. */
    public static final int LADO_MESA_MAXIMO = 6;
    public static final int MAX_PLAZAS = 30;
    /** Mesas nuevas que se pueden crear en un solo guardado. */
    public static final int MAX_MESAS_NUEVAS = 50;

    /**
     * Una zona del plano. {@code clave} es como la nombran sus mesas y elementos: el id para las que ya
     * estan guardadas y cualquier texto («nueva-1») para las nuevas. {@code tipo} solo cambia como se
     * dibuja; si no viene, interior.
     */
    public record ZonaPlano(Long id, String clave, String nombre, Integer orden, Integer ancho, Integer alto,
                            TipoZona tipo) {
    }

    /** Un elemento fijo en la zona {@code zona} (su clave). */
    public record ElementoDelPlano(Long id, String zona, TipoElementoPlano tipo, Integer x, Integer y,
                                   Integer ancho, Integer alto, Integer giro) {
    }

    /**
     * Una mesa: en la zona {@code zona} (su clave) o sin colocar (null). Sin id, es una mesa nueva y el
     * servidor le pone su codigo y su token de QR.
     */
    public record MesaDelPlano(Long id, Integer numero, String codigoqr, String zona, Integer x, Integer y,
                               Integer ancho, Integer alto, FormaMesa forma, Integer giro, Integer plazas) {
    }

    /** El plano entero, con la version que hay que devolver al guardarlo. */
    public record Plano(String version, List<ZonaPlano> zonas, List<ElementoDelPlano> elementos,
                        List<MesaDelPlano> mesas) {
    }

    /** Otro administrador ha guardado el plano (o ha cambiado las mesas) despues de leerlo. */
    public static class PlanoCambiadoException extends IllegalStateException {
        public PlanoCambiadoException() {
            super("Otro administrador ha cambiado el plano mientras lo editabas. Recarga para ver sus cambios "
                    + "y vuelve a hacer los tuyos.");
        }
    }

    /** Dos guardados a la vez no se pisan: el segundo ve la version nueva y se rechaza. */
    private static final ReentrantLock GUARDANDO = new ReentrantLock();

    private final ZonaRepository zonaRepository;
    private final ElementoPlanoRepository elementoRepository;
    private final MesaRepository mesaRepository;
    private final ReglasDelLocal reglas;
    private final TransactionTemplate transaccion;

    public PlanoService(ZonaRepository zonaRepository, ElementoPlanoRepository elementoRepository,
                        MesaRepository mesaRepository, ReglasDelLocal reglas, PlatformTransactionManager transacciones) {
        this.zonaRepository = zonaRepository;
        this.elementoRepository = elementoRepository;
        this.mesaRepository = mesaRepository;
        this.reglas = reglas;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    /** El plano para dibujarlo. */
    public Plano leer() {
        comprobarActivo();
        return transaccion.execute(estado -> plano());
    }

    /**
     * Guarda el plano entero: las zonas que no vienen se borran (sus mesas quedan sin colocar), los
     * elementos se sustituyen y cada mesa que viene se coloca donde dice. Las mesas que no vienen no se
     * tocan. Nada se guarda si algo no vale.
     *
     * @throws IllegalArgumentException con el motivo, si algo no vale
     * @throws PlanoCambiadoException   si la version no es la de ahora
     */
    public Plano guardar(Plano nuevo) {
        comprobarActivo();
        if (nuevo == null) {
            throw new IllegalArgumentException("Falta el plano.");
        }
        GUARDANDO.lock();
        try {
            return transaccion.execute(estado -> {
                if (!Objects.equals(nuevo.version(), plano().version())) {
                    throw new PlanoCambiadoException();
                }
                return guardarComprobado(nuevo);
            });
        } finally {
            GUARDANDO.unlock();
        }
    }

    // ---------- Guardar ----------

    private Plano guardarComprobado(Plano nuevo) {
        List<ZonaPlano> zonas = nuevo.zonas() == null ? List.of() : nuevo.zonas();
        List<ElementoDelPlano> elementos = nuevo.elementos() == null ? List.of() : nuevo.elementos();
        List<MesaDelPlano> mesas = nuevo.mesas() == null ? List.of() : nuevo.mesas();

        Map<String, ZonaPlano> porClave = comprobarZonas(zonas);
        comprobarElementos(elementos, porClave);
        Map<Long, Mesa> guardadas = new HashMap<>();
        for (Mesa mesa : mesaRepository.findAll()) {
            guardadas.put(mesa.getId(), mesa);
        }
        comprobarMesas(mesas, porClave, guardadas);

        quitarLoQueNoSigue(zonas, guardadas);
        Map<String, Zona> zonaDeClave = guardarZonas(zonas);
        guardarElementos(elementos, zonaDeClave);

        // Las de antes, donde digan; los numeros que cambian se sueltan antes (la 3 pasa a ser la 4 y la
        // 4 la 3 sin chocar con el indice unico)
        soltarNumeros(mesas, guardadas);
        int colocadas = colocarGuardadas(mesas, guardadas, zonaDeClave);
        List<Mesa> nuevas = crearNuevas(mesas, zonaDeClave);
        colocadas += (int) nuevas.stream().filter(mesa -> mesa.getZona() != null).count();

        String resumen = cuantos(zonas.size(), "zona", "zonas") + ", "
                + cuantos(colocadas, "mesa colocada", "mesas colocadas") + ", "
                + cuantos(elementos.size(), "elemento", "elementos");
        if (!nuevas.isEmpty()) {
            resumen += " y " + cuantos(nuevas.size(), "mesa nueva", "mesas nuevas");
        }
        Auditoria.detalle(resumen + ".");
        return plano();
    }

    /**
     * Primero se quita lo que no sigue: los elementos (se vuelven a crear), las mesas de las zonas que
     * se borran (quedan sin colocar) y esas zonas.
     */
    private void quitarLoQueNoSigue(List<ZonaPlano> zonas, Map<Long, Mesa> guardadas) {
        Set<Long> siguen = new HashSet<>();
        zonas.stream().map(ZonaPlano::id).filter(Objects::nonNull).forEach(siguen::add);
        elementoRepository.deleteAllInBatch();
        for (Mesa mesa : guardadas.values()) {
            if (mesa.getZona() != null && !siguen.contains(mesa.getZona().getId())) {
                mesa.setZona(null);
                mesaRepository.save(mesa);
            }
        }
        mesaRepository.flush();
        List<Zona> antes = zonaRepository.findAll();
        zonaRepository.deleteAll(antes.stream().filter(z -> !siguen.contains(z.getId())).toList());
        soltarNombres(zonas, antes);
    }

    /** Los nombres que cambian se sueltan antes, por si dos zonas se los cambian entre si. */
    private void soltarNombres(List<ZonaPlano> zonas, List<Zona> antes) {
        Map<Long, String> nombreNuevo = new HashMap<>();
        zonas.stream().filter(z -> z.id() != null).forEach(z -> nombreNuevo.put(z.id(), limpio(z.nombre())));
        boolean soltados = false;
        for (Zona zona : antes) {
            String nombre = nombreNuevo.get(zona.getId());
            if (nombre != null && !nombre.equals(zona.getNombre())) {
                zona.setNombre("~" + zona.getId());
                zonaRepository.save(zona);
                soltados = true;
            }
        }
        if (soltados) {
            zonaRepository.flush();
        }
    }

    /** Las zonas que siguen se actualizan y las nuevas se crean, en el orden en que vienen. */
    private Map<String, Zona> guardarZonas(List<ZonaPlano> zonas) {
        Map<String, Zona> zonaDeClave = new HashMap<>();
        int orden = 0;
        for (ZonaPlano z : zonas) {
            Zona zona = z.id() != null ? zonaRepository.findById(z.id()).orElseThrow() : new Zona();
            zona.setNombre(limpio(z.nombre()));
            zona.setOrden(orden++);
            zona.setAncho(z.ancho());
            zona.setAlto(z.alto());
            zona.setTipo(z.tipo() == null ? TipoZona.INTERIOR : z.tipo());
            zonaDeClave.put(clave(z), zonaRepository.saveAndFlush(zona));
        }
        return zonaDeClave;
    }

    private void guardarElementos(List<ElementoDelPlano> elementos, Map<String, Zona> zonaDeClave) {
        for (ElementoDelPlano e : elementos) {
            ElementoPlano elemento = new ElementoPlano();
            elemento.setZona(zonaDeClave.get(e.zona()));
            elemento.setTipo(e.tipo());
            elemento.setX(e.x());
            elemento.setY(e.y());
            elemento.setAncho(e.ancho());
            elemento.setAlto(e.alto());
            elemento.setGiro(e.giro());
            elementoRepository.save(elemento);
        }
    }

    /** Coloca las mesas que ya estaban guardadas; devuelve cuantas quedan en una zona. */
    private int colocarGuardadas(List<MesaDelPlano> mesas, Map<Long, Mesa> guardadas, Map<String, Zona> zonaDeClave) {
        int colocadas = 0;
        for (MesaDelPlano m : mesas) {
            if (m.id() != null) {
                Mesa mesa = guardadas.get(m.id());
                if (m.numero() != null) {
                    mesa.setNumero(m.numero());
                }
                colocar(mesa, m, zonaDeClave);
                colocadas += mesa.getZona() != null ? 1 : 0;
                mesaRepository.save(mesa);
            }
        }
        mesaRepository.flush();
        return colocadas;
    }

    /** Las nuevas, con su codigo, su token de QR y, si no lo traen, el siguiente numero libre. */
    private List<Mesa> crearNuevas(List<MesaDelPlano> mesas, Map<String, Zona> zonaDeClave) {
        int siguiente = Math.max(mesaRepository.numeroMasAlto(), mesas.stream().map(MesaDelPlano::numero)
                .filter(Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0)) + 1;
        List<Mesa> nuevas = new ArrayList<>();
        for (MesaDelPlano m : mesas) {
            if (m.id() == null) {
                Mesa mesa = new Mesa();
                mesa.setEstado(EstadoMesa.DISPONIBLE);
                mesa.setTokenQr(TokenMesa.nuevo());
                mesa.setNumero(m.numero() != null ? m.numero() : siguiente++);
                mesa.setCodigoqr(codigoLibre(mesa.getNumero()));
                colocar(mesa, m, zonaDeClave);
                mesaRepository.saveAndFlush(mesa);
                nuevas.add(mesa);
            }
        }
        return nuevas;
    }

    /** «1 zona», «3 zonas». */
    private static String cuantos(int n, String uno, String varios) {
        return n + " " + (n == 1 ? uno : varios);
    }

    /** Las mesas guardadas que cambian de numero se quedan antes sin el. */
    private void soltarNumeros(List<MesaDelPlano> mesas, Map<Long, Mesa> guardadas) {
        boolean alguna = false;
        for (MesaDelPlano m : mesas) {
            Mesa mesa = m.id() == null ? null : guardadas.get(m.id());
            if (mesa != null && m.numero() != null && !m.numero().equals(mesa.getNumero())) {
                mesa.setNumero(null);
                mesaRepository.save(mesa);
                alguna = true;
            }
        }
        if (alguna) {
            mesaRepository.flush();
        }
    }

    /** Pone la mesa donde dice el plano: en su zona (o sin colocar), con su tamaño, forma, giro y plazas. */
    private static void colocar(Mesa mesa, MesaDelPlano m, Map<String, Zona> zonaDeClave) {
        mesa.setZona(m.zona() == null ? null : zonaDeClave.get(m.zona()));
        mesa.setPlanoX(valor(m.x(), 0));
        mesa.setPlanoY(valor(m.y(), 0));
        mesa.setPlanoAncho(valor(m.ancho(), 2));
        mesa.setPlanoAlto(valor(m.alto(), 2));
        mesa.setForma(m.forma() == null ? FormaMesa.CUADRADA : m.forma());
        mesa.setGiro(valor(m.giro(), 0));
        mesa.setPlazas(valor(m.plazas(), 4));
    }

    // ---------- Comprobaciones ----------

    /** Donde esta algo en su zona: posicion, tamaño y giro, tal como llegan (pueden faltar). */
    private record Sitio(Integer x, Integer y, Integer ancho, Integer alto, Integer giro) {
    }

    private Map<String, ZonaPlano> comprobarZonas(List<ZonaPlano> zonas) {
        if (zonas.size() > MAX_ZONAS) {
            throw new IllegalArgumentException("Como mucho " + MAX_ZONAS + " zonas.");
        }
        Map<String, ZonaPlano> porClave = new LinkedHashMap<>();
        Set<String> nombres = new HashSet<>();
        Set<Long> ids = new HashSet<>();
        for (ZonaPlano z : zonas) {
            comprobarZona(z, nombres, ids);
            String clave = clave(z);
            if (clave == null || porClave.putIfAbsent(clave, z) != null) {
                throw new IllegalArgumentException("Cada zona necesita una clave distinta.");
            }
        }
        return porClave;
    }

    /** Su nombre (sin repetir), sus medidas y, si ya estaba guardada, que siga existiendo. */
    private void comprobarZona(ZonaPlano z, Set<String> nombres, Set<Long> ids) {
        String nombre = limpio(z.nombre());
        if (nombre.isEmpty() || nombre.length() > MAX_NOMBRE_ZONA) {
            throw new IllegalArgumentException("Cada zona necesita un nombre de hasta " + MAX_NOMBRE_ZONA + " caracteres.");
        }
        if (!nombres.add(nombre.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Hay dos zonas que se llaman «" + nombre + "».");
        }
        if (z.ancho() == null || z.ancho() < ANCHO_MINIMO || z.ancho() > ANCHO_MAXIMO
                || z.alto() == null || z.alto() < ALTO_MINIMO || z.alto() > ALTO_MAXIMO) {
            throw new IllegalArgumentException("La zona «" + nombre + "» tiene que medir de " + ANCHO_MINIMO + " a "
                    + ANCHO_MAXIMO + " casillas de ancho y de " + ALTO_MINIMO + " a " + ALTO_MAXIMO + " de alto.");
        }
        if (z.id() != null && (!ids.add(z.id()) || !zonaRepository.existsById(z.id()))) {
            throw new IllegalArgumentException("La zona «" + nombre + "» ya no existe: recarga el plano.");
        }
    }

    private void comprobarElementos(List<ElementoDelPlano> elementos, Map<String, ZonaPlano> zonas) {
        if (elementos.size() > MAX_ELEMENTOS) {
            throw new IllegalArgumentException("Como mucho " + MAX_ELEMENTOS + " elementos en el plano.");
        }
        for (ElementoDelPlano e : elementos) {
            ZonaPlano zona = e.zona() == null ? null : zonas.get(e.zona());
            if (zona == null) {
                throw new IllegalArgumentException("Cada elemento tiene que estar en una de las zonas.");
            }
            if (e.tipo() == null) {
                throw new IllegalArgumentException("Cada elemento tiene que ser barra, puerta, pared o columna.");
            }
            String que = nombreDe(e.tipo()) + " de «" + limpio(zona.nombre()) + "»";
            comprobarSitio(que, zona, new Sitio(e.x(), e.y(), e.ancho(), e.alto(), e.giro()),
                    Math.max(zona.ancho(), zona.alto()));
        }
    }

    private void comprobarMesas(List<MesaDelPlano> mesas, Map<String, ZonaPlano> zonas, Map<Long, Mesa> guardadas) {
        Set<Long> ids = new HashSet<>();
        Map<Integer, Long> numeros = numerosDeLasQueNoVienen(mesas, guardadas);
        int nuevas = 0;
        Map<String, List<int[]>> ocupado = new HashMap<>();
        for (MesaDelPlano m : mesas) {
            if (m.id() == null) {
                nuevas++;
            } else if (!guardadas.containsKey(m.id()) || !ids.add(m.id())) {
                throw new IllegalArgumentException("Una de las mesas ya no existe: recarga el plano.");
            }
            Integer numero = numeroDe(m, guardadas);
            String nombre = numero != null ? "La mesa " + numero : "Una mesa nueva";
            if (numero != null) {
                comprobarNumero(numero, m.id(), numeros);
            }
            if (m.plazas() != null && (m.plazas() < 1 || m.plazas() > MAX_PLAZAS)) {
                throw new IllegalArgumentException(nombre + " tiene que tener de 1 a " + MAX_PLAZAS + " plazas.");
            }
            if (m.zona() != null) {
                comprobarMesaEnSuZona(m, nombre, numero, zonas, ocupado);
            }
        }
        if (nuevas > MAX_MESAS_NUEVAS) {
            throw new IllegalArgumentException("Como mucho " + MAX_MESAS_NUEVAS + " mesas nuevas de una vez.");
        }
    }

    /** Los numeros de las mesas que no vienen siguen siendo suyos. */
    private static Map<Integer, Long> numerosDeLasQueNoVienen(List<MesaDelPlano> mesas, Map<Long, Mesa> guardadas) {
        Set<Long> vienen = new HashSet<>();
        for (MesaDelPlano m : mesas) {
            if (m.id() != null) {
                vienen.add(m.id());
            }
        }
        Map<Integer, Long> numeros = new HashMap<>();
        for (Mesa mesa : guardadas.values()) {
            if (!vienen.contains(mesa.getId()) && mesa.getNumero() != null) {
                numeros.put(mesa.getNumero(), mesa.getId());
            }
        }
        return numeros;
    }

    /** El numero que trae o, si no trae, el que ya tenia; null en una mesa nueva sin numero. */
    private static Integer numeroDe(MesaDelPlano m, Map<Long, Mesa> guardadas) {
        if (m.numero() != null) {
            return m.numero();
        }
        return m.id() != null ? guardadas.get(m.id()).getNumero() : null;
    }

    private static void comprobarNumero(int numero, Long id, Map<Integer, Long> numeros) {
        if (numero < 1 || numero > MesaServiceImpl.NUMERO_MAXIMO) {
            throw new IllegalArgumentException("El número de la mesa tiene que ir del 1 al "
                    + MesaServiceImpl.NUMERO_MAXIMO + ".");
        }
        if (numeros.putIfAbsent(numero, id == null ? -1L : id) != null) {
            throw new IllegalArgumentException("Hay dos mesas con el número " + numero + ".");
        }
    }

    /** Que su zona exista, que quepa en ella y que no se monte sobre otra mesa de la misma zona. */
    private static void comprobarMesaEnSuZona(MesaDelPlano m, String nombre, Integer numero,
                                              Map<String, ZonaPlano> zonas, Map<String, List<int[]>> ocupado) {
        ZonaPlano zona = zonas.get(m.zona());
        if (zona == null) {
            throw new IllegalArgumentException(nombre + " está en una zona que no existe.");
        }
        comprobarSitio(nombre, zona, new Sitio(m.x(), m.y(), m.ancho(), m.alto(), m.giro()), LADO_MESA_MAXIMO);
        int[] hueco = hueco(m.x(), m.y(), m.ancho(), m.alto(), m.giro());
        List<int[]> ocupadoEnLaZona = ocupado.computeIfAbsent(m.zona(), z -> new ArrayList<>());
        for (int[] otro : ocupadoEnLaZona) {
            if (seTocan(hueco, otro)) {
                throw new IllegalArgumentException(nombre + " se monta sobre la mesa " + otro[4]
                        + " en «" + limpio(zona.nombre()) + "».");
            }
        }
        ocupadoEnLaZona.add(new int[]{hueco[0], hueco[1], hueco[2], hueco[3], numero == null ? 0 : numero});
    }

    /** Que algo quepa en su zona: dentro de la cuadricula, con lados de 1 a {@code ladoMaximo} y giro 0 o 90. */
    private static void comprobarSitio(String que, ZonaPlano zona, Sitio sitio, int ladoMaximo) {
        Integer x = sitio.x();
        Integer y = sitio.y();
        Integer ancho = sitio.ancho();
        Integer alto = sitio.alto();
        Integer giro = sitio.giro();
        if (x == null || y == null || ancho == null || alto == null || giro == null) {
            throw new IllegalArgumentException(que + ": faltan la posición, el tamaño o el giro.");
        }
        if (giro != 0 && giro != 90) {
            throw new IllegalArgumentException(que + ": el giro solo puede ser 0 o 90 grados.");
        }
        if (ancho < 1 || alto < 1 || ancho > ladoMaximo || alto > ladoMaximo) {
            throw new IllegalArgumentException(que + ": cada lado tiene que medir de 1 a " + ladoMaximo + " casillas.");
        }
        int[] hueco = hueco(x, y, ancho, alto, giro);
        if (x < 0 || y < 0 || hueco[2] > zona.ancho() || hueco[3] > zona.alto()) {
            throw new IllegalArgumentException(que + " se sale de la zona.");
        }
    }

    /** {x1, y1, x2, y2}: lo que ocupa en la cuadricula, ya girado (x2 e y2 no incluidas). */
    private static int[] hueco(int x, int y, int ancho, int alto, int giro) {
        int w = giro == 90 ? alto : ancho;
        int h = giro == 90 ? ancho : alto;
        return new int[]{x, y, x + w, y + h};
    }

    private static boolean seTocan(int[] a, int[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }

    // ---------- Leer ----------

    private Plano plano() {
        List<Zona> zonas = zonaRepository.findAllByOrderByOrdenAscIdAsc();
        List<ElementoPlano> elementos = elementoRepository.findAllByOrderByIdAsc();
        List<Mesa> mesas = new ArrayList<>(mesaRepository.findAll());
        mesas.sort(Comparator.comparing((Mesa m) -> m.getNumero() == null ? Integer.MAX_VALUE : m.getNumero())
                .thenComparing(Mesa::getId));

        List<ZonaPlano> zonasPlano = zonas.stream().map(z -> new ZonaPlano(z.getId(), String.valueOf(z.getId()),
                z.getNombre(), z.getOrden(), z.getAncho(), z.getAlto(), z.getTipo())).toList();
        List<ElementoDelPlano> elementosPlano = elementos.stream().map(e -> new ElementoDelPlano(e.getId(),
                String.valueOf(e.getZona().getId()), e.getTipo(), e.getX(), e.getY(), e.getAncho(), e.getAlto(),
                e.getGiro())).toList();
        List<MesaDelPlano> mesasPlano = mesas.stream().map(m -> new MesaDelPlano(m.getId(), m.getNumero(),
                m.getCodigoqr(), m.getZona() == null ? null : String.valueOf(m.getZona().getId()), m.getPlanoX(),
                m.getPlanoY(), m.getPlanoAncho(), m.getPlanoAlto(), m.getForma(), m.getGiro(), m.getPlazas())).toList();
        return new Plano(huella(zonasPlano, elementosPlano, mesasPlano), zonasPlano, elementosPlano, mesasPlano);
    }

    /** Huella del plano: cambia con cualquier cambio de sus zonas, sus elementos o sus mesas. */
    static String huella(List<ZonaPlano> zonas, List<ElementoDelPlano> elementos, List<MesaDelPlano> mesas) {
        StringBuilder texto = new StringBuilder();
        zonas.forEach(z -> texto.append("z|").append(z.id()).append('|').append(z.nombre()).append('|')
                .append(z.orden()).append('|').append(z.ancho()).append('|').append(z.alto()).append('|').append(z.tipo())
                .append('\n'));
        elementos.forEach(e -> texto.append("e|").append(e.id()).append('|').append(e.zona()).append('|')
                .append(e.tipo()).append('|').append(e.x()).append('|').append(e.y()).append('|').append(e.ancho())
                .append('|').append(e.alto()).append('|').append(e.giro()).append('\n'));
        mesas.forEach(m -> texto.append("m|").append(m.id()).append('|').append(m.numero()).append('|')
                .append(m.zona()).append('|').append(m.x()).append('|').append(m.y()).append('|').append(m.ancho())
                .append('|').append(m.alto()).append('|').append(m.forma()).append('|').append(m.giro()).append('|')
                .append(m.plazas()).append('\n'));
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(texto.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    // ---------- Auxiliares ----------

    private void comprobarActivo() {
        if (!reglas.activa(Funcion.MAPA_MESAS)) {
            throw new IllegalStateException(Funcion.MAPA_MESAS.desactivada());
        }
    }

    /** Un codigo de QR que no tenga otra mesa: «M7», o «M7-2» si ya estuviera. */
    private String codigoLibre(int numero) {
        String base = "M" + numero;
        String codigo = base;
        for (int i = 2; mesaRepository.existsByCodigoqr(codigo); i++) {
            codigo = base + "-" + i;
        }
        return codigo;
    }

    private static String clave(ZonaPlano zona) {
        if (zona.clave() != null && !zona.clave().isBlank()) {
            return zona.clave();
        }
        return zona.id() == null ? null : String.valueOf(zona.id());
    }

    private static String limpio(String texto) {
        return texto == null ? "" : texto.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
    }

    private static int valor(Integer valor, int porDefecto) {
        return valor == null ? porDefecto : valor;
    }

    private static String nombreDe(TipoElementoPlano tipo) {
        return switch (tipo) {
            case BARRA -> "La barra";
            case PUERTA -> "La puerta";
            case PARED -> "La pared";
            case COLUMNA -> "La columna";
        };
    }
}
