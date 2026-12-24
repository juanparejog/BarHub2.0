package com.daw2.barhub.ajustes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Datos y funciones del local que cambian de un bar a otro: lo que el bar contesta en el formulario
 * de alta. Una sola fila (id 1). Si aun no existe, se usan los valores de {@link #porDefecto()}, que
 * son los del bar de demostracion.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "ajustes_local")
public class AjustesLocal {

    /** Siempre la misma fila. */
    public static final long FILA_UNICA = 1L;

    @Id
    private Long id = FILA_UNICA;

    @Column(nullable = false, length = AjustesLocalDto.MAX_NOMBRE)
    private String nombre;

    // Textos del bar en los tres idiomas de la carta. El portugues y el ingles son opcionales:
    // si faltan, se muestra el espanol.
    @Column(name = "presentacion_es", nullable = false, length = AjustesLocalDto.MAX_PRESENTACION)
    private String presentacionEs;
    @Column(name = "presentacion_pt", length = AjustesLocalDto.MAX_PRESENTACION)
    private String presentacionPt;
    @Column(name = "presentacion_en", length = AjustesLocalDto.MAX_PRESENTACION)
    private String presentacionEn;

    @Column(name = "horario_es", nullable = false, length = AjustesLocalDto.MAX_HORARIO)
    private String horarioEs;
    @Column(name = "horario_pt", length = AjustesLocalDto.MAX_HORARIO)
    private String horarioPt;
    @Column(name = "horario_en", length = AjustesLocalDto.MAX_HORARIO)
    private String horarioEn;

    @Column(nullable = false, length = AjustesLocalDto.MAX_DIRECCION)
    private String direccion;
    @Column(name = "enlace_maps", length = AjustesLocalDto.MAX_ENLACE)
    private String enlaceMaps;
    @Column(length = 20)
    private String telefono;
    @Column(length = AjustesLocalDto.MAX_CORREO)
    private String correo;

    @Column(length = AjustesLocalDto.MAX_ENLACE)
    private String instagram;
    @Column(length = AjustesLocalDto.MAX_ENLACE)
    private String facebook;
    @Column(length = AjustesLocalDto.MAX_ENLACE)
    private String tiktok;
    @Column(length = AjustesLocalDto.MAX_ENLACE)
    private String x;

    @Column(nullable = false)
    private boolean carrusel;

    @Column(name = "pedido_en_mesa", nullable = false)
    private boolean pedidoEnMesa;
    @Column(name = "pedido_recoger", nullable = false)
    private boolean pedidoRecoger;
    @Column(name = "pedido_domicilio", nullable = false)
    private boolean pedidoDomicilio;
    /** Importe minimo de los productos de un pedido a domicilio (sin gastos de envio); null si no hay. */
    @Column(name = "domicilio_minimo", precision = 7, scale = 2)
    private BigDecimal domicilioMinimo;
    /** Si un pedido a domicilio tiene que llevar algo que no sea bebida. Las filas que ya existian quedan en no. */
    @ColumnDefault("false")
    @Column(name = "domicilio_exige_comida", nullable = false)
    private boolean domicilioExigeComida;
    /** Minutos que tiene el cliente para cancelar su pedido mientras esta Pendiente; 0, solo el personal. */
    @ColumnDefault("2")
    @Column(name = "cancelacion_cliente_minutos", nullable = false)
    private int cancelacionClienteMinutos = AjustesLocalDto.CANCELACION_POR_DEFECTO;
    /** Si los clientes de una mesa ponen su nombre al pedir y la cuenta se separa por comensal. */
    @ColumnDefault("true")
    @Column(name = "cuenta_por_comensal", nullable = false)
    private boolean cuentaPorComensal = true;
    /** Si el local lleva el stock de sus productos: unidades, «Agotado» y la pantalla de stock. */
    @ColumnDefault("false")
    @Column(name = "stock_productos", nullable = false)
    private boolean stockProductos;
    /** Si el local lleva el catalogo de ingredientes con sus agotados (necesita el stock de productos). */
    @ColumnDefault("false")
    @Column(name = "ingredientes_proveedores", nullable = false)
    private boolean ingredientesProveedores;

    /**
     * Horario en el que se puede pedir, por dia de la semana y con hasta dos franjas (ver
     * {@link HorarioPedidos}); null, sin horario: se pide siempre que el local este abierto a pedidos.
     */
    @Column(name = "horario_pedidos", length = AjustesLocalDto.MAX_HORARIO_PEDIDOS)
    private String horarioPedidos;
    /** Minutos antes del cierre de cada franja en los que ya no se pide para recoger ni a domicilio. */
    @ColumnDefault("0")
    @Column(name = "cierre_antes_minutos", nullable = false)
    private int cierreAntesMinutos;
    /** Minutos que se tarda de normal en cada forma de pedir, para la hora estimada; 0, sin estimacion. */
    @ColumnDefault("0")
    @Column(name = "minutos_mesa", nullable = false)
    private int minutosMesa;
    @ColumnDefault("20")
    @Column(name = "minutos_recoger", nullable = false)
    private int minutosRecoger = AjustesLocalDto.MINUTOS_RECOGER;
    @ColumnDefault("40")
    @Column(name = "minutos_domicilio", nullable = false)
    private int minutosDomicilio = AjustesLocalDto.MINUTOS_DOMICILIO;
    /** Codigos postales a los que se reparte, separados por comas; null, a cualquiera. */
    @Column(name = "codigos_postales", length = AjustesLocalDto.MAX_TEXTO_CODIGOS)
    private String codigosPostales;
    /** Si el local tiene el plano de la sala: el administrador lo dibuja y el camarero ve las mesas en el. */
    @ColumnDefault("false")
    @Column(name = "mapa_mesas", nullable = false)
    private boolean mapaMesas;

    /** Facturas simplificadas con registro VERI*FACTU al cobrar cada pedido. */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean facturas;

    /**
     * Si el personal tiene que usar la verificacion en dos pasos para entrar. Con false, cada uno decide en
     * su perfil. No sale en los ajustes publicos: se lee y se cambia con /ajustes/acceso.
     */
    @ColumnDefault("true")
    @Column(name = "dos_pasos_obligatoria", nullable = false)
    private boolean dosPasosObligatoria = true;

    /** Con false, en la app solo se paga con tarjeta. */
    @Column(name = "pago_efectivo", nullable = false)
    private boolean pagoEfectivo;
    /** Con false, el bar cobra con su TPV: BarHub no muestra la caja (modo complemento del TPV). */
    @Column(name = "caja_activa", nullable = false)
    private boolean cajaActiva;
    @Column(name = "pantalla_cocina", nullable = false)
    private boolean pantallaCocina;
    /** Con false, los clientes piden sin cuenta. */
    @Column(name = "cuentas_cliente", nullable = false)
    private boolean cuentasCliente;

    /** #RRGGBB, o null para los colores de serie. */
    @Column(name = "color_principal", length = 7)
    private String colorPrincipal;
    @Column(name = "color_acento", length = 7)
    private String colorAcento;

    // Para el aviso legal de la web del bar
    @Column(length = AjustesLocalDto.MAX_TITULAR)
    private String titular;
    @Column(length = 9)
    private String nif;

    // Imagenes del local (nombre del fichero en la carpeta de subidas): se cambian con /ajustes/imagenes,
    // no con el resto de ajustes. Sin imagen, la web usa las del bar de demostracion
    @Column(length = AjustesLocalDto.MAX_IMAGEN)
    private String logo;
    @Column(name = "foto_carrusel1", length = AjustesLocalDto.MAX_IMAGEN)
    private String fotoCarrusel1;
    @Column(name = "foto_carrusel2", length = AjustesLocalDto.MAX_IMAGEN)
    private String fotoCarrusel2;
    @Column(name = "foto_carrusel3", length = AjustesLocalDto.MAX_IMAGEN)
    private String fotoCarrusel3;
    @Column(name = "foto_interior", length = AjustesLocalDto.MAX_IMAGEN)
    private String fotoInterior;

    @UpdateTimestamp
    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    /** Los del bar de demostracion: lo que se ve mientras el administrador no guarda los suyos. */
    public static AjustesLocal porDefecto() {
        AjustesLocal a = new AjustesLocal();
        a.nombre = "Bar La Avenida";
        a.presentacionEs = "La taberna tradicional de referencia en la Avenida Sinforiano Madroñero. Raciones abundantes, "
                + "tapas caseras recién hechas y el ambiente cercano que buscas. ¡Ven a vivir la verdadera experiencia extremeña!";
        a.presentacionPt = "A taberna tradicional de referência na Avenida Sinforiano Madroñero. Doses generosas, tapas caseiras "
                + "acabadas de fazer e o ambiente acolhedor que procura. Venha viver a verdadeira experiência da Estremadura!";
        a.presentacionEn = "The go-to traditional tavern on Avenida Sinforiano Madroñero. Generous portions, freshly made homemade "
                + "tapas and the friendly atmosphere you are looking for. Come and enjoy the real Extremadura experience!";
        a.horarioEs = "Lun - Dom: 8:00 - 23:30";
        a.horarioPt = "Seg - Dom: 8:00 - 23:30";
        a.horarioEn = "Mon - Sun: 8:00 - 23:30";
        a.direccion = "Av. Sinforiano Madroñero, 13, 06011 Badajoz";
        a.telefono = "924 123 456";
        a.correo = "info@barlaavenida.com";
        a.carrusel = true;
        a.pedidoEnMesa = true;
        a.pedidoRecoger = true;
        a.pedidoDomicilio = true;
        a.domicilioMinimo = new BigDecimal("10.00");
        a.domicilioExigeComida = true;
        a.pagoEfectivo = true;
        a.cajaActiva = true;
        a.pantallaCocina = true;
        a.cuentasCliente = true;
        return a;
    }

    /**
     * Los de un bar en piloto (ver AjustesDelPiloto): solo pedidos, cobrando en efectivo y con el TPV del
     * bar. Sin caja, facturas ni cuentas de cliente, y con la verificacion en dos pasos a eleccion de cada
     * uno. Los datos del bar de demostracion no salen: van textos neutros hasta que se pongan los suyos.
     */
    public static AjustesLocal dePiloto(String nombre) {
        AjustesLocal a = porDefecto();
        a.nombre = nombre;
        a.presentacionEs = "Mira la carta y haz tu pedido desde el móvil.";
        a.presentacionPt = "Veja a ementa e faça o seu pedido pelo telemóvel.";
        a.presentacionEn = "Browse the menu and order from your phone.";
        a.horarioEs = "Consulta el horario en el local";
        a.horarioPt = "Consulte o horário no local";
        a.horarioEn = "Ask at the bar for opening hours";
        a.direccion = "Dirección pendiente de completar";
        a.telefono = null;
        a.correo = null;
        // Sin sus fotos, el carrusel ensenaria las del bar de demostracion
        a.carrusel = false;
        a.pagoEfectivo = true;
        a.cajaActiva = false;
        a.facturas = false;
        a.cuentasCliente = false;
        a.dosPasosObligatoria = false;
        return a;
    }
}
