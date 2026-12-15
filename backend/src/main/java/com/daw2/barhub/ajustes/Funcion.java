package com.daw2.barhub.ajustes;

import java.util.function.Function;

/**
 * Funciones que el local activa o desactiva en sus ajustes. Desactivada, una funcion se cierra en tres
 * sitios: el servidor la rechaza (409 con {@link #desactivada()}), su ruta de la web no abre y el menu
 * no la ensena. Apagarla no borra sus datos. Algunas necesitan otra cosa encendida ({@link #requisito}):
 * los ajustes no se guardan con una funcion encendida sin lo que necesita.
 */
public enum Funcion {

    PANTALLA_COCINA("Pantalla de cocina", AjustesLocalDto::pantallaCocina,
            "La pantalla de cocina está desactivada en los ajustes del local: los pasos de los pedidos se cambian desde la sala.",
            null, null),
    CAJA("Caja de BarHub", AjustesLocalDto::cajaActiva,
            "La caja está desactivada en los ajustes del local: el cobro se hace con el TPV del bar.",
            null, null),
    CUENTAS_CLIENTE("Cuentas de cliente", AjustesLocalDto::cuentasCliente,
            "Este local no tiene cuentas de cliente: puedes pedir sin registrarte.",
            null, null),
    CUENTA_POR_COMENSAL("Cuenta de la mesa por comensal", AjustesLocalDto::cuentaPorComensal,
            "La cuenta por comensal está desactivada en los ajustes del local: cobra la cuenta entera.",
            AjustesLocalDto::pedidoEnMesa, "Pedido en mesa con QR"),
    STOCK_PRODUCTOS("Stock de productos", AjustesLocalDto::stockProductos,
            "El stock de productos está desactivado en los ajustes del local: todo se puede pedir.",
            null, null),
    INGREDIENTES_PROVEEDORES("Ingredientes y proveedores", AjustesLocalDto::ingredientesProveedores,
            "Los ingredientes y proveedores están desactivados en los ajustes del local: los ingredientes son solo informativos.",
            AjustesLocalDto::stockProductos, "Stock de productos"),
    MAPA_MESAS("Mapa de mesas", AjustesLocalDto::mapaMesas,
            "El mapa de mesas está desactivado en los ajustes del local: las mesas se ven en lista.",
            null, null),
    FACTURAS("Facturas VERI*FACTU", AjustesLocalDto::facturas,
            "Las facturas están desactivadas en los ajustes del local: las hace el TPV del bar.",
            AjustesLocalDto::cajaActiva, "Caja de BarHub");

    private final String nombre;
    private final Function<AjustesLocalDto, Boolean> casilla;
    private final String desactivada;
    private final Function<AjustesLocalDto, Boolean> requisito;
    private final String nombreRequisito;

    Funcion(String nombre, Function<AjustesLocalDto, Boolean> casilla, String desactivada,
            Function<AjustesLocalDto, Boolean> requisito, String nombreRequisito) {
        this.nombre = nombre;
        this.casilla = casilla;
        this.desactivada = desactivada;
        this.requisito = requisito;
        this.nombreRequisito = nombreRequisito;
    }

    /** Como sale en la pantalla de ajustes. */
    public String nombre() {
        return nombre;
    }

    /** Si esta encendida en estos ajustes. Una casilla vacia cuenta como no. */
    public boolean activa(AjustesLocalDto ajustes) {
        return Boolean.TRUE.equals(casilla.apply(ajustes));
    }

    /** El motivo para quien la intenta usar con la funcion apagada. */
    public String desactivada() {
        return desactivada;
    }

    /** Lo que falta para poder encenderla en estos ajustes; null si no le falta nada. */
    public String faltaRequisito(AjustesLocalDto ajustes) {
        if (requisito == null || !activa(ajustes) || Boolean.TRUE.equals(requisito.apply(ajustes))) {
            return null;
        }
        return "«" + nombre + "» necesita «" + nombreRequisito + "»: actívalo o desactiva la función.";
    }
}
