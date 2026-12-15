import { Component, OnInit, OnDestroy, ChangeDetectionStrategy } from '@angular/core';
import { Router } from '@angular/router';
import { type Subscription, firstValueFrom, interval } from 'rxjs';
import type { Stripe, StripeCardElement, StripeElements } from '@stripe/stripe-js';
import { PedidoService } from '../../admin/pages/pedidos/services/pedido';
import { type ConfiguracionPago, type LineaPago, PagoService } from './pago.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { IdiomaService } from '../../shared/i18n/idioma.service';
import type { Clave } from '../../shared/i18n/textos';
import { type ProductoTraducible, nombreDe } from '../../shared/i18n/producto-idioma';
import { traducirIngrediente } from '../../shared/i18n/ingredientes';
import { type AjustesLocal, AjustesService } from '../../services/ajustes.service';
import { cabeceraTicket, numeroTicket, pieTicket, tituloTicket } from './ticket';
import { claseTipo } from '../../shared/estados';
import { motivoDomicilio, textoMotivoDomicilio } from '../../shared/reglas-domicilio';
import { guardarPedido } from '../seguimiento-pedidos/pedidos-guardados';
import { type Comensal, NOMBRE_COMENSAL_MAXIMO, comensalGuardado, guardarComensal, nombreComensal } from './comensal';
import { DisponibilidadService, type EstadoPedidos } from '../../services/disponibilidad.service';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { funcionActiva } from '../../shared/funciones';
import { FacturaService } from '../facturas/factura.service';
import { descargarPdf, documentoFactura } from '../facturas/documento-factura';

export type TipoPedido = 'MESA' | 'DOMICILIO' | 'RECOGER';

/**
 * Pago ya cobrado cuyo pedido aún no se ha creado (por ejemplo, si se corta la conexión justo después):
 * al volver a intentarlo se usa este pago en vez de cobrar otra vez, si el carrito es el mismo.
 */
const PAGO_PENDIENTE = 'barhub.pagoPendiente';

/** Cada cuánto se rehace la hora estimada mientras el cliente sigue en la página. */
const REFRESCAR_HORA_MS = 30_000;

interface ProductoSeleccionado {
  producto: ProductoTraducible & {
    id: number;
    precio: number;
    /** BEBIDA, TAPA...: para las condiciones de los pedidos a domicilio. */
    tipoProducto?: string | null;
  };
  cantidad: number;
  /** Ingredientes quitados en la carta, en español (como los guarda el servidor). */
  sin?: string[];
  nota?: string;
}

interface PedidoTemporal {
  tipoPedido: TipoPedido;
  idMesa?: number | null;
  /** Número que se ve de la mesa («Mesa 7»), para enseñarlo; al servidor va el id. */
  numeroMesa?: number | string | null;
  /** Token del QR de la mesa (?t= del enlace): el servidor lo pide en los pedidos en mesa de los clientes. */
  tokenMesa?: string | null;
  direccionEnvio?: string | null;
  /** Código postal de la entrega a domicilio, aparte: el servidor lo comprueba con la zona de reparto. */
  codigoPostal?: string | null;
  ubicacionRecogida?: string | null;
  telefonoContacto?: string | null;
  productos: ProductoSeleccionado[];
  precioTotal: number;
}

/** «Sin cebolla, pimiento» y «Nota: poco hecha», para el ticket y la tabla del pedido. */
function detallesDeLinea(item: { sin?: string[]; nota?: string }, traducir: (nombre: string) => string = n => n.toLowerCase()): string[] {
  const textos: string[] = [];
  if (item.sin?.length) {
    textos.push(`Sin ${item.sin.map(traducir).join(', ')}`);
  }
  if (item.nota) {
    textos.push(`Nota: ${item.nota}`);
  }
  return textos;
}

/**
 * El aviso de un pedido que no se ha podido guardar. En efectivo, un 409 es que ahora no se puede pedir
 * así (pausa o fuera del horario de pedidos); con tarjeta, esos códigos son un pago rechazado.
 */
function claveDelError(status: number | undefined, esTarjeta: boolean): Clave {
  if (status === 409 && !esTarjeta) {
    return 'confirmar.toast.cerrado';
  }
  return [402, 403, 409, 503].includes(status ?? 0) ? 'confirmar.toast.pagoRechazado' : 'confirmar.toast.error';
}

@Component({
    selector: 'app-confirmar-pedido',
    templateUrl: './confirmar-pedido.component.html',
    styleUrls: ['./confirmar-pedido.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class ConfirmarPedidoComponent implements OnInit, OnDestroy {
  stripe: Stripe | null = null;
  elements: StripeElements | null = null;
  card: StripeCardElement | null = null;
  cardErrors: string = '';
  configuracionPago: ConfiguracionPago | null = null;
  procesando = false;

  pedidoTemporal: PedidoTemporal | null = null;
  /** Clase con el color del tipo de pedido (tipo-mesa, tipo-recoger o tipo-domicilio). */
  readonly claseTipo = claseTipo;
  metodoPago: string = 'efectivo';
  /** Con tarjeta, el cliente marca que acepta las condiciones de venta (el servidor no cobra sin ello). */
  aceptaCondiciones = false;
  /** Ajustes del local (si acepta efectivo y los datos del ticket): null mientras llegan. */
  ajustes: AjustesLocal | null = null;
  /** Quién pide en la mesa, para la cuenta por comensal (se recuerda en este navegador). */
  comensal: Comensal = comensalGuardado();
  /** Cómo está ahora la forma de pedir elegida (para el tiempo estimado); null mientras llega. */
  estadoPedidos: EstadoPedidos | null = null;
  readonly nombreComensalMaximo = NOMBRE_COMENSAL_MAXIMO;
  /** La hora de ahora para calcular la estimada; se pone al día cada {@link REFRESCAR_HORA_MS}. */
  ahora = Date.now();
  private reloj?: Subscription;

  showToast = false;
  toastMessage = '';
  toastType: 'success' | 'error' | 'info' = 'info';

  constructor(
    private readonly pedidoService: PedidoService,
    private readonly router: Router,
    private readonly idiomas: IdiomaService,
    private readonly pagos: PagoService,
    private readonly avisos: AvisoService,
    private readonly ajustesService: AjustesService,
    private readonly disponibilidad: DisponibilidadService,
    private readonly facturas: FacturaService,
    private readonly codigoQr: CodigoQrService
  ) {}

  ngOnInit() {
    const pedidoData = localStorage.getItem('pedidoTemporal');
    if (pedidoData) {
      this.pedidoTemporal = JSON.parse(pedidoData);
    } else {
      void this.router.navigate(['/carta']);
      return;
    }

    // Si el servidor no tiene claves de Stripe, solo se ofrece el efectivo
    this.pagos.configuracion().subscribe({
      next: configuracion => {
        this.configuracionPago = configuracion;
        this.elegirPagoSegunElLocal();
      },
      error: () => this.configuracionPago = { tarjeta: false, clavePublica: null, pruebas: true }
    });

    this.ajustesService.obtener().subscribe({
      next: ajustes => {
        this.ajustes = ajustes;
        this.elegirPagoSegunElLocal();
      },
      error: err => console.error('Error cargando los ajustes del local:', err)
    });

    this.disponibilidad.estados().subscribe({
      next: estados => this.estadoPedidos = estados.find(e => e.tipo === this.pedidoTemporal?.tipoPedido) ?? null,
      error: () => undefined
    });

    this.reloj = interval(REFRESCAR_HORA_MS).subscribe(() => this.ahora = Date.now());
  }

  ngOnDestroy(): void {
    this.reloj?.unsubscribe();
  }

  /** Minutos que se tarda ahora en esta forma de pedir; null si el local no da estimación. */
  get tiempoEstimado(): number | null {
    return this.estadoPedidos?.abierto ? this.estadoPedidos.minutos ?? null : null;
  }

  /** A qué hora estará el pedido si se pide ahora («15:20»); null si el local no da estimación. */
  get horaEstimada(): string | null {
    const minutos = this.tiempoEstimado;
    return minutos ? this.idiomas.fecha(this.ahora + minutos * 60_000, { hour: '2-digit', minute: '2-digit' }) : null;
  }

  get esMesa(): boolean {
    return this.pedidoTemporal?.tipoPedido === 'MESA';
  }

  /** En la mesa, si el local separa la cuenta por comensal, se pide el nombre (opcional). */
  get pideNombre(): boolean {
    return this.esMesa && this.ajustes?.cuentaPorComensal !== false;
  }

  get tarjetaDisponible(): boolean {
    return !!this.configuracionPago?.tarjeta && !!this.configuracionPago.clavePublica;
  }

  /** false si el local solo acepta el pago con tarjeta en la app (ajustes del local). */
  get efectivoPermitido(): boolean {
    return this.ajustes?.pagoEfectivo !== false;
  }

  /** Solo tarjeta, pero el servidor no puede cobrar con tarjeta: no hay forma de pagar. */
  get sinFormaDePago(): boolean {
    return !this.efectivoPermitido && !!this.configuracionPago && !this.tarjetaDisponible;
  }

  /** Si el local no acepta efectivo, la tarjeta queda elegida (y se prepara en cuanto se puede). */
  private elegirPagoSegunElLocal(): void {
    if (this.efectivoPermitido) {
      return;
    }
    this.metodoPago = 'tarjeta';
    void this.onTarjetaSelected();
  }

  showToastMessage(message: string, type: 'success' | 'error' | 'info' = 'info') {
    this.toastMessage = message;
    this.toastType = type;
    this.showToast = true;
    setTimeout(() => this.showToast = false, 3000);
  }

  calcularTotal(): number {
    if (!this.pedidoTemporal) return 0;
    return this.pedidoTemporal.productos.reduce(
      (total, item) => total + (item.producto.precio * item.cantidad),
      0
    );
  }

  async onTarjetaSelected(): Promise<void> {
    if (this.metodoPago !== 'tarjeta' || !this.tarjetaDisponible || this.card) {
      return;
    }
    try {
      this.stripe ??= await this.pagos.cargarStripe(this.configuracionPago!.clavePublica!);
    } catch (error) {
      console.error('No se pudo cargar Stripe', error);
    }
    if (!this.stripe) {
      this.cardErrors = this.idiomas.t('confirmar.tarjetaNoDisponible');
      return;
    }
    // El contenedor aparece al elegir tarjeta: se espera a que Angular lo pinte
    setTimeout(() => {
      if (!this.stripe || this.card) return;
      // Los textos y errores de Stripe, en el idioma elegido
      this.elements = this.stripe.elements({ locale: this.idiomas.idioma() });
      this.card = this.elements.create('card', {
        hidePostalCode: true,
        style: {
          base: {
            fontSize: '16px',
            color: '#0A2342',
            '::placeholder': { color: '#7DA7D9' }
          }
        }
      });
      this.card.mount('#card-element');
      this.card.on('change', event => {
        this.cardErrors = event.error?.message || '';
      });
    }, 50);
  }

  async finalizarPedido(): Promise<void> {
    if (!this.pedidoTemporal || this.procesando) return;
    if (this.sinFormaDePago || (this.metodoPago !== 'tarjeta' && !this.efectivoPermitido)) {
      this.showToastMessage(this.idiomas.t('confirmar.sinFormaDePago'), 'error');
      return;
    }

    // 1. Validar requerimiento de MESA si el pedido es en local/mesa
    if (this.pedidoTemporal.tipoPedido === 'MESA' && !this.pedidoTemporal.idMesa) {
      this.showToastMessage(this.idiomas.t('confirmar.toast.mesa'), 'error');
      return;
    }

    // 2. Las condiciones del local a domicilio (mínimo, no solo bebidas), antes de cobrar nada
    const avisoDomicilio = this.pedidoTemporal.tipoPedido === 'DOMICILIO'
      ? textoMotivoDomicilio(motivoDomicilio(this.ajustes, this.pedidoTemporal.productos), this.idiomas)
      : null;
    if (avisoDomicilio) {
      this.showToastMessage(avisoDomicilio, 'error');
      return;
    }

    if (this.metodoPago?.toLowerCase() === 'tarjeta' && !this.aceptaCondiciones) {
      this.showToastMessage(this.idiomas.t('confirmar.condiciones.falta'), 'error');
      return;
    }

    this.procesando = true;
    let pagoId: string | null = null;
    if (this.metodoPago?.toLowerCase() === 'tarjeta') {
      pagoId = await this.pagarConTarjeta();
      if (!pagoId) {
        this.procesando = false;
        return;
      }
    }
    this.procesarPedido(pagoId);
  }

  /** Las líneas que se pagan: producto y cantidad. El precio lo pone el servidor. */
  private lineasDePago(): LineaPago[] {
    return (this.pedidoTemporal?.productos ?? []).map(item => ({ id_producto: item.producto.id, cantidad: item.cantidad }));
  }

  /** Identifica el carrito, para no reutilizar un pago cobrado con otros productos. */
  private carritoDelPago(): string {
    return this.lineasDePago().map(l => `${l.id_producto}x${l.cantidad}`).sort((a, b) => a.localeCompare(b)).join(',');
  }

  /**
   * Cobra con la tarjeta y devuelve el id del pago, o null si no se ha cobrado. Si ya hay un pago
   * cobrado para este mismo carrito (el pedido no llegó a crearse), lo reutiliza.
   */
  private async pagarConTarjeta(): Promise<string | null> {
    const carrito = this.carritoDelPago();
    const pendiente = this.pagoPendiente();
    if (pendiente?.carrito === carrito) {
      return pendiente.pagoId;
    }
    if (!this.stripe || !this.card) {
      this.showToastMessage(this.idiomas.t('confirmar.toast.tarjeta'), 'error');
      return null;
    }
    try {
      const intento = await firstValueFrom(this.pagos.crearIntento(this.lineasDePago(), this.pedidoTemporal?.tipoPedido,
        this.pedidoTemporal?.tipoPedido === 'DOMICILIO' ? this.pedidoTemporal.codigoPostal ?? null : null));
      const resultado = await this.stripe.confirmCardPayment(intento.clientSecret, { payment_method: { card: this.card } });
      if (resultado.error) {
        // El mensaje de Stripe ya viene en el idioma elegido (tarjeta rechazada, sin fondos...)
        this.cardErrors = resultado.error.message ?? '';
        this.showToastMessage(this.idiomas.t('confirmar.toast.pago'), 'error');
        return null;
      }
      if (resultado.paymentIntent?.status !== 'succeeded') {
        this.showToastMessage(this.idiomas.t('confirmar.toast.pago'), 'error');
        return null;
      }
      const pagoId = resultado.paymentIntent.id;
      try {
        localStorage.setItem(PAGO_PENDIENTE, JSON.stringify({ pagoId, carrito }));
      } catch {
        // Sin almacenamiento se sigue: solo se pierde el reintento sin volver a cobrar
      }
      return pagoId;
    } catch (err: any) {
      this.showToastMessage(this.idiomas.delServidor(err?.error?.message, 'confirmar.toast.pago'), 'error');
      return null;
    }
  }

  private pagoPendiente(): { pagoId: string; carrito: string } | null {
    try {
      const guardado = JSON.parse(localStorage.getItem(PAGO_PENDIENTE) ?? 'null');
      return guardado && typeof guardado.pagoId === 'string' && typeof guardado.carrito === 'string' ? guardado : null;
    } catch {
      return null;
    }
  }

  private olvidarPagoPendiente(): void {
    try {
      localStorage.removeItem(PAGO_PENDIENTE);
    } catch {
      // Nada que hacer
    }
  }

  private procesarPedido(pagoId: string | null) {
    if (!this.pedidoTemporal) return;

    const esTarjeta = this.metodoPago?.toLowerCase() === 'tarjeta';
    const tipo = this.pedidoTemporal.tipoPedido; // 'MESA', 'DOMICILIO' o 'RECOGER'
  
    // 2. Gestión de idMesa según el tipo de pedido
    // Si es RECOGER, le pasamos la mesa o un valor por defecto si el backend lo requiere obligatoriamente
    let mesaId: number | null = null;
    if (tipo === 'MESA') {
      mesaId = Number(this.pedidoTemporal.idMesa);
    } else if (tipo === 'RECOGER') {
      // Si tu backend requiere un idMesa obligatorio para pedidos que no son a domicilio,
      // usamos la mesa asignada o 0 / 1 como identificador de barra/recogida
      mesaId = this.pedidoTemporal.idMesa ? Number(this.pedidoTemporal.idMesa) : 0;
    }
  
    const direccion = tipo === 'DOMICILIO' ? (this.pedidoTemporal.direccionEnvio || 'Dirección no indicada') : null;
    const telefono = this.pedidoTemporal.telefonoContacto || '000000000';
  
    const nombre = this.pideNombre ? nombreComensal(this.comensal.nombre) : '';
    const dtoPayload = {
      // Enviar en camelCase (Spring Boot)
      idMesa: mesaId,
      tipoPedido: tipo,
      direccionEnvio: direccion,
      telefonoContacto: telefono,
      metodoPago: esTarjeta ? 'TARJETA' : 'EFECTIVO',
      estado: 'PENDIENTE',
      estadoPago: 'PENDIENTE',
      precioTotal: Number(this.calcularTotal()),
  
      // Enviar en snake_case
      id_mesa: mesaId,
      tipo_pedido: tipo,
      direccion_envio: direccion,
      telefono_contacto: telefono,
      metodo_pago: esTarjeta ? 'TARJETA' : 'EFECTIVO',
      estado_pago: 'PENDIENTE',
      precio_total: Number(this.calcularTotal()),
      // El servidor comprueba este pago en Stripe antes de dar el pedido por pagado
      pago_id: pagoId,
      token_mesa: tipo === 'MESA' ? (this.pedidoTemporal.tokenMesa ?? null) : null,
      codigo_postal: tipo === 'DOMICILIO' ? (this.pedidoTemporal.codigoPostal ?? null) : null,
      // Para la cuenta de la mesa por comensal: su nombre y el id de este navegador
      comensal: nombre || null,
      comensal_id: nombre ? this.comensal.id : null,
  
      detalles: this.pedidoTemporal.productos.map(item => ({
        idProducto: item.producto.id,
        id_producto: item.producto.id,
        cantidad: item.cantidad,
        precioUnitario: item.producto.precio,
        precio_unitario: item.producto.precio,
        sin: item.sin ?? [],
        nota: item.nota || null
      }))
    };
  
    this.pedidoService.postCrearSeguro(dtoPayload).subscribe({
      next: (res) => {
        this.procesando = false;
        this.olvidarPagoPendiente();

        const idPedidoCreado = res.id || 1;
        if (nombre) {
          guardarComensal({ id: this.comensal.id, nombre });
        }
        // El enlace de seguimiento, en este navegador: sin cuenta, así se sigue y se cancela
        if (res.token_seguimiento) {
          guardarPedido(Number(res.id), res.token_seguimiento);
        }
        const total = this.calcularTotal();
        // El ticket no se descarga solo: el aviso del pedido hecho trae el botón para quien lo quiera
        localStorage.removeItem('pedidoTemporal');
        this.mostrarPedidoHecho(idPedidoCreado, esTarjeta, total, res.hora_estimada ?? null, res.token_seguimiento ?? null);
      },
      error: (err) => {
        this.procesando = false;
        // Rechazado por el pago (no vale, ya tiene pedido o se ha devuelto): el siguiente intento cobra de nuevo.
        // Si es otro error (conexión, servidor), el pago se guarda para no cobrar dos veces
        if ([402, 403, 409].includes(err?.status)) {
          this.olvidarPagoPendiente();
        }
        console.error('Error al guardar el pedido:', err);
        const clave = claveDelError(err?.status, esTarjeta);
        this.showToastMessage(this.idiomas.delServidor(err?.error?.message, clave), 'error');
      }
    });
  }

  get tipoPedidoDomicilio(): boolean {
    return this.pedidoTemporal?.tipoPedido === 'DOMICILIO';
  }

  get tipoPedidoRecoger(): boolean {
    return this.pedidoTemporal?.tipoPedido === 'RECOGER';
  }

  /**
   * Pedido hecho: numero, total, el acceso a su seguimiento y el ticket en PDF, que solo se descarga si
   * el cliente lo pide (el dialogo sigue abierto). Al cerrar, a la carta.
   */
  private mostrarPedidoHecho(id: number, conTarjeta: boolean, total: number, horaEstimada: string | null,
                             token: string | null): void {
    const irA = (ruta: string) => () => void this.router.navigate([ruta]);
    // Con o sin cuenta: sin ella, el seguimiento lee los pedidos guardados en este navegador
    const acciones = [
      { texto: this.idiomas.t('confirmar.exito.seguir'), primaria: true, alPulsar: irA('/seguimiento-pedidos') },
      {
        texto: this.idiomas.t('confirmar.exito.ticket'), icono: 'bi-download', sinCerrar: true,
        alPulsar: () => void this.descargarTicket(id, conTarjeta, token)
      },
      { texto: this.idiomas.t('confirmar.volver'), alPulsar: irA('/carta') }
    ];
    this.avisos.exito({
      titulo: this.idiomas.t('confirmar.toast.exito'),
      mensaje: this.idiomas.t(conTarjeta ? 'confirmar.exito.tarjeta' : 'confirmar.exito.efectivo'),
      detalles: [
        { etiqueta: this.idiomas.t('confirmar.exito.numero'), valor: numeroTicket(id) },
        { etiqueta: this.idiomas.t('confirmar.exito.total'), valor: this.idiomas.precio(total) },
        // A qué hora debería estar listo (o llegar), si el local da estimación
        ...(horaEstimada ? [{
          etiqueta: this.idiomas.t('confirmar.exito.horaEstimada'),
          valor: this.idiomas.fecha(horaEstimada, { hour: '2-digit', minute: '2-digit' })
        }] : [])
      ],
      acciones,
      alCerrar: irA('/carta')
    });
  }

  cancelarPedido() {
    this.avisos.error({
      titulo: this.idiomas.t('confirmar.preguntaCancelar'),
      acciones: [
        { texto: this.idiomas.t('dialogo.cancelar') },
        {
          texto: this.idiomas.t('confirmar.cancelar'), primaria: true, alPulsar: () => {
            localStorage.removeItem('pedidoTemporal');
            void this.router.navigate(['/carta']);
          }
        }
      ]
    });
  }

  /** Nombre del producto en el idioma elegido (el ticket en PDF lo lleva en español). */
  nombreProducto(producto: ProductoTraducible): string {
    return nombreDe(producto, this.idiomas.idioma());
  }

  /** «Sin cebolla, pimiento» en el idioma del cliente; vacío si no se quita nada. */
  sinTexto(item: ProductoSeleccionado): string {
    if (!item.sin?.length) {
      return '';
    }
    const idioma = this.idiomas.idioma();
    return this.idiomas.t('linea.sin', { ingredientes: item.sin.map(n => traducirIngrediente(n, idioma).toLowerCase()).join(', ') });
  }

  /**
   * Pagado con tarjeta y con las facturas encendidas, el pedido ya tiene su factura simplificada: se
   * descarga esa, con su número y el QR de Hacienda. Si no la hay (o no llega), el ticket de siempre.
   */
  async descargarTicket(pedidoId: number, conTarjeta: boolean, token: string | null): Promise<void> {
    if (conTarjeta && funcionActiva(this.ajustes, 'facturas')) {
      try {
        const facturas = await firstValueFrom(this.facturas.delPedido(pedidoId, token));
        const factura = facturas.filter(f => f.tipoFactura === 'F2' && !f.anulada).at(-1);
        if (factura) {
          const qr = await this.codigoQr.comoImagen(factura.qr, 280);
          await this.guardarPdf(documentoFactura(factura, qr, this.ajustes), `factura_${factura.numSerie}.pdf`);
          return;
        }
      } catch (error) {
        console.error('No se pudo descargar la factura; va el ticket', error);
      }
    }
    this.generarTicketPDF(pedidoId);
  }

  /** Descarga el PDF (aparte, para que las pruebas no carguen pdfmake). */
  guardarPdf(documento: unknown, nombreArchivo: string): Promise<void> {
    return descargarPdf(documento, nombreArchivo);
  }

  /** El ticket sale siempre en español: es un documento del bar. */
  generarTicketPDF(pedidoId: number) {
    if (!this.pedidoTemporal) return;

    const productosFormatted = this.pedidoTemporal.productos.flatMap(item => [
      [
        { text: `${item.cantidad}x ${item.producto.nombre}`, fontSize: 8, bold: true },
        { text: (item.producto.precio * item.cantidad).toFixed(2) + ' €', alignment: 'right', fontSize: 8 }
      ],
      // Lo que se ha quitado y la nota, debajo del producto (en español, como el resto del ticket)
      ...detallesDeLinea(item).map(texto => [{ text: texto, fontSize: 7, margin: [6, 0, 0, 0] }, { text: '' }])
    ]);

    let infoPedidoTexto = `MESA: #${this.pedidoTemporal.idMesa}`;
    if (this.tipoPedidoDomicilio) {
      infoPedidoTexto = `ENTREGA A DOMICILIO\n${this.pedidoTemporal.direccionEnvio || ''}\nTel: ${this.pedidoTemporal.telefonoContacto || ''}`;
    } else if (this.tipoPedidoRecoger) {
      infoPedidoTexto = `PARA RECOGER EN EL LOCAL\nTel: ${this.pedidoTemporal.telefonoContacto || ''}`;
    }

    const fechaActual = new Date();
    const fechaStr = fechaActual.toLocaleDateString('es-ES') + ' ' + fechaActual.toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' });

    const docDefinition: any = {
      pageSize: {
        width: 226.77,
        height: 'auto'
      },
      pageMargins: [12, 12, 12, 12],
      content: [
        ...cabeceraTicket(this.ajustes).map((linea, i) => ({ text: linea, style: i === 0 ? 'header' : 'subtext' })),

        { text: '---------------------------------------------------', style: 'divider' },

        ...tituloTicket(this.ajustes).map((linea, i) => ({ text: linea, style: i === 0 ? 'ticketTitle' : 'subtext' })),
        { text: `Nº: ${numeroTicket(pedidoId)}`, style: 'ticketNum' },
        { text: `Fecha: ${fechaStr}`, style: 'subtext' },

        { text: '---------------------------------------------------', style: 'divider' },

        {
          text: infoPedidoTexto,
          style: 'tipoPedido'
        },

        { text: '---------------------------------------------------', style: 'divider' },

        // Lista de productos compacta
        {
          table: {
            widths: ['*', 'auto'],
            body: [
              ...productosFormatted
            ]
          },
          layout: 'noBorders'
        },

        { text: '---------------------------------------------------', style: 'divider' },

        // Totales
        {
          columns: [
            { text: 'TOTAL:', style: 'totalLabel', width: '*' },
            { text: this.calcularTotal().toFixed(2) + ' €', style: 'totalValue', width: 'auto' }
          ]
        },
        { text: `(IVA Incluido)`, style: 'ivaText' },
        { text: `Pago: ${this.metodoPago.toUpperCase()}`, style: 'subtext', margin: [0, 4, 0, 0] },

        { text: '---------------------------------------------------', style: 'divider' },

        { text: '¡Gracias por su visita!', style: 'footer' },
        ...pieTicket(this.ajustes).map(linea => ({ text: linea, style: 'footerSub' }))
      ],
      styles: {
        header: { fontSize: 13, bold: true, alignment: 'center', margin: [0, 0, 0, 2] },
        subtext: { fontSize: 7, alignment: 'center', color: '#333333' },
        divider: { fontSize: 8, alignment: 'center', margin: [0, 2, 0, 2], color: '#666666' },
        ticketTitle: { fontSize: 9, bold: true, alignment: 'center' },
        ticketNum: { fontSize: 10, bold: true, alignment: 'center' },
        tipoPedido: { fontSize: 8, bold: true, alignment: 'center', margin: [0, 2, 0, 2] },
        totalLabel: { fontSize: 11, bold: true },
        totalValue: { fontSize: 11, bold: true, alignment: 'right' },
        ivaText: { fontSize: 6, alignment: 'right', italic: true, color: '#555555' },
        footer: { fontSize: 8, bold: true, alignment: 'center', margin: [0, 6, 0, 0] },
        footerSub: { fontSize: 7, alignment: 'center', color: '#555555' }
      }
    };

    void this.descargarPdf(docDefinition, `ticket_BarHub_BH-${pedidoId}.pdf`);
  }

  /**
   * pdfmake y sus fuentes pesan cerca de 2 MB: se cargan solo al generar el ticket, no al abrir la web.
   * Son modulos CommonJS; con el builder de esbuild el contenido llega en `default`.
   */
  private async descargarPdf(docDefinition: unknown, nombreArchivo: string): Promise<void> {
    try {
      const [moduloPdf, moduloFuentes] = await Promise.all([
        import('pdfmake/build/pdfmake'),
        import('pdfmake/build/vfs_fonts')
      ]);
      const pdfMake: any = (moduloPdf as any).default ?? moduloPdf;
      const fuentes: any = (moduloFuentes as any).default ?? moduloFuentes;
      pdfMake.addVirtualFileSystem(fuentes);
      pdfMake.createPdf(docDefinition).download(nombreArchivo);
    } catch (error) {
      console.error('No se pudo generar el ticket en PDF', error);
      this.showToastMessage(this.idiomas.t('confirmar.toast.pdf'), 'error');
    }
  }
}