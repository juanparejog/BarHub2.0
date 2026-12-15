package com.daw2.barhub.factura;

import com.daw2.barhub.ajustes.AjustesLocalDto;
import com.daw2.barhub.ajustes.AjustesLocalService;
import com.daw2.barhub.ajustes.Funcion;
import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.EstadoPago;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Facturas simplificadas con su registro VERI*FACTU ({@link Funcion#FACTURAS}). Cada pedido que se cobra
 * recibe su factura (serie T del año, F2); si se devuelve, una rectificativa por la diferencia (serie R,
 * R5); y si se anula un cobro apuntado por error, se anula su factura. Cada registro lleva la huella del
 * anterior: se generan de uno en uno, con la fila de la cadena bloqueada, y nunca se cambian.
 */
@Service
public class Facturacion {

    private static final Logger log = LoggerFactory.getLogger(Facturacion.class);
    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    static final String SIMPLIFICADA = "F2";
    static final String RECTIFICATIVA = "R5";
    private static final BigDecimal CIEN = new BigDecimal("100");
    /** Hasta aqui (IVA incluido) vale una factura simplificada; por encima hace falta una completa. */
    static final BigDecimal LIMITE_SIMPLIFICADA = new BigDecimal("3000.00");

    private final RegistroFacturaRepository registros;
    private final CadenaFacturasRepository cadenas;
    private final ContadorFacturasRepository contadores;
    private final AjustesLocalService ajustes;
    private final Clock reloj;
    private final BigDecimal tipoIva;

    public Facturacion(RegistroFacturaRepository registros, CadenaFacturasRepository cadenas,
                       ContadorFacturasRepository contadores, AjustesLocalService ajustes, Clock reloj,
                       @Value("${app.facturas.tipo-iva:10}") BigDecimal tipoIva) {
        this.registros = registros;
        this.cadenas = cadenas;
        this.contadores = contadores;
        this.ajustes = ajustes;
        this.reloj = reloj;
        this.tipoIva = tipoIva;
    }

    /**
     * Lo que toca hacer con las facturas cuando cambia el pago de un pedido ya guardado: factura al
     * cobrarlo, rectificativa al devolverlo y anulacion si se deshace un cobro. Va en la misma
     * transaccion que el cambio del pedido: si la factura no se puede hacer, el cambio tampoco se guarda.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void alCambiarPago(Pedido pedido, EstadoPago antes) {
        EstadoPago ahora = pedido.getEstadoPago();
        if (ahora == antes) {
            return;
        }
        if (ahora == EstadoPago.COMPLETADO) {
            emitir(pedido);
        } else if (antes == EstadoPago.COMPLETADO && ahora == EstadoPago.DEVUELTO) {
            rectificar(pedido);
        } else if (antes == EstadoPago.COMPLETADO) {
            anular(pedido);
        }
    }

    private void emitir(Pedido pedido) {
        AjustesLocalDto local = ajustes.obtener();
        if (!Funcion.FACTURAS.activa(local) || pedido.getPrecioTotal() == null || pedido.getPrecioTotal().signum() <= 0
                || facturaVigente(pedido.getId()).isPresent()) {
            return;
        }
        BigDecimal total = pedido.getPrecioTotal().setScale(2, RoundingMode.HALF_UP);
        if (total.compareTo(LIMITE_SIMPLIFICADA) > 0) {
            log.warn("Pedido #{} de {} €: pasa de 3.000 € y no admite factura simplificada; hay que hacer una "
                    + "factura completa, con los datos del cliente, fuera de BarHub", pedido.getId(), total);
            return;
        }
        Eslabon eslabon = siguiente();
        BigDecimal base = total.multiply(CIEN).divide(CIEN.add(tipoIva), 2, RoundingMode.HALF_UP);
        RegistroFactura r = nuevo(TipoRegistro.ALTA, local.nif(), local.titular(), eslabon);
        r.setTipoFactura(SIMPLIFICADA);
        r.setNumSerie(numero("T", r.getFechaExpedicion()));
        r.setTipoIva(tipoIva);
        r.setBaseImponible(base);
        r.setCuotaTotal(total.subtract(base));
        r.setImporteTotal(total);
        r.setLineas(lineas(pedido));
        r.setPedidoId(pedido.getId());
        cerrar(r, eslabon);
        log.info("Factura {} del pedido #{}: {} €", r.getNumSerie(), pedido.getId(), total);
    }

    /** Devolucion entera: rectificativa por diferencias, con los importes de la factura en negativo. */
    private void rectificar(Pedido pedido) {
        Optional<RegistroFactura> factura = facturaVigente(pedido.getId());
        if (factura.isEmpty()) {
            return;
        }
        RegistroFactura original = factura.get();
        Eslabon eslabon = siguiente();
        RegistroFactura r = nuevo(TipoRegistro.ALTA, original.getNifEmisor(), original.getNombreEmisor(), eslabon);
        r.setTipoFactura(RECTIFICATIVA);
        r.setNumSerie(numero("R", r.getFechaExpedicion()));
        r.setTipoIva(original.getTipoIva());
        r.setBaseImponible(original.getBaseImponible().negate());
        r.setCuotaTotal(original.getCuotaTotal().negate());
        r.setImporteTotal(original.getImporteTotal().negate());
        r.setLineas("1\tDevolución de la factura " + original.getNumSerie() + "\t" + Huella.importe(original.getImporteTotal().negate()));
        r.setPedidoId(pedido.getId());
        r.setRectificadaNumSerie(original.getNumSerie());
        r.setRectificadaFecha(original.getFechaExpedicion());
        cerrar(r, eslabon);
        log.info("Factura rectificativa {} de la {} (pedido #{} devuelto)", r.getNumSerie(), original.getNumSerie(), pedido.getId());
    }

    /** Un cobro apuntado por error: la factura se anula y, si se vuelve a cobrar, sale otra con otro numero. */
    private void anular(Pedido pedido) {
        Optional<RegistroFactura> factura = facturaVigente(pedido.getId());
        if (factura.isEmpty()) {
            return;
        }
        RegistroFactura original = factura.get();
        Eslabon eslabon = siguiente();
        RegistroFactura r = nuevo(TipoRegistro.ANULACION, original.getNifEmisor(), original.getNombreEmisor(), eslabon);
        r.setNumSerie(original.getNumSerie());
        r.setFechaExpedicion(original.getFechaExpedicion());
        r.setPedidoId(pedido.getId());
        cerrar(r, eslabon);
        log.info("Factura {} anulada (cobro del pedido #{} deshecho)", original.getNumSerie(), pedido.getId());
    }

    /**
     * Corrige un registro que la AEAT ha rechazado o aceptado con errores: genera otro registro, nuevo en la
     * cadena, con los mismos datos de la factura (y el nombre del titular de ahora, que suele ser lo que
     * falla). El registro original no se toca. Un alta rechazada se subsana con RechazoPrevio X (la factura
     * no esta en la AEAT); una anulacion rechazada se repite con RechazoPrevio S.
     */
    @Transactional
    public RegistroFactura subsanar(long id) {
        RegistroFactura original = registros.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Registro no encontrado."));
        EstadoEnvio estado = original.getEstadoEnvio();
        boolean anulacion = original.getTipoRegistro() == TipoRegistro.ANULACION;
        if (estado != EstadoEnvio.RECHAZADO && (estado != EstadoEnvio.ACEPTADO_CON_ERRORES || anulacion)) {
            throw new IllegalStateException("Solo se subsanan los registros que la AEAT ha rechazado o aceptado con errores.");
        }
        if (!ultimoDeSuFactura(original)) {
            throw new IllegalStateException("Este registro ya tiene otro detrás que lo corrige.");
        }
        if (!anulacion && anulada(original)) {
            throw new IllegalStateException("La factura está anulada: su alta ya no hace falta corregirla.");
        }
        Eslabon eslabon = siguiente();
        RegistroFactura r;
        if (anulacion) {
            r = nuevo(TipoRegistro.ANULACION, original.getNifEmisor(), original.getNombreEmisor(), eslabon);
            r.setRechazoPrevio("S");
        } else {
            AjustesLocalDto local = ajustes.obtener();
            String nombre = original.getNifEmisor().equalsIgnoreCase(local.nif()) && local.titular() != null
                    && !local.titular().isBlank() ? local.titular().strip() : original.getNombreEmisor();
            r = nuevo(TipoRegistro.ALTA, original.getNifEmisor(), nombre, eslabon);
            r.setSubsanacion(true);
            r.setRechazoPrevio(estado == EstadoEnvio.RECHAZADO ? "X" : null);
            r.setTipoFactura(original.getTipoFactura());
            r.setTipoIva(original.getTipoIva());
            r.setBaseImponible(original.getBaseImponible());
            r.setCuotaTotal(original.getCuotaTotal());
            r.setImporteTotal(original.getImporteTotal());
            r.setLineas(original.getLineas());
            r.setRectificadaNumSerie(original.getRectificadaNumSerie());
            r.setRectificadaFecha(original.getRectificadaFecha());
        }
        // La factura es la misma: mismo numero y misma fecha de expedicion
        r.setNumSerie(original.getNumSerie());
        r.setFechaExpedicion(original.getFechaExpedicion());
        r.setPedidoId(original.getPedidoId());
        cerrar(r, eslabon);
        log.info("VERI*FACTU: registro {} de {} subsanado con el registro {}", original.getId(), original.getNumSerie(), r.getId());
        return r;
    }

    /** Los rechazados o aceptados con errores que aun no tienen otro registro detras que los corrija. */
    @Transactional(readOnly = true)
    public List<RegistroFactura> porSubsanar() {
        return registros.findByEstadoEnvioInOrderByIdAsc(List.of(EstadoEnvio.RECHAZADO, EstadoEnvio.ACEPTADO_CON_ERRORES))
                .stream()
                .filter(r -> !(r.getTipoRegistro() == TipoRegistro.ANULACION && r.getEstadoEnvio() == EstadoEnvio.ACEPTADO_CON_ERRORES))
                .filter(this::ultimoDeSuFactura)
                .filter(r -> r.getTipoRegistro() == TipoRegistro.ANULACION || !anulada(r))
                .toList();
    }

    /** Si es el ultimo registro de su tipo (alta o anulacion) de esa factura. */
    private boolean ultimoDeSuFactura(RegistroFactura r) {
        return registros.findByNumSerieOrderByIdAsc(r.getNumSerie()).stream()
                .filter(x -> x.getTipoRegistro() == r.getTipoRegistro())
                .noneMatch(x -> x.getId() > r.getId());
    }

    /**
     * La factura del pedido que sigue en pie: la ultima F2 sin anular y sin rectificar. Vacio si no tiene
     * o ya se ha anulado o devuelto.
     */
    @Transactional(readOnly = true)
    public Optional<RegistroFactura> facturaVigente(Long pedidoId) {
        if (pedidoId == null) {
            return Optional.empty();
        }
        List<RegistroFactura> delPedido = registros.findByPedidoIdOrderByIdAsc(pedidoId);
        RegistroFactura vigente = null;
        for (RegistroFactura r : delPedido) {
            if (r.getTipoRegistro() == TipoRegistro.ALTA && SIMPLIFICADA.equals(r.getTipoFactura())) {
                vigente = r;
            } else if (vigente != null && vigente.getNumSerie().equals(r.getTipoRegistro() == TipoRegistro.ANULACION
                    ? r.getNumSerie() : r.getRectificadaNumSerie())) {
                vigente = null;
            }
        }
        return Optional.ofNullable(vigente);
    }

    /** Si la factura tiene un registro de anulacion detras. */
    @Transactional(readOnly = true)
    public boolean anulada(RegistroFactura factura) {
        return registros.findByNumSerieOrderByIdAsc(factura.getNumSerie()).stream()
                .anyMatch(r -> r.getTipoRegistro() == TipoRegistro.ANULACION);
    }

    /**
     * Recorre la cadena entera: cada registro tiene que llevar la huella del anterior y la suya tiene que
     * salir de sus datos. El primer fallo dice donde se ha tocado.
     */
    @Transactional(readOnly = true)
    public Comprobacion comprobarCadena() {
        long cuantos = 0;
        String anterior = null;
        try (Stream<RegistroFactura> todos = registros.findAllByOrderByIdAsc()) {
            for (RegistroFactura r : (Iterable<RegistroFactura>) todos::iterator) {
                cuantos++;
                if (!igual(anterior, r.getHuellaAnterior())) {
                    return new Comprobacion(cuantos, false, "El registro " + r.getId() + " (" + r.getNumSerie()
                            + ") no lleva la huella del anterior: falta o se ha cambiado un registro antes de él.");
                }
                if (!r.huellaCalculada().equals(r.getHuella())) {
                    return new Comprobacion(cuantos, false, "Los datos del registro " + r.getId() + " (" + r.getNumSerie()
                            + ") no corresponden a su huella: se han cambiado después de generarlo.");
                }
                anterior = r.getHuella();
            }
        }
        Optional<CadenaFacturas> fin = cadenas.findById(CadenaFacturas.FILA_UNICA);
        if (fin.isPresent() && !igual(anterior, fin.get().getUltimaHuella())) {
            return new Comprobacion(cuantos, false, "Faltan registros al final de la cadena: el último generado no está.");
        }
        return new Comprobacion(cuantos, true, null);
    }

    public record Comprobacion(long registros, boolean correcta, String error) {
    }

    // ---------- la cadena ----------

    /** El registro anterior y la hora del nuevo, con la cadena ya bloqueada. */
    private record Eslabon(CadenaFacturas cadena, OffsetDateTime momento) {
    }

    private Eslabon siguiente() {
        CadenaFacturas cadena = cadenas.bloquear().orElseGet(() -> cadenas.saveAndFlush(new CadenaFacturas()));
        OffsetDateTime ahora = OffsetDateTime.now(reloj.withZone(ZONA)).withNano(0);
        if (cadena.getUltimaFechaHoraHuso() != null) {
            // Nunca antes que el anterior, aunque el reloj vuelva atras
            OffsetDateTime ultima = OffsetDateTime.parse(cadena.getUltimaFechaHoraHuso());
            if (!ahora.isAfter(ultima)) {
                ahora = ultima.plusSeconds(1).atZoneSameInstant(ZONA).toOffsetDateTime();
            }
        }
        return new Eslabon(cadena, ahora);
    }

    /** Las rectificativas y las anulaciones salen a nombre de quien hizo la factura, aunque luego cambie. */
    private RegistroFactura nuevo(TipoRegistro tipo, String nif, String nombre, Eslabon eslabon) {
        RegistroFactura r = new RegistroFactura();
        r.setTipoRegistro(tipo);
        r.setNifEmisor(nif);
        r.setNombreEmisor(nombre);
        r.setFechaExpedicion(eslabon.momento().toLocalDate());
        r.setFechaHoraHuso(Huella.fechaHoraHuso(eslabon.momento()));
        r.setCreadoEn(reloj.instant());
        CadenaFacturas cadena = eslabon.cadena();
        r.setHuellaAnterior(cadena.getUltimaHuella());
        r.setAnteriorNif(cadena.getUltimoNif());
        r.setAnteriorNumSerie(cadena.getUltimoNumSerie());
        r.setAnteriorFecha(cadena.getUltimaFecha());
        return r;
    }

    private void cerrar(RegistroFactura r, Eslabon eslabon) {
        r.setHuella(r.huellaCalculada());
        RegistroFactura guardado = registros.save(r);
        CadenaFacturas cadena = eslabon.cadena();
        cadena.setUltimoRegistroId(guardado.getId());
        cadena.setUltimaHuella(guardado.getHuella());
        cadena.setUltimoNif(guardado.getNifEmisor());
        cadena.setUltimoNumSerie(guardado.getNumSerie());
        cadena.setUltimaFecha(guardado.getFechaExpedicion());
        cadena.setUltimaFechaHoraHuso(guardado.getFechaHoraHuso());
        cadenas.save(cadena);
    }

    /** T2026-000001: la serie es la letra y el año, y el numero sigue al ultimo de esa serie. */
    private String numero(String letra, LocalDate fecha) {
        String serie = letra + fecha.getYear();
        ContadorFacturas contador = contadores.findById(serie).orElseGet(() -> new ContadorFacturas(serie));
        contador.setUltimo(contador.getUltimo() + 1);
        contadores.save(contador);
        return serie + "-" + String.format("%06d", contador.getUltimo());
    }

    private static String lineas(Pedido pedido) {
        return pedido.getDetalles().stream().map(Facturacion::linea).collect(Collectors.joining("\n"));
    }

    private static String linea(DetallePedido d) {
        String nombre = d.getProducto() != null ? d.getProducto().getNombre() : "Producto";
        BigDecimal importe = d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad()));
        return d.getCantidad() + "\t" + nombre.replaceAll("[\\t\\n\\r]", " ") + "\t" + Huella.importe(importe);
    }

    private static boolean igual(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }
}
