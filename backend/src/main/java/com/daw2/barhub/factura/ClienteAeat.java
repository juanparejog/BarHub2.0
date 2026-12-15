package com.daw2.barhub.factura;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/** El canal con el servicio VERI*FACTU de la AEAT. */
public interface ClienteAeat {

    /** Por que no se puede enviar ahora (falta el certificado, por ejemplo); vacio si se puede. */
    Optional<String> problema();

    /** Adonde se envia, para mostrarlo. */
    String destino();

    /**
     * Envia la peticion y devuelve el XML que contesta la AEAT (tambien si es un SOAP Fault). Sin
     * respuesta, o con una que no es del servicio, lanza IOException: hay que reintentar.
     */
    String enviar(String peticion) throws IOException;

    /** Hasta cuando vale el certificado, si se sabe. */
    default Optional<Instant> caducidadCertificado() {
        return Optional.empty();
    }
}
