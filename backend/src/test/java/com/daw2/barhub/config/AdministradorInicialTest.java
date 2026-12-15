package com.daw2.barhub.config;

import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Primer administrador de un bar nuevo, sin datos de demostracion (APP_ADMIN_INICIAL_*). */
class AdministradorInicialTest {

    private final CreadorAdministrador creador = mock(CreadorAdministrador.class);

    private void arrancar(String usuario, String correo, String clave) {
        new AdministradorInicial(creador, usuario, correo, clave).run();
    }

    @Test
    void sinClaveNoHaceNada() {
        arrancar("admin", "gerencia@bar.es", "");
        verifyNoInteractions(creador);
    }

    @Test
    void creaElAdministradorSiNoHayNinguno() {
        when(creador.hayAdministrador()).thenReturn(false);
        arrancar(" gerente ", "gerencia@bar.es", "una-clave-larga-de-verdad");
        verify(creador).crear("gerente", "gerencia@bar.es", "una-clave-larga-de-verdad", "Administrador", "Local");
    }

    @Test
    void siYaHayUnoNoCreaOtro() {
        when(creador.hayAdministrador()).thenReturn(true);
        arrancar("admin", "gerencia@bar.es", "una-clave-larga-de-verdad");
        verify(creador, never()).crear(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void rechazaUnaClaveCortaOUnCorreoQueNoLoEs() {
        when(creador.hayAdministrador()).thenReturn(false);
        arrancar("admin", "gerencia@bar.es", "corta12345");
        arrancar("admin", "sin-arroba", "una-clave-larga-de-verdad");
        arrancar("", "gerencia@bar.es", "una-clave-larga-de-verdad");
        arrancar("un-usuario-demasiado-largo", "gerencia@bar.es", "una-clave-larga-de-verdad");
        verify(creador, never()).crear(anyString(), anyString(), anyString(), anyString(), anyString());
    }
}
