package com.daw2.barhub.config;

import com.daw2.barhub.ajustes.AjustesLocalService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** El nombre del bar en piloto (APP_PILOTO_NOMBRE). Lo que se guarda se prueba en AccesoYPilotoIntegrationTest. */
class AjustesDelPilotoTest {

    private final AjustesLocalService ajustes = mock(AjustesLocalService.class);

    @Test
    void usaElNombreSinEspaciosSobrantes() {
        new AjustesDelPiloto(ajustes, "  Perrisabor ").run();
        verify(ajustes).prepararPiloto("Perrisabor");
    }

    @Test
    void sinNombrePoneUnoYSiEsLargoLoRecorta() {
        new AjustesDelPiloto(ajustes, "").run();
        verify(ajustes).prepararPiloto(AjustesDelPiloto.NOMBRE_POR_DEFECTO);
        new AjustesDelPiloto(ajustes, "x".repeat(100)).run();
        verify(ajustes).prepararPiloto("x".repeat(AjustesDelPiloto.LARGO_NOMBRE));
    }
}
