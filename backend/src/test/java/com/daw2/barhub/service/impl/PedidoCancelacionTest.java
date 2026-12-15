package com.daw2.barhub.service.impl;

import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auth.models.User;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.factura.Facturacion;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.MotivoCancelacion;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.pago.PasarelaPago;
import com.daw2.barhub.pago.VerificacionPago;
import com.daw2.barhub.service.PedidoService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import com.daw2.barhub.service.StockService;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Cancelar pedidos (personal y cliente) y los cambios que el personal puede hacer: pasos por tipo y
 * cobro en efectivo. Nada se borra y el dinero se devuelve.
 */
@ExtendWith(MockitoExtension.class)
class PedidoCancelacionTest {

    private static final long ID = 9L;
    private static final String TOKEN = "token-del-enlace-0123456";

    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private MesaRepository mesaRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private VerificacionPago verificacionPago;
    @Mock
    private ReglasDelLocal reglasDelLocal;
    @Mock
    private PasarelaPago pasarelaPago;

    @Mock
    private StockService stockService;
    @Mock
    private Facturacion facturacion;

    @InjectMocks
    private PedidoServiceImpl servicio;

    private static LocalDateTime ahora() {
        return LocalDateTime.now(ZoneId.of("Europe/Madrid"));
    }

    private Pedido pedido(TipoPedido tipo, EstadoPedido estado, String metodo, EstadoPago pago) {
        Pedido pedido = new Pedido();
        pedido.setId(ID);
        pedido.setTipoPedido(tipo);
        pedido.setEstado(estado);
        pedido.setMetodoPago(metodo);
        pedido.setEstadoPago(pago);
        pedido.setPrecioTotal(new BigDecimal("12.50"));
        pedido.setFecha(ahora());
        pedido.setTokenSeguimiento(TOKEN);
        when(pedidoRepository.findById(ID)).thenReturn(pedido);
        return pedido;
    }

    private void guardarDevuelveLoRecibido() {
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
    }

    // ---------- el personal cancela ----------

    @Test
    void conTarjetaSeDevuelveEnStripeYQuedaDevuelto() {
        Pedido pedido = pedido(TipoPedido.DOMICILIO, EstadoPedido.PREPARADO, "tarjeta", EstadoPago.COMPLETADO);
        pedido.setPagoId("pi_123");
        when(pasarelaPago.devolver("pi_123")).thenReturn(true);
        guardarDevuelveLoRecibido();

        PedidoService.Cancelacion hecha = servicio.cancelar(ID, MotivoCancelacion.AGOTADO, "  sin  croquetas\n", "ana");

        assertThat(hecha.pedido().getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(hecha.pedido().getEstadoPago()).isEqualTo(EstadoPago.DEVUELTO);
        assertThat(hecha.pedido().getMotivoCancelacion()).isEqualTo(MotivoCancelacion.AGOTADO);
        assertThat(hecha.pedido().getNotaCancelacion()).isEqualTo("sin croquetas");
        assertThat(hecha.pedido().getCanceladoPor()).isEqualTo("ana");
        assertThat(hecha.pedido().getCanceladoEn()).isNotNull();
        assertThat(hecha.aviso()).isNull();
    }

    @Test
    void siStripeNoLoDevuelveSeCancelaIgualYSeAvisaAlPersonal() {
        Pedido pedido = pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "tarjeta", EstadoPago.COMPLETADO);
        pedido.setPagoId("pi_123");
        when(pasarelaPago.devolver("pi_123")).thenReturn(false);
        guardarDevuelveLoRecibido();

        PedidoService.Cancelacion hecha = servicio.cancelar(ID, MotivoCancelacion.OTRO, null, "ana");

        assertThat(hecha.pedido().getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        // Sigue cobrado: el dinero lo tiene el local hasta que lo devuelva a mano
        assertThat(hecha.pedido().getEstadoPago()).isEqualTo(EstadoPago.COMPLETADO);
        assertThat(hecha.aviso()).contains("Stripe");
    }

    @Test
    void cobradoConElDatafonoSeDevuelveConElDatafonoSinTocarStripe() {
        // Cobrado en la mesa con el datafono del local: tarjeta, pero sin pago de Stripe
        pedido(TipoPedido.MESA, EstadoPedido.PREPARADO, "tarjeta", EstadoPago.COMPLETADO);
        guardarDevuelveLoRecibido();

        PedidoService.Cancelacion hecha = servicio.cancelar(ID, MotivoCancelacion.ERROR_AL_PEDIR, null, "ana");

        assertThat(hecha.pedido().getEstadoPago()).isEqualTo(EstadoPago.DEVUELTO);
        assertThat(hecha.aviso()).isEqualTo("Devuelve 12,50 € con el datáfono al cliente.");
        verifyNoInteractions(pasarelaPago);
    }

    @Test
    void enEfectivoYaCobradoSeDevuelveEnManoYSinCobrarNoHayNadaQueDevolver() {
        pedido(TipoPedido.MESA, EstadoPedido.SERVIDO, "efectivo", EstadoPago.COMPLETADO).setEstado(EstadoPedido.PREPARADO);
        guardarDevuelveLoRecibido();

        PedidoService.Cancelacion cobrado = servicio.cancelar(ID, MotivoCancelacion.CLIENTE_SE_HA_IDO, null, "ana");
        assertThat(cobrado.pedido().getEstadoPago()).isEqualTo(EstadoPago.DEVUELTO);
        assertThat(cobrado.aviso()).isEqualTo("Devuelve 12,50 € en efectivo al cliente.");

        pedido(TipoPedido.MESA, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        PedidoService.Cancelacion sinCobrar = servicio.cancelar(ID, MotivoCancelacion.ERROR_AL_PEDIR, null, "ana");
        assertThat(sinCobrar.pedido().getEstadoPago()).isEqualTo(EstadoPago.PENDIENTE);
        assertThat(sinCobrar.aviso()).isNull();
        verify(pasarelaPago, never()).devolver(anyString());
    }

    @Test
    void noSeCancelaLoEntregadoNiLoYaCanceladoNiSinMotivo() {
        pedido(TipoPedido.MESA, EstadoPedido.SERVIDO, "efectivo", EstadoPago.COMPLETADO);
        assertThatThrownBy(() -> servicio.cancelar(ID, MotivoCancelacion.OTRO, null, "ana"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("entregado");

        pedido(TipoPedido.MESA, EstadoPedido.CANCELADO, "efectivo", EstadoPago.PENDIENTE);
        assertThatThrownBy(() -> servicio.cancelar(ID, MotivoCancelacion.OTRO, null, "ana"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("ya está cancelado");

        assertThatThrownBy(() -> servicio.cancelar(ID, null, null, "ana"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.cancelar(ID, MotivoCancelacion.CANCELADO_POR_EL_CLIENTE, null, "ana"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.cancelar(ID, MotivoCancelacion.OTRO, "x".repeat(141), "ana"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("140");
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void cancelarUnPedidoQueNoExisteDa404() {
        when(pedidoRepository.findById(ID)).thenReturn(null);
        assertThatThrownBy(() -> servicio.cancelar(ID, MotivoCancelacion.OTRO, null, "ana"))
                .isInstanceOf(EntityNotFoundException.class);
    }

    // ---------- el cliente cancela ----------

    @Test
    void elClienteCancelaConSuEnlaceMientrasEstaPendienteYDentroDelTiempo() {
        pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        when(reglasDelLocal.minutosCancelacionCliente()).thenReturn(2);
        guardarDevuelveLoRecibido();

        PedidoService.Cancelacion hecha = servicio.cancelarComoCliente(ID, TOKEN, null);

        assertThat(hecha.pedido().getEstado()).isEqualTo(EstadoPedido.CANCELADO);
        assertThat(hecha.pedido().getMotivoCancelacion()).isEqualTo(MotivoCancelacion.CANCELADO_POR_EL_CLIENTE);
        assertThat(hecha.pedido().getCanceladoPor()).isEqualTo("cliente");
    }

    @Test
    void conSuSesionNoHaceFaltaElEnlace() {
        Pedido pedido = pedido(TipoPedido.DOMICILIO, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        User juan = new User();
        juan.setUsername("juan");
        pedido.setUser(juan);
        when(reglasDelLocal.minutosCancelacionCliente()).thenReturn(5);
        guardarDevuelveLoRecibido();

        assertThat(servicio.cancelarComoCliente(ID, null, "juan").pedido().getEstado()).isEqualTo(EstadoPedido.CANCELADO);
    }

    @Test
    void conOtroTokenOOtroUsuarioEsComoSiNoExistiera() {
        Pedido pedido = pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        User juan = new User();
        juan.setUsername("juan");
        pedido.setUser(juan);

        assertThatThrownBy(() -> servicio.cancelarComoCliente(ID, "otro-token", null))
                .isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> servicio.cancelarComoCliente(ID, null, "pepe"))
                .isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> servicio.seguimiento(ID, null, null))
                .isInstanceOf(EntityNotFoundException.class);
        assertThat(servicio.seguimiento(ID, TOKEN, null)).isSameAs(pedido);
    }

    @Test
    void pasadoElTiempoPreparadoOSinTiempoDelLocalYaNoPuede() {
        Pedido pedido = pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        when(reglasDelLocal.minutosCancelacionCliente()).thenReturn(2);
        pedido.setFecha(ahora().minusMinutes(3));
        assertThatThrownBy(() -> servicio.cancelarComoCliente(ID, TOKEN, null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("personal");

        pedido.setFecha(ahora());
        pedido.setEstado(EstadoPedido.LISTO_PARA_RECOGER);
        assertThat(servicio.cancelableHasta(pedido)).isNull();

        pedido.setEstado(EstadoPedido.PENDIENTE);
        when(reglasDelLocal.minutosCancelacionCliente()).thenReturn(0);
        assertThat(servicio.cancelableHasta(pedido)).isNull();

        when(reglasDelLocal.minutosCancelacionCliente()).thenReturn(2);
        assertThat(servicio.cancelableHasta(pedido)).isEqualTo(pedido.getFecha().plusMinutes(2));
    }

    // ---------- lo que cambia el personal ----------

    @Test
    void sePuedeVolverUnPasoPeroNoDos() {
        pedido(TipoPedido.DOMICILIO, EstadoPedido.DE_CAMINO, "tarjeta", EstadoPago.COMPLETADO);
        guardarDevuelveLoRecibido();
        PedidoDto unoAtras = new PedidoDto();
        unoAtras.setEstado(EstadoPedido.PREPARADO);
        assertThat(servicio.updateFromDto(ID, unoAtras).getEstado()).isEqualTo(EstadoPedido.PREPARADO);

        PedidoDto dosAtras = new PedidoDto();
        dosAtras.setEstado(EstadoPedido.PENDIENTE);
        pedido(TipoPedido.DOMICILIO, EstadoPedido.DE_CAMINO, "tarjeta", EstadoPago.COMPLETADO);
        assertThatThrownBy(() -> servicio.updateFromDto(ID, dosAtras)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ponerCanceladoAMano_oCambiarUnPedidoCancelado_noVale() {
        pedido(TipoPedido.MESA, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        PedidoDto cancelar = new PedidoDto();
        cancelar.setEstado(EstadoPedido.CANCELADO);
        assertThatThrownBy(() -> servicio.updateFromDto(ID, cancelar)).isInstanceOf(IllegalArgumentException.class);

        Pedido cancelado = pedido(TipoPedido.MESA, EstadoPedido.CANCELADO, "efectivo", EstadoPago.PENDIENTE);
        PedidoDto cobrar = new PedidoDto();
        cobrar.setEstadoPago(EstadoPago.COMPLETADO);
        assertThatThrownBy(() -> servicio.updateFromDto(ID, cobrar)).isInstanceOf(IllegalArgumentException.class);
        // El formulario del panel reenvia lo que ya tiene: eso no es un cambio
        PedidoDto igual = new PedidoDto();
        igual.setEstado(EstadoPedido.CANCELADO);
        igual.setEstadoPago(EstadoPago.PENDIENTE);
        assertThat(servicio.updateFromDto(ID, igual)).isSameAs(cancelado);
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void elEfectivoSeCobraOSeAnulaElCobroYLaTarjetaNoSeToca() {
        pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        guardarDevuelveLoRecibido();
        PedidoDto cobrar = new PedidoDto();
        cobrar.setEstadoPago(EstadoPago.COMPLETADO);
        assertThat(servicio.updateFromDto(ID, cobrar).getEstadoPago()).isEqualTo(EstadoPago.COMPLETADO);

        pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "efectivo", EstadoPago.PENDIENTE);
        PedidoDto devolver = new PedidoDto();
        devolver.setEstadoPago(EstadoPago.DEVUELTO);
        assertThatThrownBy(() -> servicio.updateFromDto(ID, devolver)).isInstanceOf(IllegalArgumentException.class);

        pedido(TipoPedido.RECOGER, EstadoPedido.PENDIENTE, "tarjeta", EstadoPago.COMPLETADO);
        PedidoDto descobrar = new PedidoDto();
        descobrar.setEstadoPago(EstadoPago.PENDIENTE);
        assertThatThrownBy(() -> servicio.updateFromDto(ID, descobrar))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Stripe");
    }
}
