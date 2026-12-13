package com.daw2.barhub.ajustes;

import com.daw2.barhub.model.entity.RitmoPedidos;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.repository.RitmoPedidosRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Si ahora se puede pedir de cada forma y cuanto se tarda: lo deciden la pausa que pone el personal,
 * el horario de pedidos de los ajustes (con el cierre antes de hora para recoger y a domicilio) y los
 * minutos de serie mas los de mas. Siempre con la hora de Madrid. La pausa y el horario son para los
 * clientes: el personal puede seguir anotando pedidos.
 */
@Service
public class DisponibilidadPedidos {

    public static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Locale ES = Locale.forLanguageTag("es-ES");

    /** Por que no se puede pedir ahora de esta forma. */
    public enum Cierre { DESACTIVADO, PAUSA, HORARIO }

    /**
     * Como esta una forma de pedir ahora mismo.
     *
     * @param admite        si el local la acepta en sus ajustes
     * @param abierto       si un cliente puede pedir ahora
     * @param cerrado       por que no, o null si se puede
     * @param motivoPausa   lo que ha escrito el personal al pausarla (solo en pausa)
     * @param pausaHasta    cuando se reanuda sola (solo en pausa con hora)
     * @param abre          cuando se podra volver a pedir, si se sabe
     * @param minutos       cuanto se tarda ahora (los de serie mas los de mas); null, sin estimacion
     * @param minutosExtra  los minutos de mas que ha puesto el personal
     */
    public record Estado(TipoPedido tipo, boolean admite, boolean abierto, Cierre cerrado, String motivoPausa,
                         LocalDateTime pausaHasta, LocalDateTime abre, Integer minutos, int minutosBase,
                         int minutosExtra) {
    }

    private final AjustesLocalService ajustes;
    private final RitmoPedidosRepository ritmos;
    private final Clock reloj;

    public DisponibilidadPedidos(AjustesLocalService ajustes, RitmoPedidosRepository ritmos, Clock reloj) {
        this.ajustes = ajustes;
        this.ritmos = ritmos;
        this.reloj = reloj;
    }

    /** La hora de Madrid de ahora, sin segundos de mas. */
    public LocalDateTime ahora() {
        return LocalDateTime.now(reloj.withZone(MADRID)).truncatedTo(ChronoUnit.SECONDS);
    }

    /** Las tres formas de pedir, en el orden de la carta. */
    @Transactional(readOnly = true)
    public List<Estado> estados() {
        AjustesLocalDto a = ajustes.obtener();
        LocalDateTime ahora = ahora();
        return Arrays.stream(new TipoPedido[]{TipoPedido.MESA, TipoPedido.RECOGER, TipoPedido.DOMICILIO})
                .map(tipo -> estado(a, tipo, ahora)).toList();
    }

    @Transactional(readOnly = true)
    public Estado estado(TipoPedido tipo) {
        return estado(ajustes.obtener(), tipo, ahora());
    }

    /**
     * Que un cliente pueda pedir ahora de esta forma.
     *
     * @throws PedidosCerradosException con el motivo, si esta en pausa o fuera de horario
     */
    @Transactional(readOnly = true)
    public void comprobar(TipoPedido tipo) {
        if (tipo == null) {
            return;
        }
        Estado estado = estado(tipo);
        if (estado.cerrado() == Cierre.PAUSA) {
            String motivo = estado.motivoPausa() == null ? "" : ": " + sinPuntoFinal(estado.motivoPausa());
            throw new PedidosCerradosException("Ahora mismo no aceptamos pedidos " + nombre(tipo) + motivo + "."
                    + (estado.abre() == null ? "" : " Se puede volver a pedir " + cuando(estado.abre()) + "."));
        }
        if (estado.cerrado() == Cierre.HORARIO) {
            throw new PedidosCerradosException("Ahora no se pueden hacer pedidos " + nombre(tipo) + ": estamos fuera "
                    + "del horario de pedidos." + (estado.abre() == null ? "" : " Se puede pedir " + cuando(estado.abre()) + "."));
        }
    }

    /** Hora a la que deberia estar listo (o llegar) un pedido hecho ahora; null si el local no da estimacion. */
    @Transactional(readOnly = true)
    public LocalDateTime horaEstimada(TipoPedido tipo, LocalDateTime desde) {
        if (tipo == null || desde == null) {
            return null;
        }
        Integer minutos = estado(tipo).minutos();
        return minutos == null ? null : desde.plusMinutes(minutos).truncatedTo(ChronoUnit.MINUTES);
    }

    /**
     * Pone en pausa una forma de pedir, con un motivo opcional y, si se quiere, la hora (HH:MM) a la
     * que se reanuda sola: la proxima vez que llegue esa hora, hoy o mañana.
     *
     * @throws IllegalArgumentException si la hora o el motivo no valen
     */
    @Transactional
    public Estado pausar(TipoPedido tipo, String motivo, String hasta, String usuario) {
        String motivoLimpio = unaLinea(motivo, RitmoPedidos.MAX_MOTIVO, "El motivo de la pausa");
        LocalDateTime ahora = ahora();
        LocalDateTime fin = null;
        if (hasta != null && !hasta.isBlank()) {
            try {
                LocalTime hora = LocalTime.parse(hasta.strip().length() == 4 ? "0" + hasta.strip() : hasta.strip(), HORA);
                fin = ahora.toLocalDate().atTime(hora);
                if (!fin.isAfter(ahora)) {
                    fin = fin.plusDays(1);
                }
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("La hora de vuelta tiene que ser HH:MM, por ejemplo 21:30.");
            }
        }
        RitmoPedidos ritmo = ritmos.findById(tipo).orElseGet(() -> new RitmoPedidos(tipo));
        ritmo.setPausado(true);
        ritmo.setMotivoPausa(motivoLimpio);
        ritmo.setPausaHasta(fin);
        ritmo.setCambiadoPor(usuario);
        ritmos.save(ritmo);
        return estado(tipo);
    }

    /** Quita la pausa: se vuelve a pedir (si el horario lo deja). */
    @Transactional
    public Estado reanudar(TipoPedido tipo, String usuario) {
        ritmos.findById(tipo).ifPresent(ritmo -> {
            ritmo.setPausado(false);
            ritmo.setMotivoPausa(null);
            ritmo.setPausaHasta(null);
            ritmo.setCambiadoPor(usuario);
            ritmos.save(ritmo);
        });
        return estado(tipo);
    }

    /**
     * Los minutos de mas que se tarda ahora en esta forma de pedir (cuando hay jaleo), de 0 a
     * {@link RitmoPedidos#MAX_MINUTOS_EXTRA}. Se suman a la hora estimada de los pedidos nuevos.
     */
    @Transactional
    public Estado minutosExtra(TipoPedido tipo, Integer minutos, String usuario) {
        if (minutos == null || minutos < 0 || minutos > RitmoPedidos.MAX_MINUTOS_EXTRA) {
            throw new IllegalArgumentException("Los minutos de más tienen que ser de 0 a " + RitmoPedidos.MAX_MINUTOS_EXTRA + ".");
        }
        RitmoPedidos ritmo = ritmos.findById(tipo).orElseGet(() -> new RitmoPedidos(tipo));
        ritmo.setMinutosExtra(minutos);
        ritmo.setCambiadoPor(usuario);
        ritmos.save(ritmo);
        return estado(tipo);
    }

    /** El motivo sin los puntos ni exclamaciones del final, para que la frase no acabe en «!.». */
    private static String sinPuntoFinal(String texto) {
        int fin = texto.length();
        while (fin > 0 && (texto.charAt(fin - 1) == '.' || texto.charAt(fin - 1) == '!')) {
            fin--;
        }
        return texto.substring(0, fin);
    }

    private Estado estado(AjustesLocalDto a, TipoPedido tipo, LocalDateTime ahora) {
        RitmoPedidos ritmo = ritmos.findById(tipo).orElse(null);
        int extra = ritmo == null ? 0 : ritmo.getMinutosExtra();
        int base = minutosBase(a, tipo);
        Integer minutos = base > 0 ? Integer.valueOf(base + extra) : null;
        boolean admite = admite(a, tipo);
        if (!admite) {
            return new Estado(tipo, false, false, Cierre.DESACTIVADO, null, null, null, minutos, base, extra);
        }
        HorarioPedidos horario = HorarioPedidos.de(a.horarioPedidos());
        int antes = tipo == TipoPedido.MESA || a.cierreAntesMinutos() == null ? 0 : a.cierreAntesMinutos();
        // Una pausa con hora se acaba sola al llegar esa hora
        boolean enPausa = ritmo != null && ritmo.isPausado()
                && (ritmo.getPausaHasta() == null || ahora.isBefore(ritmo.getPausaHasta()));
        if (enPausa) {
            LocalDateTime abre = ritmo.getPausaHasta();
            if (abre != null && horario != null && !horario.abierto(abre, antes)) {
                abre = horario.proximaApertura(abre);
            }
            return new Estado(tipo, true, false, Cierre.PAUSA, ritmo.getMotivoPausa(), ritmo.getPausaHasta(), abre,
                    minutos, base, extra);
        }
        if (horario != null && !horario.abierto(ahora, antes)) {
            return new Estado(tipo, true, false, Cierre.HORARIO, null, null, horario.proximaApertura(ahora),
                    minutos, base, extra);
        }
        return new Estado(tipo, true, true, null, null, null, null, minutos, base, extra);
    }

    private static boolean admite(AjustesLocalDto a, TipoPedido tipo) {
        Boolean casilla = switch (tipo) {
            case MESA -> a.pedidoEnMesa();
            case RECOGER -> a.pedidoRecoger();
            case DOMICILIO -> a.pedidoDomicilio();
        };
        return Boolean.TRUE.equals(casilla);
    }

    private static int minutosBase(AjustesLocalDto a, TipoPedido tipo) {
        Integer minutos = switch (tipo) {
            case MESA -> a.minutosMesa();
            case RECOGER -> a.minutosRecoger();
            case DOMICILIO -> a.minutosDomicilio();
        };
        return minutos == null ? 0 : minutos;
    }

    private static String nombre(TipoPedido tipo) {
        return switch (tipo) {
            case MESA -> "en mesa";
            case RECOGER -> "para recoger";
            case DOMICILIO -> "a domicilio";
        };
    }

    /** «a las 21:30» si es hoy, «mañana a las 13:00» o «el lunes a las 13:00». */
    private String cuando(LocalDateTime momento) {
        LocalDate hoy = ahora().toLocalDate();
        String hora = "a las " + momento.format(HORA);
        if (momento.toLocalDate().equals(hoy)) {
            return hora;
        }
        if (momento.toLocalDate().equals(hoy.plusDays(1))) {
            return "mañana " + hora;
        }
        return "el " + momento.getDayOfWeek().getDisplayName(TextStyle.FULL, ES) + " " + hora;
    }

    /** El texto en una linea, sin caracteres de control; null si queda vacio. */
    private static String unaLinea(String texto, int maximo, String campo) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").strip();
        if (limpio.isEmpty()) {
            return null;
        }
        if (limpio.codePointCount(0, limpio.length()) > maximo) {
            throw new IllegalArgumentException(campo + " no puede pasar de " + maximo + " caracteres.");
        }
        return limpio;
    }
}
