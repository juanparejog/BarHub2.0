package com.daw2.barhub.service;

import com.daw2.barhub.model.entity.Producto;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProveedorServiceTest {

    @Test
    void elTelefonoSeGuardaSoloConCifras() {
        assertThat(ProveedorService.telefono(" +34 600 11-22-33 ")).isEqualTo("+34600112233");
        assertThat(ProveedorService.telefono("(954) 12.34.56")).isEqualTo("954123456");
        assertThat(ProveedorService.telefono("  ")).isNull();
        assertThat(ProveedorService.telefono(null)).isNull();
        assertThatThrownBy(() -> ProveedorService.telefono("600 11")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProveedorService.telefono("600-ABC-123")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProveedorService.telefono("34+600112233")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elCorreoTieneQueParecerUnCorreo() {
        assertThat(ProveedorService.correo(" pedidos@bebidas.es ")).isEqualTo("pedidos@bebidas.es");
        assertThat(ProveedorService.correo("")).isNull();
        assertThatThrownBy(() -> ProveedorService.correo("pedidos@bebidas")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProveedorService.correo("a b@c.es")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void seSugiereLlegarAlDobleDelMinimo() {
        assertThat(ProveedorService.sugerido(2, 5)).isEqualTo(8);
        assertThat(ProveedorService.sugerido(0, 3)).isEqualTo(6);
        assertThat(ProveedorService.sugerido(0, null)).isEqualTo(1);
        assertThat(ProveedorService.sugerido(5, 5)).isEqualTo(5);
        assertThat(ProveedorService.sugerido(0, 0)).isEqualTo(1);
    }

    @Test
    void soloSePideLoQueLlevaLaCuentaYEstaSinUnidadesOBajoMinimo() {
        assertThat(ProveedorService.porPedir(producto(null, 3))).isFalse();
        assertThat(ProveedorService.porPedir(producto(0, null))).isTrue();
        assertThat(ProveedorService.porPedir(producto(4, null))).isFalse();
        assertThat(ProveedorService.porPedir(producto(3, 3))).isTrue();
        assertThat(ProveedorService.porPedir(producto(4, 3))).isFalse();
    }

    private static Producto producto(Integer unidades, Integer minimo) {
        Producto p = new Producto();
        p.setStock(unidades);
        p.setStockMinimo(minimo);
        return p;
    }
}
