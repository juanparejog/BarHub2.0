package com.daw2.barhub.factura;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Envia los registros de facturacion a la AEAT (VERI*FACTU), de forma automatica y en el orden de la
 * cadena. Respeta el control de flujo del servicio: hasta 1000 registros por envio y, despues de cada
 * uno, la espera que diga la AEAT (TiempoEsperaEnvio, 60 s de serie) salvo que ya haya 1000 esperando.
 * Si no hay respuesta, los mismos registros se reintentan cada vez mas espaciados (hasta una hora) y se
 * marcan con Incidencia. Lo que la AEAT rechaza no se reenvia: se subsana (Facturacion#subsanar).
 */
@Service
public class EnvioAeat {

    private static final Logger log = LoggerFactory.getLogger(EnvioAeat.class);
    static final int MAXIMO = 1000;
    static final Duration ESPERA_DE_SERIE = Duration.ofSeconds(60);
    static final Duration ESPERA_MAXIMA_TRAS_FALLO = Duration.ofHours(1);
    /** A partir de estos fallos seguidos se avisa como error (el SOC lo recoge). */
    static final int FALLOS_PARA_AVISAR = 5;
    private static final DateTimeFormatter INSTALACION = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(Facturacion.ZONA);
    private static final SecureRandom AZAR = new SecureRandom();

    private final RegistroFacturaRepository registros;
    private final EstadoEnvioAeatRepository estados;
    private final CadenaFacturasRepository cadenas;
    private final ClienteAeat cliente;
    private final SistemaInformatico sistema;
    private final Clock reloj;
    private final TransactionTemplate tx;
    private final boolean entornoReal;

    public EnvioAeat(RegistroFacturaRepository registros, EstadoEnvioAeatRepository estados,
                     CadenaFacturasRepository cadenas, ClienteAeat cliente, SistemaInformatico sistema, Clock reloj,
                     PlatformTransactionManager transacciones, @Value("${app.facturas.entorno:pruebas}") String entorno) {
        this.registros = registros;
        this.estados = estados;
        this.cadenas = cadenas;
        this.cliente = cliente;
        this.sistema = sistema;
        this.reloj = reloj;
        this.tx = new TransactionTemplate(transacciones);
        this.entornoReal = "real".equalsIgnoreCase(entorno.strip());
    }

    /** Por que no se envia (falta el certificado o los datos del fabricante); vacio si se puede. */
    public Optional<String> problema() {
        List<String> falta = sistema.faltaParaEnviar();
        if (!falta.isEmpty()) {
            return Optional.of("Faltan " + String.join(" y ", falta) + " en la configuración del servidor.");
        }
        return cliente.problema();
    }

    @Scheduled(fixedDelayString = "${app.facturas.envio.revision:PT30S}", initialDelayString = "PT1M")
    public void revisar() {
        try {
            enviarSiToca();
        } catch (RuntimeException e) {
            log.warn("VERI*FACTU: no se ha podido revisar el envío a la AEAT: {}", e.getMessage());
        }
    }

    /** Lo que va en un envio: la peticion y los registros que lleva, por id y en orden. */
    private record Lote(String peticion, List<Long> ids) {
    }

    /** Envia el siguiente lote si hay registros esperando y ya se puede. Devuelve si ha enviado. */
    public boolean enviarSiToca() {
        if (problema().isPresent()) {
            return false;
        }
        Instant ahora = reloj.instant();
        Lote lote = tx.execute(estado -> preparar(ahora));
        if (lote == null) {
            return false;
        }
        MensajeAeat.Respuesta respuesta;
        try {
            respuesta = MensajeAeat.leer(cliente.enviar(lote.peticion()));
        } catch (IOException | IllegalArgumentException e) {
            tx.executeWithoutResult(estado -> fallo(lote.ids(), ahora, e.getMessage(), false));
            return true;
        }
        if (respuesta.esFallo()) {
            tx.executeWithoutResult(estado -> fallo(lote.ids(), ahora,
                    "La AEAT rechaza el envío entero: " + respuesta.fallo(), respuesta.falloDelCliente()));
            return true;
        }
        tx.executeWithoutResult(estado -> aplicar(lote.ids(), ahora, respuesta));
        return true;
    }

    private Lote preparar(Instant ahora) {
        long pendientes = registros.countByEstadoEnvio(EstadoEnvio.PENDIENTE);
        if (pendientes == 0) {
            return null;
        }
        EstadoEnvioAeat estado = estado();
        boolean esperando = estado.getSiguienteEnvio() != null && ahora.isBefore(estado.getSiguienteEnvio());
        // Con 1000 esperando no hace falta agotar la espera; tras un fallo, si
        if (esperando && (pendientes < MAXIMO || estado.getFallosSeguidos() > 0)) {
            return null;
        }
        List<RegistroFactura> candidatos = registros.findTop1000ByEstadoEnvioOrderByIdAsc(EstadoEnvio.PENDIENTE);
        // Un envio es de un solo obligado: si el local cambio de NIF, los del nuevo van en el siguiente
        String nif = candidatos.get(0).getNifEmisor();
        List<RegistroFactura> lote = new ArrayList<>();
        for (RegistroFactura r : candidatos) {
            if (!r.getNifEmisor().equals(nif)) {
                break;
            }
            lote.add(r);
        }
        boolean incidencia = estado.getFallosSeguidos() > 0 || lote.stream().anyMatch(r -> r.getIntentosEnvio() > 0);
        MensajeAeat.Envio envio = new MensajeAeat.Envio(lote.get(0).getNombreEmisor(), nif, incidencia,
                sistema.fabricanteNombre(), sistema.fabricanteNif(), numeroInstalacion());
        String peticion = MensajeAeat.peticion(envio, lote, sinRegistroPrevio(lote));
        return new Lote(peticion, lote.stream().map(RegistroFactura::getId).toList());
    }

    /** Anulaciones de facturas cuya alta no esta en la AEAT (todas sus altas se rechazaron). */
    private Set<Long> sinRegistroPrevio(List<RegistroFactura> lote) {
        Set<Long> ids = new HashSet<>();
        for (RegistroFactura r : lote) {
            if (r.getTipoRegistro() == TipoRegistro.ANULACION && registros.findByNumSerieOrderByIdAsc(r.getNumSerie()).stream()
                    .filter(a -> a.getTipoRegistro() == TipoRegistro.ALTA)
                    .allMatch(a -> a.getEstadoEnvio() == EstadoEnvio.RECHAZADO)) {
                ids.add(r.getId());
            }
        }
        return ids;
    }

    private String numeroInstalacion() {
        CadenaFacturas cadena = cadenas.findById(CadenaFacturas.FILA_UNICA).orElseGet(CadenaFacturas::new);
        if (cadena.getNumeroInstalacion() == null) {
            byte[] azar = new byte[2];
            AZAR.nextBytes(azar);
            cadena.setNumeroInstalacion(INSTALACION.format(reloj.instant()) + "-" + HexFormat.of().withUpperCase().formatHex(azar));
            cadenas.save(cadena);
        }
        return cadena.getNumeroInstalacion();
    }

    /** Sin respuesta valida: los registros siguen pendientes y se reintenta mas tarde. */
    private void fallo(List<Long> ids, Instant ahora, String error, boolean delCliente) {
        for (RegistroFactura r : registros.findAllById(ids)) {
            r.setIntentosEnvio(r.getIntentosEnvio() + 1);
        }
        EstadoEnvioAeat estado = estado();
        int fallos = estado.getFallosSeguidos() + 1;
        Duration espera = ESPERA_DE_SERIE.multipliedBy(1L << Math.min(fallos - 1, 6));
        if (espera.compareTo(ESPERA_MAXIMA_TRAS_FALLO) > 0) {
            espera = ESPERA_MAXIMA_TRAS_FALLO;
        }
        estado.setFallosSeguidos(fallos);
        estado.setUltimoError(recortar(error));
        estado.setSiguienteEnvio(ahora.plus(espera));
        estados.save(estado);
        if (delCliente) {
            log.error("VERI*FACTU: la AEAT no admite el envío de {} registros: {}", ids.size(), error);
        } else if (fallos == FALLOS_PARA_AVISAR || (fallos > FALLOS_PARA_AVISAR && fallos % 10 == 0)) {
            log.error("VERI*FACTU: no se pueden enviar los registros a la AEAT ({} fallos seguidos): {}", fallos, error);
        } else {
            log.warn("VERI*FACTU: envío fallido ({}), se reintenta en {} min", error, espera.toMinutes());
        }
    }

    private void aplicar(List<Long> ids, Instant ahora, MensajeAeat.Respuesta respuesta) {
        Map<String, Deque<MensajeAeat.Linea>> lineas = new HashMap<>();
        for (MensajeAeat.Linea l : respuesta.lineas()) {
            lineas.computeIfAbsent(l.numSerie() + "|" + l.operacion(), k -> new ArrayDeque<>()).add(l);
        }
        Map<Long, RegistroFactura> porId = new HashMap<>();
        registros.findAllById(ids).forEach(r -> porId.put(r.getId(), r));
        int aceptados = 0;
        int rechazados = 0;
        for (Long id : ids) {
            RegistroFactura r = porId.get(id);
            String operacion = r.getTipoRegistro() == TipoRegistro.ANULACION ? "Anulacion" : "Alta";
            Deque<MensajeAeat.Linea> cola = lineas.get(r.getNumSerie() + "|" + operacion);
            MensajeAeat.Linea l = cola != null ? cola.poll() : null;
            EstadoEnvio nuevo = estadoDe(l, respuesta.estadoEnvio());
            if (nuevo == EstadoEnvio.PENDIENTE) {
                r.setIntentosEnvio(r.getIntentosEnvio() + 1);
                continue;
            }
            r.setEstadoEnvio(nuevo);
            r.setEnviadoEn(ahora);
            r.setCsv(respuesta.csv());
            if (l != null) {
                r.setCodigoError(l.codigo());
                r.setDescripcionError(recortar(l.descripcion()));
            }
            if (nuevo == EstadoEnvio.RECHAZADO) {
                rechazados++;
                log.error("VERI*FACTU: la AEAT rechaza el registro {} de {} ({}): {}", r.getId(), r.getNumSerie(),
                        operacion, l != null ? "[" + l.codigo() + "] " + l.descripcion() : "sin detalle");
            } else {
                aceptados++;
                if (nuevo == EstadoEnvio.ACEPTADO_CON_ERRORES) {
                    log.warn("VERI*FACTU: la AEAT acepta con errores el registro {} de {}: [{}] {}", r.getId(),
                            r.getNumSerie(), l != null ? l.codigo() : null, l != null ? l.descripcion() : null);
                }
            }
        }
        EstadoEnvioAeat estado = estado();
        Integer segundos = respuesta.tiempoEspera();
        estado.setSiguienteEnvio(ahora.plus(segundos != null ? Duration.ofSeconds(segundos) : ESPERA_DE_SERIE));
        estado.setFallosSeguidos(0);
        estado.setUltimoError(null);
        estado.setUltimoEnvio(ahora);
        estado.setUltimoCsv(respuesta.csv());
        estados.save(estado);
        log.info("VERI*FACTU: envío a la AEAT {} ({} aceptados, {} rechazados), CSV {}", respuesta.estadoEnvio(),
                aceptados, rechazados, respuesta.csv());
    }

    /** Lo que queda del registro segun su linea de la respuesta (o sin linea, segun el envio entero). */
    private static EstadoEnvio estadoDe(MensajeAeat.Linea l, String estadoEnvio) {
        if (l == null) {
            return "Correcto".equals(estadoEnvio) ? EstadoEnvio.ACEPTADO : EstadoEnvio.PENDIENTE;
        }
        if ("Correcto".equals(l.estado())) {
            return EstadoEnvio.ACEPTADO;
        }
        if ("AceptadoConErrores".equals(l.estado())) {
            return EstadoEnvio.ACEPTADO_CON_ERRORES;
        }
        // Rechazado por duplicado: la AEAT ya lo tenia (se envio y se perdio la respuesta)
        if (l.estadoDuplicado() != null) {
            return "AceptadaConErrores".equals(l.estadoDuplicado()) ? EstadoEnvio.ACEPTADO_CON_ERRORES : EstadoEnvio.ACEPTADO;
        }
        return EstadoEnvio.RECHAZADO;
    }

    private EstadoEnvioAeat estado() {
        return estados.findById(EstadoEnvioAeat.FILA_UNICA).orElseGet(EstadoEnvioAeat::new);
    }

    private static String recortar(String texto) {
        return texto == null || texto.length() <= 1500 ? texto : texto.substring(0, 1500);
    }

    /** Como va el envio, para la pagina de facturas. */
    public record Resumen(boolean activo, String problema, boolean entornoReal, String destino, long pendientes,
                          long porSubsanar, Instant siguienteEnvio, int fallosSeguidos, String ultimoError,
                          Instant ultimoEnvio, String ultimoCsv, Instant caducidadCertificado) {
    }

    public Resumen resumen(long porSubsanar) {
        Optional<String> problema = problema();
        EstadoEnvioAeat estado = estado();
        return new Resumen(problema.isEmpty(), problema.orElse(null), entornoReal, cliente.destino(),
                registros.countByEstadoEnvio(EstadoEnvio.PENDIENTE), porSubsanar, estado.getSiguienteEnvio(),
                estado.getFallosSeguidos(), estado.getUltimoError(), estado.getUltimoEnvio(), estado.getUltimoCsv(),
                cliente.caducidadCertificado().orElse(null));
    }
}
