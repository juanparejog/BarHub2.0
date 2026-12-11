package com.daw2.barhub.service;

import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.enums.EstadoPago;
import com.daw2.barhub.model.enums.EstadoPedido;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Las cuentas por comensal y cuando se puede cerrar una cuenta, sin base de datos. */
class CuentaServiceTest {

    private static long siguiente = 1;

    private static Pedido pedido(String comensal, String movil, String importe, EstadoPedido estado, EstadoPago pago) {
        Pedido pedido = new Pedido();
        pedido.setId(siguiente++);
        pedido.setComensal(comensal);
        pedido.setComensalId(movil);
        pedido.setPrecioTotal(new BigDecimal(importe));
        pedido.setEstado(estado);
        pedido.setEstadoPago(pago);
        return pedido;
    }

    @Test
    void cadaComensalConLoSuyo_dosJuanConSuMovilNoSeMezclan_yLoSinNombreAlFinal() {
        List<CuentaService.Comensal> comensales = CuentaService.comensales(List.of(
                pedido(null, null, "3.00", EstadoPedido.SERVIDO, EstadoPago.PENDIENTE),
                pedido("Juan", "movil-a-123", "5.00", EstadoPedido.SERVIDO, EstadoPago.COMPLETADO),
                pedido("Juan", "movil-b-456", "2.00", EstadoPedido.PENDIENTE, EstadoPago.PENDIENTE),
                pedido("juan", "movil-a-123", "1.50", EstadoPedido.PENDIENTE, EstadoPago.PENDIENTE),
                pedido("Pepe", null, "9.00", EstadoPedido.CANCELADO, EstadoPago.PENDIENTE)));

        assertThat(comensales).extracting(CuentaService.Comensal::nombre).containsExactly("Juan", "Juan (2)", null);
        assertThat(comensales.get(0).total()).isEqualByComparingTo("6.50");
        assertThat(comensales.get(0).pendiente()).isEqualByComparingTo("1.50");
        assertThat(comensales.get(1).pendiente()).isEqualByComparingTo("2.00");
        assertThat(comensales.get(2).clave()).isEmpty();
    }

    @Test
    void elCamareroPideParaVariosDesdeSuMovilYNoSeJuntan() {
        List<CuentaService.Comensal> comensales = CuentaService.comensales(List.of(
                pedido("Ana", "movil-camarero", "2.00", EstadoPedido.PENDIENTE, EstadoPago.PENDIENTE),
                pedido("Luis", "movil-camarero", "4.00", EstadoPedido.PENDIENTE, EstadoPago.PENDIENTE)));

        assertThat(comensales).extracting(CuentaService.Comensal::nombre).containsExactly("Ana", "Luis");
    }

    @Test
    void soloSeCierraConTodoServidoOCanceladoYTodoCobrado() {
        assertThat(CuentaService.noSePuedeCerrar(List.of(
                pedido("Juan", null, "5.00", EstadoPedido.PREPARADO, EstadoPago.COMPLETADO)))).contains("sin servir");
        assertThat(CuentaService.noSePuedeCerrar(List.of(
                pedido("Juan", null, "5.00", EstadoPedido.SERVIDO, EstadoPago.PENDIENTE)))).isEqualTo("Queda 5,00 € por cobrar.");
        assertThat(CuentaService.noSePuedeCerrar(List.of(
                pedido("Juan", null, "5.00", EstadoPedido.SERVIDO, EstadoPago.COMPLETADO),
                pedido("Pepe", null, "2.00", EstadoPedido.CANCELADO, EstadoPago.PENDIENTE)))).isNull();
        assertThat(CuentaService.noSePuedeCerrar(List.of())).isNull();
    }

    @Test
    void elNombreDelComensalEsUnaLineaCortaYElMovilSoloSiTieneSuForma() {
        assertThat(CuentaService.nombreLimpio("  Juan\n  Pérez ")).isEqualTo("Juan Pérez");
        assertThat(CuentaService.nombreLimpio("   ")).isNull();
        assertThat(CuentaService.nombreLimpio(null)).isNull();
        assertThatThrownBy(() -> CuentaService.nombreLimpio("x".repeat(31))).isInstanceOf(IllegalArgumentException.class);

        assertThat(CuentaService.idComensalLimpio("6f1c2a9e-1b2c-4d5e-8f90-123456789abc")).isNotNull();
        assertThat(CuentaService.idComensalLimpio("<script>")).isNull();
        assertThat(CuentaService.idComensalLimpio("corto")).isNull();
    }
}
