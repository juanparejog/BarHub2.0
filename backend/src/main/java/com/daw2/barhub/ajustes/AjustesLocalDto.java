package com.daw2.barhub.ajustes;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Ajustes del local tal como los ve y los envia el frontend. Son datos publicos (salen en la web del
 * bar), asi que el mismo objeto sirve para leerlos y para guardarlos. Al guardar se envian completos.
 */
public record AjustesLocalDto(
        String nombre,
        String presentacionEs,
        String presentacionPt,
        String presentacionEn,
        String horarioEs,
        String horarioPt,
        String horarioEn,
        String direccion,
        String enlaceMaps,
        String telefono,
        String correo,
        String instagram,
        String facebook,
        String tiktok,
        String x,
        Boolean carrusel,
        Boolean pedidoEnMesa,
        Boolean pedidoRecoger,
        Boolean pedidoDomicilio,
        Boolean pagoEfectivo,
        Boolean cajaActiva,
        Boolean pantallaCocina,
        Boolean cuentasCliente,
        String colorPrincipal,
        String colorAcento,
        String titular,
        String nif,
        String logo,
        String fotoCarrusel1,
        String fotoCarrusel2,
        String fotoCarrusel3,
        String fotoInterior,
        BigDecimal domicilioMinimo,
        Boolean domicilioExigeComida,
        Integer cancelacionClienteMinutos,
        Boolean cuentaPorComensal,
        Boolean stockProductos,
        Boolean ingredientesProveedores,
        List<List<FranjaHoraria>> horarioPedidos,
        Integer cierreAntesMinutos,
        Integer minutosMesa,
        Integer minutosRecoger,
        Integer minutosDomicilio,
        List<String> codigosPostales,
        Boolean mapaMesas,
        Boolean facturas) {

    static final int MAX_NOMBRE = 80;
    static final int MAX_PRESENTACION = 400;
    static final int MAX_HORARIO = 120;
    static final int MAX_DIRECCION = 160;
    static final int MAX_ENLACE = 300;
    static final int MAX_CORREO = 120;
    static final int MAX_TITULAR = 120;
    static final int MAX_IMAGEN = 120;
    /** Tope del pedido minimo a domicilio, para que un error al escribirlo no deje al local sin pedidos. */
    static final BigDecimal MAX_MINIMO_DOMICILIO = new BigDecimal("500");
    /** Minutos que tiene el cliente para cancelar si el local no dice otra cosa, y el maximo. */
    static final int CANCELACION_POR_DEFECTO = 2;
    static final int MAX_CANCELACION = 10;
    /** Lo que ocupa como mucho el horario de pedidos guardado (siete dias con dos franjas). */
    static final int MAX_HORARIO_PEDIDOS = 200;
    /** Minutos antes del cierre en los que ya no se pide para recoger ni a domicilio, como mucho. */
    static final int MAX_CIERRE_ANTES = 120;
    /** Minutos que se tarda de normal, si el local no dice otra cosa, y el maximo. */
    static final int MINUTOS_RECOGER = 20;
    static final int MINUTOS_DOMICILIO = 40;
    static final int MAX_MINUTOS = 180;
    /** Codigos postales de la zona de reparto, como mucho, y lo que ocupan guardados. */
    static final int MAX_CODIGOS = 100;
    static final int MAX_TEXTO_CODIGOS = 700;

    private static final Pattern PATRON_TELEFONO = Pattern.compile("^\\+?[0-9 ]{9,19}$");
    // Cuantificadores posesivos: sin vuelta atras, el tiempo no crece de mas con textos largos
    private static final Pattern PATRON_CORREO = Pattern.compile("^[^@\\s]++@[^@\\s.]++(?:\\.[^@\\s.]++)++$");
    private static final Pattern PATRON_COLOR = Pattern.compile("^#[0-9a-f]{6}$");
    private static final Pattern PATRON_NIF = Pattern.compile("^[A-Z0-9]{9}$");
    /** Un codigo postal de España: cinco cifras. */
    public static final Pattern PATRON_CODIGO_POSTAL = Pattern.compile("^\\d{5}$");

    private static final Set<String> HOSTS_MAPS = Set.of(
            "maps.app.goo.gl", "goo.gl", "maps.google.com", "maps.google.es",
            "google.com", "www.google.com", "google.es", "www.google.es");

    public static AjustesLocalDto from(AjustesLocal a) {
        return new AjustesLocalDto(a.getNombre(),
                a.getPresentacionEs(), a.getPresentacionPt(), a.getPresentacionEn(),
                a.getHorarioEs(), a.getHorarioPt(), a.getHorarioEn(),
                a.getDireccion(), a.getEnlaceMaps(), a.getTelefono(), a.getCorreo(),
                a.getInstagram(), a.getFacebook(), a.getTiktok(), a.getX(),
                a.isCarrusel(), a.isPedidoEnMesa(), a.isPedidoRecoger(), a.isPedidoDomicilio(),
                a.isPagoEfectivo(), a.isCajaActiva(), a.isPantallaCocina(), a.isCuentasCliente(),
                a.getColorPrincipal(), a.getColorAcento(), a.getTitular(), a.getNif(),
                a.getLogo(), a.getFotoCarrusel1(), a.getFotoCarrusel2(), a.getFotoCarrusel3(), a.getFotoInterior(),
                a.getDomicilioMinimo(), a.isDomicilioExigeComida(), a.getCancelacionClienteMinutos(),
                a.isCuentaPorComensal(), a.isStockProductos(),
                a.isIngredientesProveedores(), horarioDe(a.getHorarioPedidos()), a.getCierreAntesMinutos(),
                a.getMinutosMesa(), a.getMinutosRecoger(), a.getMinutosDomicilio(), codigosDe(a.getCodigosPostales()),
                a.isMapaMesas(), a.isFacturas());
    }

    private static List<List<FranjaHoraria>> horarioDe(String texto) {
        HorarioPedidos horario = HorarioPedidos.leer(texto);
        return horario == null ? null : horario.dias();
    }

    private static List<String> codigosDe(String texto) {
        return texto == null || texto.isBlank() ? List.of() : List.of(texto.split(","));
    }

    /** Copia con las imagenes de otros ajustes: las imagenes no se cambian al guardar el resto. */
    public AjustesLocalDto conImagenesDe(AjustesLocalDto otros) {
        return new AjustesLocalDto(nombre, presentacionEs, presentacionPt, presentacionEn, horarioEs, horarioPt,
                horarioEn, direccion, enlaceMaps, telefono, correo, instagram, facebook, tiktok, x, carrusel,
                pedidoEnMesa, pedidoRecoger, pedidoDomicilio, pagoEfectivo, cajaActiva, pantallaCocina,
                cuentasCliente, colorPrincipal, colorAcento, titular, nif,
                otros.logo(), otros.fotoCarrusel1(), otros.fotoCarrusel2(), otros.fotoCarrusel3(), otros.fotoInterior(),
                domicilioMinimo, domicilioExigeComida, cancelacionClienteMinutos, cuentaPorComensal, stockProductos,
                ingredientesProveedores, horarioPedidos, cierreAntesMinutos, minutosMesa, minutosRecoger,
                minutosDomicilio, codigosPostales, mapaMesas, facturas);
    }

    /**
     * Quita espacios sobrantes, deja en null los campos vacios y pone el NIF y los colores en su forma. Un
     * pedido minimo de 0 es no tener minimo, y la casilla de la comida, si no llega, es no (como estaba antes).
     */
    public AjustesLocalDto normalizado() {
        return new AjustesLocalDto(texto(nombre),
                texto(presentacionEs), texto(presentacionPt), texto(presentacionEn),
                texto(horarioEs), texto(horarioPt), texto(horarioEn),
                texto(direccion), texto(enlaceMaps),
                telefono == null ? null : texto(telefono.replaceAll("\\s+", " ")),
                texto(correo),
                texto(instagram), texto(facebook), texto(tiktok), texto(x),
                carrusel, pedidoEnMesa, pedidoRecoger, pedidoDomicilio,
                pagoEfectivo, cajaActiva, pantallaCocina, cuentasCliente,
                minusculas(colorPrincipal), minusculas(colorAcento),
                texto(titular),
                nif == null ? null : texto(nif.replaceAll("[\\s.-]", "").toUpperCase(Locale.ROOT)),
                logo, fotoCarrusel1, fotoCarrusel2, fotoCarrusel3, fotoInterior,
                importe(domicilioMinimo), Boolean.TRUE.equals(domicilioExigeComida),
                cancelacionClienteMinutos == null ? CANCELACION_POR_DEFECTO : cancelacionClienteMinutos,
                // Si no llega: encendida si el local acepta pedidos en mesa, que es lo que necesita
                cuentaPorComensal == null ? Boolean.TRUE.equals(pedidoEnMesa) : cuentaPorComensal,
                // Si no llega, apagada: como estaba antes de existir
                Boolean.TRUE.equals(stockProductos),
                // Tambien apagada si no llega
                Boolean.TRUE.equals(ingredientesProveedores),
                // Sin horario, se pide siempre; sin tiempos, los de serie
                horarioPedidos == null ? null : HorarioPedidos.normalizado(horarioPedidos),
                cierreAntesMinutos == null ? 0 : cierreAntesMinutos,
                minutosMesa == null ? 0 : minutosMesa,
                minutosRecoger == null ? MINUTOS_RECOGER : minutosRecoger,
                minutosDomicilio == null ? MINUTOS_DOMICILIO : minutosDomicilio,
                codigos(codigosPostales),
                // Apagado si no llega: el plano hay que dibujarlo antes
                Boolean.TRUE.equals(mapaMesas),
                // Tambien apagadas si no llegan: piden el titular y el NIF
                Boolean.TRUE.equals(facturas));
    }

    /** Sin espacios ni repetidos y en orden; vacia si no hay ninguno (se reparte a cualquiera). */
    private static List<String> codigos(List<String> codigos) {
        if (codigos == null) {
            return List.of();
        }
        return codigos.stream().filter(c -> c != null && !c.isBlank()).map(c -> c.replaceAll("\\s+", ""))
                .distinct().sorted().toList();
    }

    /** Lo que no se puede guardar, en frases para el administrador. Vacia si se puede guardar. Sobre el normalizado. */
    public List<String> errores() {
        List<String> errores = new ArrayList<>();
        obligatorio(errores, nombre, "El nombre del local", MAX_NOMBRE);
        obligatorio(errores, presentacionEs, "La presentación en español", MAX_PRESENTACION);
        opcional(errores, presentacionPt, "La presentación en portugués", MAX_PRESENTACION);
        opcional(errores, presentacionEn, "La presentación en inglés", MAX_PRESENTACION);
        obligatorio(errores, horarioEs, "El horario en español", MAX_HORARIO);
        opcional(errores, horarioPt, "El horario en portugués", MAX_HORARIO);
        opcional(errores, horarioEn, "El horario en inglés", MAX_HORARIO);
        obligatorio(errores, direccion, "La dirección", MAX_DIRECCION);
        if (opcional(errores, enlaceMaps, "El enlace de Google Maps", MAX_ENLACE) && !esDeMaps(enlaceMaps)) {
            errores.add("El enlace de Google Maps tiene que ser un enlace https de Google Maps.");
        }
        if (telefono != null && !PATRON_TELEFONO.matcher(telefono).matches()) {
            errores.add("El teléfono solo puede tener números, espacios y un + delante (de 9 a 15 cifras).");
        }
        if (opcional(errores, correo, "El correo", MAX_CORREO) && !PATRON_CORREO.matcher(correo).matches()) {
            errores.add("El correo no es válido.");
        }
        red(errores, instagram, "Instagram", "instagram.com");
        red(errores, facebook, "Facebook", "facebook.com", "fb.com");
        red(errores, tiktok, "TikTok", "tiktok.com");
        red(errores, x, "X", "x.com", "twitter.com");

        casillas(errores);
        funciones(errores);
        minimoYCancelacion(errores);
        errores.addAll(HorarioPedidos.errores(horarioPedidos));
        pedidos(errores);
        colores(errores);
        opcional(errores, titular, "El titular", MAX_TITULAR);
        if (nif != null && !PATRON_NIF.matcher(nif).matches()) {
            errores.add("El NIF o CIF tiene que tener 9 letras o números.");
        }
        facturas(errores);
        return errores;
    }

    /** Las casillas de funciones tienen que venir todas y con al menos una forma de pedir. */
    private void casillas(List<String> errores) {
        List<String> faltan = new ArrayList<>();
        Map<String, Boolean> valores = new LinkedHashMap<>();
        valores.put("carrusel", carrusel);
        valores.put("pedido en mesa", pedidoEnMesa);
        valores.put("pedido para recoger", pedidoRecoger);
        valores.put("pedido a domicilio", pedidoDomicilio);
        valores.put("pago en efectivo", pagoEfectivo);
        valores.put("caja", cajaActiva);
        valores.put("pantalla de cocina", pantallaCocina);
        valores.put("cuentas de cliente", cuentasCliente);
        valores.forEach((nombreCasilla, valor) -> {
            if (valor == null) {
                faltan.add(nombreCasilla);
            }
        });
        if (!faltan.isEmpty()) {
            errores.add("Faltan opciones por indicar: " + String.join(", ", faltan) + ".");
        } else if (!Boolean.TRUE.equals(pedidoEnMesa) && !Boolean.TRUE.equals(pedidoRecoger)
                && !Boolean.TRUE.equals(pedidoDomicilio)) {
            errores.add("Tiene que haber al menos una forma de pedir: en mesa, para recoger o a domicilio.");
        }
    }

    /** Una funcion encendida sin lo que necesita (la cuenta por comensal sin pedidos en mesa). */
    private void funciones(List<String> errores) {
        for (Funcion funcion : Funcion.values()) {
            String falta = funcion.faltaRequisito(this);
            if (falta != null) {
                errores.add(falta);
            }
        }
    }

    /**
     * Las facturas salen a nombre del titular y con su NIF, que la AEAT comprueba: sin ellos, o con un NIF
     * cuya letra o digito de control no cuadra, no se encienden.
     */
    private void facturas(List<String> errores) {
        if (!Boolean.TRUE.equals(facturas)) {
            return;
        }
        if (titular == null || nif == null) {
            errores.add("Para hacer facturas hacen falta el titular y el NIF del local.");
        } else if (PATRON_NIF.matcher(nif).matches() && !Nif.valido(nif)) {
            errores.add("El NIF o CIF no es válido: revisa la letra o el dígito de control.");
        }
    }

    /** El pedido minimo a domicilio y el tiempo que tiene el cliente para cancelar. */
    private void minimoYCancelacion(List<String> errores) {
        if (domicilioMinimo != null && (domicilioMinimo.signum() < 0 || domicilioMinimo.compareTo(MAX_MINIMO_DOMICILIO) > 0
                || domicilioMinimo.scale() > 2)) {
            errores.add("El pedido mínimo a domicilio tiene que estar entre 0 y " + MAX_MINIMO_DOMICILIO
                    + " €, con dos decimales como mucho.");
        }
        if (cancelacionClienteMinutos != null
                && (cancelacionClienteMinutos < 0 || cancelacionClienteMinutos > MAX_CANCELACION)) {
            errores.add("El tiempo para que el cliente cancele tiene que ser de 0 a " + MAX_CANCELACION + " minutos.");
        }
    }

    /** Los tiempos estimados, el cierre antes de hora y la zona de reparto. */
    private void pedidos(List<String> errores) {
        if (cierreAntesMinutos != null && (cierreAntesMinutos < 0 || cierreAntesMinutos > MAX_CIERRE_ANTES)) {
            errores.add("Los minutos antes del cierre tienen que ser de 0 a " + MAX_CIERRE_ANTES + ".");
        }
        for (Integer minutos : new Integer[]{minutosMesa, minutosRecoger, minutosDomicilio}) {
            if (minutos != null && (minutos < 0 || minutos > MAX_MINUTOS)) {
                errores.add("El tiempo estimado de cada forma de pedir tiene que ser de 0 a " + MAX_MINUTOS + " minutos.");
                break;
            }
        }
        if (codigosPostales == null) {
            return;
        }
        if (codigosPostales.size() > MAX_CODIGOS) {
            errores.add("La zona de reparto puede tener como mucho " + MAX_CODIGOS + " códigos postales.");
        }
        List<String> malos = codigosPostales.stream().filter(c -> !PATRON_CODIGO_POSTAL.matcher(c).matches()).toList();
        if (!malos.isEmpty()) {
            errores.add("Estos códigos postales no tienen cinco cifras: " + String.join(", ", malos) + ".");
        }
    }

    private void colores(List<String> errores) {
        if (colorPrincipal != null && !PATRON_COLOR.matcher(colorPrincipal).matches()) {
            errores.add("El color principal tiene que ser un código #RRGGBB.");
        }
        if (colorAcento != null && !PATRON_COLOR.matcher(colorAcento).matches()) {
            errores.add("El color de acento tiene que ser un código #RRGGBB.");
        }
    }

    /** Copia los valores (ya validados) en la entidad, salvo las imagenes (ver AjustesLocalService). */
    public void aplicarA(AjustesLocal a) {
        a.setNombre(nombre);
        a.setPresentacionEs(presentacionEs);
        a.setPresentacionPt(presentacionPt);
        a.setPresentacionEn(presentacionEn);
        a.setHorarioEs(horarioEs);
        a.setHorarioPt(horarioPt);
        a.setHorarioEn(horarioEn);
        a.setDireccion(direccion);
        a.setEnlaceMaps(enlaceMaps);
        a.setTelefono(telefono);
        a.setCorreo(correo);
        a.setInstagram(instagram);
        a.setFacebook(facebook);
        a.setTiktok(tiktok);
        a.setX(x);
        a.setCarrusel(carrusel);
        a.setPedidoEnMesa(pedidoEnMesa);
        a.setPedidoRecoger(pedidoRecoger);
        a.setPedidoDomicilio(pedidoDomicilio);
        a.setDomicilioMinimo(domicilioMinimo);
        a.setDomicilioExigeComida(Boolean.TRUE.equals(domicilioExigeComida));
        a.setCancelacionClienteMinutos(cancelacionClienteMinutos == null ? CANCELACION_POR_DEFECTO : cancelacionClienteMinutos);
        a.setCuentaPorComensal(cuentaPorComensal == null || cuentaPorComensal);
        a.setStockProductos(Boolean.TRUE.equals(stockProductos));
        a.setIngredientesProveedores(Boolean.TRUE.equals(ingredientesProveedores));
        HorarioPedidos horario = HorarioPedidos.de(horarioPedidos);
        a.setHorarioPedidos(horario == null ? null : horario.texto());
        a.setCierreAntesMinutos(cierreAntesMinutos == null ? 0 : cierreAntesMinutos);
        a.setMinutosMesa(minutosMesa == null ? 0 : minutosMesa);
        a.setMinutosRecoger(minutosRecoger == null ? MINUTOS_RECOGER : minutosRecoger);
        a.setMinutosDomicilio(minutosDomicilio == null ? MINUTOS_DOMICILIO : minutosDomicilio);
        a.setCodigosPostales(codigosPostales == null || codigosPostales.isEmpty() ? null : String.join(",", codigosPostales));
        a.setMapaMesas(Boolean.TRUE.equals(mapaMesas));
        a.setFacturas(Boolean.TRUE.equals(facturas));
        a.setPagoEfectivo(pagoEfectivo);
        a.setCajaActiva(cajaActiva);
        a.setPantallaCocina(pantallaCocina);
        a.setCuentasCliente(cuentasCliente);
        a.setColorPrincipal(colorPrincipal);
        a.setColorAcento(colorAcento);
        a.setTitular(titular);
        a.setNif(nif);
    }

    // ---------- auxiliares ----------

    private static String texto(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.strip();
        return limpio.isEmpty() ? null : limpio;
    }

    /** 0 es no tener minimo (null); el resto, con sus dos decimales (10 pasa a 10.00). */
    private static BigDecimal importe(BigDecimal valor) {
        if (valor == null || valor.signum() == 0) {
            return null;
        }
        BigDecimal limpio = valor.stripTrailingZeros();
        return limpio.scale() < 2 ? limpio.setScale(2) : limpio;
    }

    private static String minusculas(String valor) {
        String limpio = texto(valor);
        return limpio == null ? null : limpio.toLowerCase(Locale.ROOT);
    }

    private static void obligatorio(List<String> errores, String valor, String campo, int maximo) {
        if (valor == null) {
            errores.add(campo + " es obligatorio.");
        } else if (valor.length() > maximo) {
            errores.add(campo + " no puede pasar de " + maximo + " caracteres.");
        }
    }

    /** true si hay valor y no es demasiado largo (para seguir comprobandolo). */
    private static boolean opcional(List<String> errores, String valor, String campo, int maximo) {
        if (valor == null) {
            return false;
        }
        if (valor.length() > maximo) {
            errores.add(campo + " no puede pasar de " + maximo + " caracteres.");
            return false;
        }
        return true;
    }

    private static void red(List<String> errores, String enlace, String red, String... dominios) {
        if (!opcional(errores, enlace, "El enlace de " + red, MAX_ENLACE)) {
            return;
        }
        String host = hostHttps(enlace);
        boolean valido = false;
        if (host != null) {
            for (String dominio : dominios) {
                if (host.equals(dominio) || host.endsWith("." + dominio)) {
                    valido = true;
                    break;
                }
            }
        }
        if (!valido) {
            errores.add("El enlace de " + red + " tiene que ser un enlace https de " + dominios[0] + ".");
        }
    }

    private static boolean esDeMaps(String enlace) {
        String host = hostHttps(enlace);
        if (host == null || !HOSTS_MAPS.contains(host)) {
            return false;
        }
        String ruta = URI.create(enlace).getPath();
        // En goo.gl y google.com/.es solo valen las rutas de Maps
        return host.startsWith("maps.") || (ruta != null && ruta.startsWith("/maps"));
    }

    /** El host en minusculas si es una URL https sin usuario ni puerto raro; si no, null. */
    private static String hostHttps(String enlace) {
        try {
            URI uri = new URI(enlace);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return null;
            }
            return uri.getHost().toLowerCase(Locale.ROOT);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    /** Nombres de los campos que cambian de un ajuste a otro, para el registro de auditoria. */
    static List<String> cambios(AjustesLocalDto antes, AjustesLocalDto despues) {
        List<String> cambiados = new ArrayList<>();
        var componentes = AjustesLocalDto.class.getRecordComponents();
        for (var componente : componentes) {
            try {
                Object a = componente.getAccessor().invoke(antes);
                Object d = componente.getAccessor().invoke(despues);
                if (a == null ? d != null : !a.equals(d)) {
                    cambiados.add(componente.getName());
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return cambiados;
    }
}
