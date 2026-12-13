package com.daw2.barhub.ajustes;

import com.daw2.barhub.model.enums.TipoPedido;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Lo que los ajustes del local permiten o no, comprobado en el servidor: la web lo oculta, pero una
 * peticion hecha a mano tiene que encontrarse la misma respuesta.
 */
@Component
public class ReglasDelLocal {

    private final AjustesLocalService ajustes;
    private final DisponibilidadPedidos disponibilidad;

    public ReglasDelLocal(AjustesLocalService ajustes, DisponibilidadPedidos disponibilidad) {
        this.ajustes = ajustes;
        this.disponibilidad = disponibilidad;
    }

    /**
     * Que el local acepte esta forma de pedir y esta forma de pago.
     *
     * @throws IllegalArgumentException con el motivo, para el cliente
     */
    public void comprobarPedido(TipoPedido tipo, String metodoPago) {
        AjustesLocalDto a = ajustes.obtener();
        if (tipo == TipoPedido.MESA && !activo(a.pedidoEnMesa())) {
            throw new IllegalArgumentException("Este local no acepta pedidos en mesa desde la carta.");
        }
        if (tipo == TipoPedido.RECOGER && !activo(a.pedidoRecoger())) {
            throw new IllegalArgumentException("Este local no acepta pedidos para recoger.");
        }
        if (tipo == TipoPedido.DOMICILIO && !activo(a.pedidoDomicilio())) {
            throw new IllegalArgumentException("Este local no hace pedidos a domicilio.");
        }
        if (!"tarjeta".equalsIgnoreCase(metodoPago) && !activo(a.pagoEfectivo())) {
            throw new IllegalArgumentException("Este local solo acepta el pago con tarjeta en la app.");
        }
    }

    /**
     * Las condiciones del local para los pedidos a domicilio: el importe minimo de los productos (sin
     * gastos de envio) y, si el local lo pide, que no sea solo de bebidas. Los demas tipos no tienen.
     *
     * @param totalProductos lo que suman los productos con los precios de la carta
     * @param soloBebidas    si todas las lineas son bebidas
     * @throws IllegalArgumentException con el motivo, para el cliente
     */
    public void comprobarDomicilio(TipoPedido tipo, BigDecimal totalProductos, boolean soloBebidas) {
        if (tipo != TipoPedido.DOMICILIO) {
            return;
        }
        AjustesLocalDto a = ajustes.obtener();
        BigDecimal minimo = a.domicilioMinimo();
        if (minimo != null && totalProductos.compareTo(minimo) < 0) {
            throw new IllegalArgumentException("El pedido mínimo a domicilio es de " + euros(minimo) + ".");
        }
        if (soloBebidas && activo(a.domicilioExigeComida())) {
            throw new IllegalArgumentException("Un pedido a domicilio no puede ser solo de bebidas: añade algo de comer.");
        }
    }

    /**
     * Que un cliente pueda pedir ahora de esta forma: que no este en pausa ni fuera del horario de
     * pedidos. El personal no pasa por aqui: puede seguir anotando pedidos.
     *
     * @throws PedidosCerradosException con el motivo y cuando se puede volver a pedir
     */
    public void comprobarAbierto(TipoPedido tipo) {
        disponibilidad.comprobar(tipo);
    }

    /** Hora a la que deberia estar listo un pedido de este tipo hecho en ese momento; null, sin estimacion. */
    public LocalDateTime horaEstimada(TipoPedido tipo, LocalDateTime desde) {
        return disponibilidad.horaEstimada(tipo, desde);
    }

    /**
     * El codigo postal de un pedido a domicilio, comprobado: cinco cifras y, si el local tiene zona de
     * reparto, uno de sus codigos. Sin zona puede faltar. En los demas tipos no se guarda (null).
     *
     * @throws IllegalArgumentException con el motivo, para el cliente
     */
    public String codigoPostal(TipoPedido tipo, String codigo) {
        if (tipo != TipoPedido.DOMICILIO) {
            return null;
        }
        String limpio = codigo == null ? "" : codigo.replaceAll("\\s+", "");
        List<String> zona = ajustes.obtener().codigosPostales();
        boolean conZona = zona != null && !zona.isEmpty();
        if (limpio.isEmpty()) {
            if (conZona) {
                throw new IllegalArgumentException("Escribe el código postal de la entrega: solo repartimos en algunas zonas.");
            }
            return null;
        }
        if (!AjustesLocalDto.PATRON_CODIGO_POSTAL.matcher(limpio).matches()) {
            throw new IllegalArgumentException("El código postal tiene que tener cinco cifras.");
        }
        if (conZona && !zona.contains(limpio)) {
            throw new IllegalArgumentException("No repartimos en el código postal " + limpio + ".");
        }
        return limpio;
    }

    /** Minutos que tiene el cliente para cancelar su pedido mientras esta Pendiente (0: no puede). */
    public int minutosCancelacionCliente() {
        Integer minutos = ajustes.obtener().cancelacionClienteMinutos();
        return minutos == null ? 0 : minutos;
    }

    /** 10,00 €, como se escribe en España. */
    private static String euros(BigDecimal importe) {
        return String.format(Locale.forLanguageTag("es-ES"), "%.2f €", importe);
    }

    /** Si el local tiene encendida esta funcion (ver {@link Funcion}). */
    public boolean activa(Funcion funcion) {
        return funcion.activa(ajustes.obtener());
    }

    /** Si la cuenta de las mesas se separa por comensal (cada cliente pone su nombre al pedir). */
    public boolean cuentaPorComensal() {
        return activa(Funcion.CUENTA_POR_COMENSAL);
    }

    /** Si el local lleva el stock de sus productos (unidades y «Agotado»). Apagado, se puede pedir cualquier producto. */
    public boolean stockActivo() {
        return activa(Funcion.STOCK_PRODUCTOS);
    }

    /**
     * Si el local lleva el catalogo de ingredientes con sus agotados. Necesita el stock de productos:
     * sin el, los ingredientes son solo informativos aunque la casilla siguiera marcada.
     */
    public boolean ingredientesActivos() {
        AjustesLocalDto a = ajustes.obtener();
        return Funcion.INGREDIENTES_PROVEEDORES.activa(a) && Funcion.STOCK_PRODUCTOS.activa(a);
    }

    /** false si el local no usa cuentas de cliente: se pide sin registrarse. */
    public boolean admiteCuentasDeCliente() {
        return activa(Funcion.CUENTAS_CLIENTE);
    }

    /** false si el local cobra con su TPV y no usa la caja de BarHub. */
    public boolean cajaActiva() {
        return activa(Funcion.CAJA);
    }

    /** Las casillas de los ajustes nunca llegan vacías de la base de datos; si llegara una, cuenta como no. */
    private static boolean activo(Boolean casilla) {
        return Boolean.TRUE.equals(casilla);
    }
}
