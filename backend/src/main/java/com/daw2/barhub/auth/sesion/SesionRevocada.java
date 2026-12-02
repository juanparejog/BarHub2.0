package com.daw2.barhub.auth.sesion;

/**
 * Se acaba de cerrar (revocar) una sesion: por cierre, cambio de contrasena, verificacion en dos
 * pasos, cierre desde otra sesion o reutilizacion del token. Lo escuchan quienes tienen algo abierto
 * con ella, como los avisos en tiempo real, para cortarlo al momento.
 */
public record SesionRevocada(String sesionId, Long usuarioId) {
}
