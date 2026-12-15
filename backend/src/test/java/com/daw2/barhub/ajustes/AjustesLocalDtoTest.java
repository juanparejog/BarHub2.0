package com.daw2.barhub.ajustes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AjustesLocalDtoTest {

    /** Los del bar de demostracion, que tienen que ser validos. */
    static AjustesLocalDto validos() {
        return AjustesLocalDto.from(AjustesLocal.porDefecto());
    }

    private static AjustesLocalDto con(String campo, Object valor) {
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        try {
            AjustesLocalDto base = validos();
            for (int i = 0; i < componentes.length; i++) {
                tipos[i] = componentes[i].getType();
                valores[i] = componentes[i].getName().equals(campo) ? valor : componentes[i].getAccessor().invoke(base);
            }
            return AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<String> errores(AjustesLocalDto dto) {
        return dto.normalizado().errores();
    }

    @Test
    void losAjustesDeDemostracionSonValidos() {
        assertThat(errores(validos())).isEmpty();
    }

    @Test
    void normalizaEspaciosVaciosNifYColores() {
        AjustesLocalDto dto = con("nif", " b-12.345.678 ");
        dto = new AjustesLocalDto("  Bar Pepe  ", dto.presentacionEs(), "   ", dto.presentacionEn(), dto.horarioEs(),
                dto.horarioPt(), dto.horarioEn(), dto.direccion(), "", "924   000  000", dto.correo(), null, null, null,
                null, true, true, false, false, true, false, true, true, "#0A2342", null, dto.titular(), dto.nif(), null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null)
                .normalizado();

        assertThat(dto.nombre()).isEqualTo("Bar Pepe");
        assertThat(dto.presentacionPt()).isNull();
        assertThat(dto.enlaceMaps()).isNull();
        assertThat(dto.telefono()).isEqualTo("924 000 000");
        assertThat(dto.colorPrincipal()).isEqualTo("#0a2342");
        assertThat(dto.nif()).isEqualTo("B12345678");
        assertThat(dto.errores()).isEmpty();
    }

    @Test
    void elNombreLaPresentacionElHorarioYLaDireccionSonObligatorios() {
        assertThat(errores(con("nombre", "  "))).anyMatch(e -> e.startsWith("El nombre del local es obligatorio"));
        assertThat(errores(con("presentacionEs", null))).anyMatch(e -> e.contains("presentación en español"));
        assertThat(errores(con("horarioEs", ""))).anyMatch(e -> e.contains("horario en español"));
        assertThat(errores(con("direccion", null))).anyMatch(e -> e.contains("dirección"));
    }

    @Test
    void rechazaTextosDemasiadoLargos() {
        assertThat(errores(con("nombre", "x".repeat(AjustesLocalDto.MAX_NOMBRE + 1))))
                .anyMatch(e -> e.contains("no puede pasar de " + AjustesLocalDto.MAX_NOMBRE));
        assertThat(errores(con("presentacionPt", "x".repeat(AjustesLocalDto.MAX_PRESENTACION + 1))))
                .anyMatch(e -> e.contains("portugués"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://maps.app.goo.gl/AbCdEf123",
            "https://goo.gl/maps/AbCdEf123",
            "https://www.google.com/maps/place/Bar+Pepe/@38.87,-6.97,17z",
            "https://www.google.es/maps?q=Bar+Pepe",
            "https://maps.google.com/?cid=123"})
    void aceptaEnlacesDeGoogleMaps(String enlace) {
        assertThat(errores(con("enlaceMaps", enlace))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "http://maps.app.goo.gl/AbCdEf123",
            "https://maps.app.goo.gl.evil.com/x",
            "https://evil.com/maps",
            "https://www.google.com/search?q=bar",
            "https://user@maps.app.goo.gl/x",
            "https://maps.app.goo.gl:8443/x",
            "no es un enlace"})
    void rechazaEnlacesQueNoSonDeMaps(String enlace) {
        assertThat(errores(con("enlaceMaps", enlace))).anyMatch(e -> e.contains("Google Maps"));
    }

    @Test
    void lasRedesTienenQueSerDeSuDominioYConHttps() {
        assertThat(errores(con("instagram", "https://www.instagram.com/barpepe"))).isEmpty();
        assertThat(errores(con("facebook", "https://m.facebook.com/barpepe"))).isEmpty();
        assertThat(errores(con("x", "https://twitter.com/barpepe"))).isEmpty();
        assertThat(errores(con("tiktok", "https://www.tiktok.com/@barpepe"))).isEmpty();

        assertThat(errores(con("instagram", "https://instagram.com.evil.com/barpepe"))).anyMatch(e -> e.contains("Instagram"));
        assertThat(errores(con("instagram", "http://instagram.com/barpepe"))).anyMatch(e -> e.contains("Instagram"));
        assertThat(errores(con("facebook", "https://instagram.com/barpepe"))).anyMatch(e -> e.contains("Facebook"));
        assertThat(errores(con("tiktok", "@barpepe"))).anyMatch(e -> e.contains("TikTok"));
    }

    @Test
    void validaTelefonoCorreoColoresYNif() {
        assertThat(errores(con("telefono", "+351 912 345 678"))).isEmpty();
        assertThat(errores(con("telefono", "llama al 924"))).anyMatch(e -> e.contains("teléfono"));
        assertThat(errores(con("correo", "no-es-correo"))).anyMatch(e -> e.contains("correo"));
        assertThat(errores(con("correo", "hola@bar-pepe.com.es"))).isEmpty();
        for (String malo : new String[] {"hola@barpepe", "hola@barpepe.", "hola@.es", "hola@bar..es", "a@b@c.es"}) {
            assertThat(errores(con("correo", malo))).as(malo).anyMatch(e -> e.contains("correo"));
        }
        assertThat(errores(con("colorPrincipal", "red"))).anyMatch(e -> e.contains("color principal"));
        assertThat(errores(con("colorAcento", "#12345"))).anyMatch(e -> e.contains("color de acento"));
        assertThat(errores(con("nif", "123"))).anyMatch(e -> e.contains("NIF"));
    }

    @Test
    void hayQueIndicarTodasLasOpcionesYAlMenosUnaFormaDePedir() {
        assertThat(errores(con("cajaActiva", null))).anyMatch(e -> e.startsWith("Faltan opciones") && e.contains("caja"));

        AjustesLocalDto sinPedidos = con("pedidoEnMesa", false);
        sinPedidos = new AjustesLocalDto(sinPedidos.nombre(), sinPedidos.presentacionEs(), null, null,
                sinPedidos.horarioEs(), null, null, sinPedidos.direccion(), null, null, null, null, null, null, null,
                true, false, false, false, true, true, true, true, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        assertThat(errores(sinPedidos)).anyMatch(e -> e.contains("al menos una forma de pedir"));
    }

    @Test
    void unaFuncionEncendidaNecesitaLoQueUsa() {
        // La cuenta por comensal sin pedidos en mesa no se guarda; apagada, si
        assertThat(errores(con("pedidoEnMesa", false)))
                .contains("«Cuenta de la mesa por comensal» necesita «Pedido en mesa con QR»: actívalo o desactiva la función.");
        AjustesLocalDto sinMesa = con("pedidoEnMesa", false);
        assertThat(errores(sinMesaYSinComensal(sinMesa))).isEmpty();
        // Si no llega, va encendida solo si el local acepta pedidos en mesa
        assertThat(con("cuentaPorComensal", null).normalizado().cuentaPorComensal()).isTrue();
        assertThat(sinComensalVacio(sinMesa).normalizado().cuentaPorComensal()).isFalse();
    }

    @Test
    void losIngredientesNecesitanElStockYEmpiezanApagados() {
        AjustesLocalDto sinStock = conCampo(con("stockProductos", false), "ingredientesProveedores", true);
        assertThat(errores(sinStock))
                .contains("«Ingredientes y proveedores» necesita «Stock de productos»: actívalo o desactiva la función.");
        assertThat(errores(conCampo(sinStock, "stockProductos", true))).isEmpty();
        assertThat(con("ingredientesProveedores", null).normalizado().ingredientesProveedores()).isFalse();
    }

    private static AjustesLocalDto sinMesaYSinComensal(AjustesLocalDto sinMesa) {
        return conCampo(sinMesa, "cuentaPorComensal", false);
    }

    private static AjustesLocalDto sinComensalVacio(AjustesLocalDto sinMesa) {
        return conCampo(sinMesa, "cuentaPorComensal", null);
    }

    private static AjustesLocalDto conCampo(AjustesLocalDto base, String campo, Object valor) {
        var componentes = AjustesLocalDto.class.getRecordComponents();
        Object[] valores = new Object[componentes.length];
        Class<?>[] tipos = new Class<?>[componentes.length];
        try {
            for (int i = 0; i < componentes.length; i++) {
                tipos[i] = componentes[i].getType();
                valores[i] = componentes[i].getName().equals(campo) ? valor : componentes[i].getAccessor().invoke(base);
            }
            return AjustesLocalDto.class.getDeclaredConstructor(tipos).newInstance(valores);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void elPedidoMinimoADomicilioVaDe0A500ConDosDecimalesY0EsNoTenerlo() {
        assertThat(validos().domicilioMinimo()).isEqualByComparingTo("10");
        assertThat(validos().domicilioExigeComida()).isTrue();

        assertThat(con("domicilioMinimo", new BigDecimal("10")).normalizado().domicilioMinimo()).isEqualTo(new BigDecimal("10.00"));
        assertThat(con("domicilioMinimo", new BigDecimal("12.5")).normalizado().domicilioMinimo()).isEqualTo(new BigDecimal("12.50"));
        assertThat(con("domicilioMinimo", BigDecimal.ZERO).normalizado().domicilioMinimo()).isNull();
        assertThat(errores(con("domicilioMinimo", null))).isEmpty();
        assertThat(errores(con("domicilioMinimo", new BigDecimal("500")))).isEmpty();
        for (String malo : new String[] {"-1", "500.01", "9.999"}) {
            assertThat(errores(con("domicilioMinimo", new BigDecimal(malo)))).as(malo)
                    .anyMatch(e -> e.startsWith("El pedido mínimo a domicilio"));
        }
    }

    @Test
    void elClienteCancelaDe0A10MinutosY2SiNoSeDice() {
        assertThat(validos().cancelacionClienteMinutos()).isEqualTo(2);
        assertThat(con("cancelacionClienteMinutos", null).normalizado().cancelacionClienteMinutos()).isEqualTo(2);
        assertThat(errores(con("cancelacionClienteMinutos", 0))).isEmpty();
        assertThat(errores(con("cancelacionClienteMinutos", 10))).isEmpty();
        assertThat(errores(con("cancelacionClienteMinutos", 11))).anyMatch(e -> e.contains("cancele"));
        assertThat(errores(con("cancelacionClienteMinutos", -1))).anyMatch(e -> e.contains("cancele"));
    }

    @Test
    void siNoLlegaLaCasillaDeLaComidaEsQueNo() {
        AjustesLocalDto dto = con("domicilioExigeComida", null).normalizado();

        assertThat(dto.domicilioExigeComida()).isFalse();
        assertThat(dto.errores()).isEmpty();
    }

    @Test
    void cambiosDiceQueCamposSonDistintos() {
        AjustesLocalDto antes = validos();
        AjustesLocalDto despues = con("nombre", "Otro bar");

        assertThat(AjustesLocalDto.cambios(antes, antes)).isEmpty();
        assertThat(AjustesLocalDto.cambios(antes, despues)).containsExactly("nombre");
    }

    @Test
    void aplicarACopiaTodosLosCampos() {
        AjustesLocal entidad = new AjustesLocal();
        validos().aplicarA(entidad);
        assertThat(AjustesLocalDto.from(entidad)).isEqualTo(validos());
    }
}
