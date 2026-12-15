package com.daw2.barhub.factura;

import com.daw2.barhub.ajustes.Nif;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * BarHub como sistema informatico de facturacion (RD 1007/2023): quien lo fabrica, como se llama y que
 * version es. Va en cada registro que se envia a la AEAT (bloque SistemaInformatico) y en la declaracion
 * responsable. Los datos del fabricante vienen de la configuracion (los mismos en todos los bares).
 */
@Component
public class SistemaInformatico {

    /** Nombre del producto (hasta 30 caracteres). */
    public static final String NOMBRE = "BarHub";
    /** Codigo de 2 caracteres que el fabricante da a su producto; no se repite en otro suyo. */
    public static final String ID = "BH";
    /**
     * Version del sistema de facturacion. Cada version lleva su declaracion responsable: al cambiar el
     * modo de facturar, se sube y se firma otra.
     */
    public static final String VERSION = "2.3.0";

    private final String fabricanteNombre;
    private final String fabricanteNif;
    private final String fabricanteDireccion;
    private final String lugarDeclaracion;
    private final String fechaDeclaracion;

    public SistemaInformatico(@Value("${app.facturas.fabricante.nombre:}") String fabricanteNombre,
                              @Value("${app.facturas.fabricante.nif:}") String fabricanteNif,
                              @Value("${app.facturas.fabricante.direccion:}") String fabricanteDireccion,
                              @Value("${app.facturas.declaracion.lugar:}") String lugarDeclaracion,
                              @Value("${app.facturas.declaracion.fecha:}") String fechaDeclaracion) {
        this.fabricanteNombre = fabricanteNombre.strip();
        this.fabricanteNif = fabricanteNif.strip().toUpperCase();
        this.fabricanteDireccion = fabricanteDireccion.strip();
        this.lugarDeclaracion = lugarDeclaracion.strip();
        this.fechaDeclaracion = fechaDeclaracion.strip();
    }

    public String fabricanteNombre() {
        return fabricanteNombre;
    }

    public String fabricanteNif() {
        return fabricanteNif;
    }

    /** Lo que falta para poder enviar (el bloque SistemaInformatico necesita nombre y NIF del fabricante). */
    public List<String> faltaParaEnviar() {
        List<String> falta = new ArrayList<>();
        if (fabricanteNombre.isEmpty() || fabricanteNombre.length() > 120) {
            falta.add("el nombre del fabricante (APP_FACTURAS_FABRICANTE_NOMBRE)");
        }
        if (!Nif.valido(fabricanteNif)) {
            falta.add("un NIF válido del fabricante (APP_FACTURAS_FABRICANTE_NIF)");
        }
        return falta;
    }

    /** La declaracion responsable con los datos de esta version, para verla dentro de la aplicacion. */
    public Declaracion declaracion() {
        return new Declaracion(NOMBRE, ID, VERSION, fabricanteNombre, fabricanteNif, fabricanteDireccion,
                lugarDeclaracion, fechaDeclaracion, faltaParaEnviar().isEmpty() && !fabricanteDireccion.isEmpty()
                && !lugarDeclaracion.isEmpty() && !fechaDeclaracion.isEmpty());
    }

    public record Declaracion(String nombreSistema, String idSistema, String version, String fabricanteNombre,
                              String fabricanteNif, String fabricanteDireccion, String lugar, String fecha,
                              boolean completa) {
    }
}
