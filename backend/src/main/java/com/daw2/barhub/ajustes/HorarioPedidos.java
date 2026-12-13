package com.daw2.barhub.ajustes;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Horario en el que se puede pedir: para cada dia de la semana (de lunes a domingo), hasta dos
 * franjas, con la hora de Madrid. Un dia sin franjas no se pide. Se guarda como texto en una columna
 * de los ajustes: «13:00-16:00,20:00-23:30|...|», siete dias separados por «|».
 */
public final class HorarioPedidos {

    public static final int DIAS_SEMANA = 7;
    public static final int MAX_FRANJAS = 2;

    private static final Pattern HORA = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] NOMBRES_DIAS = {"lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"};

    /** Un tramo concreto en el que se puede pedir: de tal dia a tal hora hasta tal otra. */
    private record Tramo(LocalDateTime inicio, LocalDateTime fin) {
    }

    /** Siete listas, de lunes a domingo, con sus franjas ya comprobadas. */
    private final List<List<FranjaHoraria>> dias;

    private HorarioPedidos(List<List<FranjaHoraria>> dias) {
        this.dias = dias;
    }

    /** El horario de unas franjas ya validas (ver {@link #errores}); null si no hay horario. */
    public static HorarioPedidos de(List<List<FranjaHoraria>> dias) {
        return dias == null ? null : new HorarioPedidos(dias.stream().map(List::copyOf).toList());
    }

    /** El horario guardado en la base de datos; null o vacio, sin horario (se pide siempre). */
    public static HorarioPedidos leer(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String[] partes = texto.split("\\|", -1);
        List<List<FranjaHoraria>> dias = new ArrayList<>();
        for (int i = 0; i < DIAS_SEMANA; i++) {
            List<FranjaHoraria> franjas = new ArrayList<>();
            String dia = i < partes.length ? partes[i] : "";
            for (String franja : dia.split(",")) {
                String[] horas = franja.split("-");
                if (horas.length == 2 && HORA.matcher(horas[0]).matches() && HORA.matcher(horas[1]).matches()) {
                    franjas.add(new FranjaHoraria(horas[0], horas[1]));
                }
            }
            dias.add(List.copyOf(franjas));
        }
        return new HorarioPedidos(List.copyOf(dias));
    }

    /** Como se guarda en la base de datos. */
    public String texto() {
        List<String> partes = new ArrayList<>();
        for (List<FranjaHoraria> dia : dias) {
            partes.add(String.join(",", dia.stream().map(f -> f.desde() + "-" + f.hasta()).toList()));
        }
        return String.join("|", partes);
    }

    /** Las franjas de cada dia, de lunes a domingo, para el JSON de los ajustes. */
    public List<List<FranjaHoraria>> dias() {
        return dias;
    }

    /**
     * Quita espacios y las franjas vacias (sin ninguna de sus dos horas). Lo que no tenga forma de
     * horario lo deja como esta, para que {@link #errores} lo diga. Sin horario (null) no se llama.
     */
    public static List<List<FranjaHoraria>> normalizado(List<List<FranjaHoraria>> dias) {
        return dias.stream().map(HorarioPedidos::diaNormalizado).toList();
    }

    private static List<FranjaHoraria> diaNormalizado(List<FranjaHoraria> dia) {
        List<FranjaHoraria> franjas = new ArrayList<>();
        for (FranjaHoraria franja : dia == null ? List.<FranjaHoraria>of() : dia) {
            String desde = franja == null ? "" : sinEspacios(franja.desde());
            String hasta = franja == null ? "" : sinEspacios(franja.hasta());
            if (!desde.isEmpty() || !hasta.isEmpty()) {
                franjas.add(new FranjaHoraria(conCero(desde), conCero(hasta)));
            }
        }
        return List.copyOf(franjas);
    }

    private static String sinEspacios(String hora) {
        return hora == null ? "" : hora.strip();
    }

    /** 9:30 pasa a 09:30, como lo da un campo de hora. */
    private static String conCero(String hora) {
        return hora.matches("^\\d:\\d\\d$") ? "0" + hora : hora;
    }

    /** Lo que no se puede guardar, en frases para el administrador. Sobre el normalizado. */
    public static List<String> errores(List<List<FranjaHoraria>> dias) {
        List<String> errores = new ArrayList<>();
        if (dias == null) {
            return errores;
        }
        if (dias.size() != DIAS_SEMANA) {
            errores.add("El horario de pedidos tiene que traer los siete días de la semana.");
            return errores;
        }
        boolean algunDia = false;
        for (int i = 0; i < DIAS_SEMANA; i++) {
            List<FranjaHoraria> franjas = dias.get(i);
            String dia = "El " + NOMBRES_DIAS[i];
            if (franjas.size() > MAX_FRANJAS) {
                errores.add(dia + " tiene más de " + MAX_FRANJAS + " franjas de pedidos.");
                continue;
            }
            algunDia |= !franjas.isEmpty();
            errores.addAll(erroresDelDia(dia, franjas));
        }
        if (!algunDia) {
            errores.add("Con horario de pedidos, al menos un día tiene que tener una franja: si no, nadie podría pedir.");
        }
        return errores;
    }

    private static List<String> erroresDelDia(String dia, List<FranjaHoraria> franjas) {
        List<String> errores = new ArrayList<>();
        for (FranjaHoraria franja : franjas) {
            if (!HORA.matcher(franja.desde()).matches() || !HORA.matcher(franja.hasta()).matches()) {
                errores.add(dia + " tiene una franja sin las dos horas en formato HH:MM.");
                return errores;
            }
            if (franja.desde().equals(franja.hasta())) {
                errores.add(dia + " tiene una franja que empieza y acaba a la misma hora.");
                return errores;
            }
        }
        if (franjas.size() == MAX_FRANJAS) {
            FranjaHoraria primera = franjas.get(0);
            FranjaHoraria segunda = franjas.get(1);
            // La primera acaba ese mismo dia y antes de que empiece la segunda (la de la noche puede pasar de las 00:00)
            if (cruzaMedianoche(primera) || primera.hasta().compareTo(segunda.desde()) > 0) {
                errores.add(dia + ": la primera franja tiene que acabar antes de que empiece la segunda.");
            }
        }
        return errores;
    }

    private static boolean cruzaMedianoche(FranjaHoraria franja) {
        return franja.hasta().compareTo(franja.desde()) <= 0;
    }

    /**
     * Si a esta hora se puede pedir y acabar a tiempo: tiene que haber una franja abierta que no cierre
     * en los proximos {@code minutosAntes} minutos (para recoger y a domicilio, el local cierra antes).
     */
    public boolean abierto(LocalDateTime ahora, int minutosAntes) {
        return tramos(ahora).stream().anyMatch(t -> !ahora.isBefore(t.inicio())
                && ahora.plusMinutes(Math.max(0, minutosAntes)).isBefore(t.fin()));
    }

    /** Cuando empieza la siguiente franja despues de este momento; null si no hay ninguna en una semana. */
    public LocalDateTime proximaApertura(LocalDateTime desde) {
        return tramos(desde).stream().map(Tramo::inicio).filter(desde::isBefore).min(LocalDateTime::compareTo).orElse(null);
    }

    /** Los tramos desde el dia anterior (una franja de la noche que sigue abierta) hasta dentro de ocho dias. */
    private List<Tramo> tramos(LocalDateTime ahora) {
        List<Tramo> tramos = new ArrayList<>();
        LocalDate hoy = ahora.toLocalDate();
        for (int d = -1; d <= 8; d++) {
            LocalDate fecha = hoy.plusDays(d);
            for (FranjaHoraria franja : dias.get(fecha.getDayOfWeek().getValue() - 1)) {
                try {
                    LocalDateTime inicio = fecha.atTime(LocalTime.parse(franja.desde(), FORMATO));
                    LocalDateTime fin = (cruzaMedianoche(franja) ? fecha.plusDays(1) : fecha)
                            .atTime(LocalTime.parse(franja.hasta(), FORMATO));
                    tramos.add(new Tramo(inicio, fin));
                } catch (DateTimeException e) {
                    // Una franja mal guardada no abre nada
                }
            }
        }
        return tramos;
    }
}
