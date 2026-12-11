import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { EMPTY, Subject, from } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { MesaService } from '../../admin/pages/mesas/services/mesa';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { Mesa } from '../../admin/pages/mesas/interface/mesa';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AuthService } from '../../auth/auth.service';
import { CuentaMesa, CuentaService, ComensalCuenta, MetodoCobro, PedidoCuenta, partesIguales } from '../../admin/pages/mesas/services/cuenta';

/** Nota de la reserva: como en el servidor. */
const NOTA_RESERVA_MAXIMA = 40;

@Component({
    selector: 'app-gestionar-mesas-empleado',
    templateUrl: './gestionar-mesas-empleado.component.html',
    styleUrls: ['./gestionar-mesas-empleado.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class GestionarMesasEmpleadoComponent implements OnInit, OnDestroy {
  mesas: Mesa[] = [];
  mesaSeleccionadaQr: Mesa | null = null;
  /** Imagen del QR de la mesa abierta (se dibuja en el navegador, sin servicios de fuera). */
  qrImagen = '';
  qrError = false;
  /** Enlace que lleva el QR abierto (con el token de la mesa). */
  urlQr = '';
  /** El administrador puede pedir un QR nuevo; se confirma antes, porque el impreso deja de valer. */
  confirmarRenovar = false;
  renovando = false;

  estados = [
    { value: 'disponible', label: 'Disponible', icon: 'event_available', classBadge: 'badge-disponible' },
    { value: 'ocupada', label: 'Ocupada', icon: 'table_restaurant', classBadge: 'badge-ocupada' },
    { value: 'reservada', label: 'Reservada', icon: 'event_note', classBadge: 'badge-reservada' }
  ];
  /** Los botones de la tarjeta: Ocupada no se pone a mano, la pone la cuenta de la mesa. */
  readonly estadosAMano = this.estados.filter(e => e.value !== 'ocupada');
  readonly notaReservaMaxima = NOTA_RESERVA_MAXIMA;

  /** Mesa que se está reservando (se pide la nota antes de guardar). */
  reservando: Mesa | null = null;
  notaReserva = '';

  /** Cuenta abierta en el panel, y su mesa. */
  cuenta: CuentaMesa | null = null;
  mesaCuenta: Mesa | null = null;
  /** Mientras se cobra, se cierra o se mueve: los botones no se pulsan dos veces. */
  trabajando = false;
  confirmarCierre = false;
  /** Para la calculadora de partes iguales. */
  personas = 2;
  /** Mesa libre a la que pasar la cuenta. */
  moverA: number | null = null;

  constructor(
    private readonly mesaService: MesaService,
    private readonly codigoQr: CodigoQrService,
    private readonly cdr: ChangeDetectorRef,
    private readonly tiempoReal: TiempoRealService,
    private readonly avisos: AvisoService,
    private readonly auth: AuthService,
    private readonly cuentas: CuentaService
  ) {}

  get esAdmin(): boolean {
    return this.auth.hasRole(['ROLE_ADMIN']);
  }

  private readonly destroy$ = new Subject<void>();

  /** Se recarga cuando otro empleado cambia una mesa (aviso del servidor) y, sin conexión, cada 5 s. */
  ngOnInit() {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.mesaService.get().pipe(catchError(err => {
        console.error('Error al cargar mesas:', err);
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe(data => {
      this.ponerMesas(data);
      // La cuenta abierta en el panel también cambia (un pedido nuevo, un cobro desde otro móvil)
      if (this.mesaCuenta) {
        this.recargarCuenta();
      }
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private ponerMesas(data: Mesa[]): void {
    this.mesas = data.map((m) => ({ ...m, estado: String(m.estado).toLowerCase() }));
    this.cdr.markForCheck();
  }

  getCountByEstado(estadoNombre: string): number {
    if (!this.mesas) return 0;
    return this.mesas.filter(m => String(m.estado).toUpperCase() === estadoNombre.toUpperCase()).length;
  }

  cargarMesas() {
    this.mesaService.get().subscribe({
      next: (data) => this.ponerMesas(data),
      error: (err) => console.error('Error al cargar mesas:', err)
    });
  }

  /**
   * Botones de la tarjeta: Reservada pide antes la nota de la reserva; Disponible quita la reserva. Una
   * mesa ocupada (con la cuenta abierta) no se toca desde aquí: se libera al cerrar su cuenta.
   */
  setEstado(mesa: Mesa, estado: string) {
    if (mesa.estado === estado || mesa.id == null || mesa.estado === 'ocupada') return;
    if (estado === 'reservada') {
      this.reservando = mesa;
      this.notaReserva = '';
      return;
    }
    this.guardarEstado(mesa, estado, null);
  }

  confirmarReserva(): void {
    const mesa = this.reservando;
    if (!mesa) return;
    const nota = this.notaReserva.trim().slice(0, NOTA_RESERVA_MAXIMA);
    this.reservando = null;
    this.guardarEstado(mesa, 'reservada', nota || null);
  }

  cancelarReserva(): void {
    this.reservando = null;
  }

  private guardarEstado(mesa: Mesa, estado: string, nota: string | null): void {
    this.mesaService.cambiarEstado(mesa.id ?? 0, estado, nota).subscribe({
      next: () => {
        mesa.estado = estado;
        mesa.nota_reserva = nota;
        this.cdr.markForCheck();
        const etiqueta = this.estados.find(e => e.value === String(estado).toLowerCase())?.label ?? estado;
        this.avisos.flotante(`Mesa ${mesa.codigoqr || mesa.id}: ${etiqueta}`);
      },
      error: (err) => {
        console.error('Detalle del error del backend:', err);
        this.avisos.flotante(err?.error?.message || 'No se ha podido cambiar el estado de la mesa. Inténtalo de nuevo.', 'error');
      }
    });
  }

  // ---------- Cuenta de la mesa ----------

  verCuenta(mesa: Mesa): void {
    this.mesaCuenta = mesa;
    this.cuenta = null;
    this.confirmarCierre = false;
    this.moverA = null;
    this.recargarCuenta();
  }

  cerrarPanelCuenta(): void {
    this.mesaCuenta = null;
    this.cuenta = null;
    this.confirmarCierre = false;
  }

  private recargarCuenta(): void {
    const mesa = this.mesaCuenta;
    if (!mesa) return;
    this.cuentas.deMesa(mesa.id ?? 0).subscribe({
      next: cuenta => {
        if (this.mesaCuenta === mesa) {
          this.cuenta = cuenta;
          this.personas = Math.max(this.personas, 1);
          this.cdr.markForCheck();
        }
      },
      error: err => {
        if (this.mesaCuenta !== mesa) return;
        // Sin cuenta abierta (otro empleado la ha cerrado o movido): el panel se cierra
        this.avisos.flotante(err?.status === 404
          ? `La mesa ${mesa.codigoqr || mesa.id} no tiene la cuenta abierta.`
          : 'No se ha podido cargar la cuenta. Inténtalo de nuevo.', err?.status === 404 ? 'info' : 'error');
        this.cerrarPanelCuenta();
        this.cdr.markForCheck();
      }
    });
  }

  /** Cobra todo lo pendiente o, con un comensal, solo lo suyo. */
  cobrar(metodo: MetodoCobro, comensal: ComensalCuenta | null = null): void {
    const cuenta = this.cuenta;
    if (!cuenta || this.trabajando) return;
    this.trabajando = true;
    this.cuentas.cobrar(cuenta.id, metodo, comensal ? comensal.clave : null).subscribe({
      next: nueva => {
        const importe = comensal ? comensal.pendiente : cuenta.pendiente;
        this.terminar(nueva);
        const quien = comensal ? ` de ${comensal.nombre ?? 'la mesa'}` : '';
        const como = metodo === 'DATAFONO' ? 'con el datáfono' : 'en efectivo';
        this.avisos.flotante(`Cobrado${quien}: ${this.euros(importe)} ${como}`);
      },
      error: err => this.fallo(err, 'No se ha podido cobrar. Inténtalo de nuevo.')
    });
  }

  cerrarCuenta(): void {
    const cuenta = this.cuenta;
    if (!cuenta || this.trabajando) return;
    this.trabajando = true;
    this.cuentas.cerrar(cuenta.id).subscribe({
      next: () => {
        this.trabajando = false;
        this.avisos.flotante(`Cuenta cerrada: la mesa ${cuenta.mesa} queda libre`);
        const mesa = this.mesas.find(m => m.id === cuenta.mesaId);
        if (mesa) mesa.estado = 'disponible';
        this.cerrarPanelCuenta();
        this.cdr.markForCheck();
      },
      error: err => this.fallo(err, 'No se ha podido cerrar la cuenta. Inténtalo de nuevo.')
    });
  }

  moverCuenta(): void {
    const cuenta = this.cuenta;
    const destino = this.mesas.find(m => m.id === Number(this.moverA));
    if (!cuenta || !destino || this.trabajando) return;
    this.trabajando = true;
    this.cuentas.mover(cuenta.id, destino.id ?? 0).subscribe({
      next: nueva => {
        const origen = this.mesas.find(m => m.id === cuenta.mesaId);
        if (origen) origen.estado = 'disponible';
        destino.estado = 'ocupada';
        this.mesaCuenta = destino;
        this.moverA = null;
        this.terminar(nueva);
        this.avisos.flotante(`Cuenta pasada a la mesa ${destino.codigoqr || destino.id}`);
      },
      error: err => this.fallo(err, 'No se ha podido pasar la cuenta. Inténtalo de nuevo.')
    });
  }

  private terminar(cuenta: CuentaMesa): void {
    this.trabajando = false;
    this.confirmarCierre = false;
    this.cuenta = cuenta;
    this.cdr.markForCheck();
  }

  private fallo(err: any, porDefecto: string): void {
    this.trabajando = false;
    this.confirmarCierre = false;
    this.avisos.flotante(err?.error?.message || porDefecto, 'error');
    this.recargarCuenta();
    this.cdr.markForCheck();
  }

  /** Mesas a las que se puede pasar la cuenta: las libres. */
  get mesasLibres(): Mesa[] {
    return this.mesas.filter(m => m.estado === 'disponible' && m.id !== this.cuenta?.mesaId);
  }

  /** Lo pendiente a partes iguales entre las personas indicadas. */
  get partes(): number[] {
    return this.cuenta ? partesIguales(this.cuenta.pendiente, this.personas) : [];
  }

  /** Los pedidos de un comensal, sin los cancelados (esos se ven abajo, en «Cancelados»). */
  pedidosDe(comensal: ComensalCuenta): PedidoCuenta[] {
    return (this.cuenta?.pedidos ?? []).filter(p => comensal.pedidos.includes(p.id));
  }

  get pedidosActivos(): PedidoCuenta[] {
    return (this.cuenta?.pedidos ?? []).filter(p => p.estado !== 'CANCELADO');
  }

  get pedidosCancelados(): PedidoCuenta[] {
    return (this.cuenta?.pedidos ?? []).filter(p => p.estado === 'CANCELADO');
  }

  /** Cobrado ya (con tarjeta al pedir, o desde aquí) o pendiente de cobrar al final. */
  cobrado(pedido: PedidoCuenta): boolean {
    return pedido.estado_pago === 'COMPLETADO';
  }

  formaDePago(pedido: PedidoCuenta): string {
    if (!this.cobrado(pedido)) return 'A la cuenta';
    return String(pedido.metodo_pago).toLowerCase() === 'tarjeta' ? 'Tarjeta' : 'Efectivo';
  }

  private euros(importe: number): string {
    return new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' }).format(importe);
  }

  getIconForEstado(estado: string): string {
    const found = this.estados.find((e) => e.value === estado);
    return found ? found.icon : 'table_bar';
  }

  getLabelForEstado(estado: string): string {
    const found = this.estados.find((e) => e.value === estado);
    return found ? found.label : estado;
  }

  getBadgeClass(estado: string): string {
    const found = this.estados.find((e) => e.value === estado);
    return found ? found.classBadge : 'bg-secondary';
  }

  verQr(mesa: Mesa) {
    this.mesaSeleccionadaQr = mesa;
    this.qrImagen = '';
    this.qrError = false;
    this.urlQr = '';
    this.confirmarRenovar = false;
    // El token de la mesa solo lo da el servidor al personal; con el se dibuja el QR en el navegador
    this.mesaService.qr(mesa.id ?? 0).pipe(
      switchMap(qr => {
        const url = this.urlCarta(mesa, qr.token);
        return from(this.codigoQr.comoImagen(url, 320).then(imagen => ({ url, imagen })));
      }),
      takeUntil(this.destroy$)
    ).subscribe({
      next: ({ url, imagen }) => {
        if (this.mesaSeleccionadaQr === mesa) {
          this.urlQr = url;
          this.qrImagen = imagen;
          this.cdr.markForCheck();
        }
      },
      error: () => {
        if (this.mesaSeleccionadaQr === mesa) {
          this.qrError = true;
          this.cdr.markForCheck();
        }
      }
    });
  }

  /** Pide un token nuevo para el QR abierto y lo vuelve a dibujar. */
  renovarQr() {
    const mesa = this.mesaSeleccionadaQr;
    if (!mesa || this.renovando) {
      return;
    }
    this.renovando = true;
    this.mesaService.renovarQr(mesa.id ?? 0).subscribe({
      next: () => {
        this.renovando = false;
        this.avisos.flotante(`QR nuevo para la mesa ${mesa.codigoqr || mesa.id}: imprime este, el anterior ya no vale`);
        this.verQr(mesa);
      },
      error: () => {
        this.renovando = false;
        this.avisos.flotante('No se pudo renovar el QR. Inténtalo de nuevo.');
        this.cdr.markForCheck();
      }
    });
  }

  cerrarModalQr() {
    this.mesaSeleccionadaQr = null;
    this.qrImagen = '';
    this.urlQr = '';
    this.confirmarRenovar = false;
  }

  /**
   * La carta de esta web con la mesa puesta y su token. Va el id de la mesa, que es lo que lee la
   * carta (el codigo impreso, QR001..., es solo una etiqueta), y el token, que el servidor comprueba
   * al pedir. La direccion sale de donde se abre la web, asi que vale igual en local que en produccion.
   */
  urlCarta(mesa: Mesa, token: string): string {
    return `${location.origin}/carta?mesa=${mesa.id}&t=${encodeURIComponent(token)}`;
  }

  nombreArchivoQr(mesa: Mesa): string {
    return `barhub-mesa-${mesa.id}-qr.png`;
  }
}