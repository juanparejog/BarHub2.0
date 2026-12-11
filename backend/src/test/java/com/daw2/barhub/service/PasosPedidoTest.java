package com.daw2.barhub.service;

import com.daw2.barhub.model.enums.EstadoPedido;
import com.daw2.barhub.model.enums.TipoPedido;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pasos de un pedido por tipo: adelante a cualquiera, atras solo uno, y Cancelado aparte. */
class PasosPedidoTest {

    @Test
    void cadaTipoTieneSusPasos() {
        assertThat(PasosPedido.pasos(TipoPedido.MESA))
                .containsExactly(EstadoPedido.PENDIENTE, EstadoPedido.PREPARADO, EstadoPedido.SERVIDO);
        assertThat(PasosPedido.pasos(TipoPedido.RECOGER))
                .containsExactly(EstadoPedido.PENDIENTE, EstadoPedido.LISTO_PARA_RECOGER, EstadoPedido.SERVIDO);
        assertThat(PasosPedido.pasos(TipoPedido.DOMICILIO)).containsExactly(EstadoPedido.PENDIENTE,
                EstadoPedido.PREPARADO, EstadoPedido.DE_CAMINO, EstadoPedido.SERVIDO);
    }

    @Test
    void seAvanzaACualquierPasoSiguienteYSeVuelveUnoAtras() {
        assertThat(PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.PENDIENTE, EstadoPedido.SERVIDO))
                .isEqualTo(PasosPedido.Cambio.ADELANTE);
        assertThat(PasosPedido.comprobar(TipoPedido.DOMICILIO, EstadoPedido.DE_CAMINO, EstadoPedido.PREPARADO))
                .isEqualTo(PasosPedido.Cambio.ATRAS);
        assertThat(PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.PREPARADO, EstadoPedido.PREPARADO))
                .isEqualTo(PasosPedido.Cambio.NINGUNO);
        assertThat(PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.PREPARADO, null))
                .isEqualTo(PasosPedido.Cambio.NINGUNO);
    }

    @Test
    void noSeVuelveMasDeUnPasoNiSeVaAUnPasoDeOtroTipo() {
        assertThatThrownBy(() -> PasosPedido.comprobar(TipoPedido.DOMICILIO, EstadoPedido.SERVIDO, EstadoPedido.PREPARADO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("un paso atrás");
        assertThatThrownBy(() -> PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.PENDIENTE, EstadoPedido.DE_CAMINO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no pasa por ese estado");
    }

    @Test
    void cancelarNoEsUnPasoYUnPedidoCanceladoYaNoCambia() {
        assertThatThrownBy(() -> PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.PENDIENTE, EstadoPedido.CANCELADO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Cancelar");
        assertThatThrownBy(() -> PasosPedido.comprobar(TipoPedido.MESA, EstadoPedido.CANCELADO, EstadoPedido.PENDIENTE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cancelado");
        assertThat(PasosPedido.terminado(EstadoPedido.SERVIDO)).isTrue();
        assertThat(PasosPedido.terminado(EstadoPedido.CANCELADO)).isTrue();
        assertThat(PasosPedido.terminado(EstadoPedido.DE_CAMINO)).isFalse();
    }
}
