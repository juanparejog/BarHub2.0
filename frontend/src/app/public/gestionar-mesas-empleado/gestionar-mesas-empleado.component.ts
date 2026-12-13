import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { EMPTY, Subject, forkJoin, from, of } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { MesaService } from '../../admin/pages/mesas/services/mesa';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { Mesa } from '../../admin/pages/mesas/interface/mesa';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AuthService } from '../../auth/auth.service';
import { CuentaMesa, CuentaService, ComensalCuenta, MetodoCobro, PedidoCuenta, partesIguales } from '../../admin/pages/mesas/services/cuenta';
import { AjustesService } from '../../services/ajustes.service';
import { funcionActiva } from '../../shared/funciones';
import { PlanoService } from '../../shared/plano/plano.service';
import { Plano, nombreMesa, numeroMesa } from '../../shared/plano/plano';
import { InfoMesa, describirMesa, duracion, minutosAbierta } from './sala-plano/sala-plano.component';

/** Cómo se ven las mesas: en el plano de la sala o en tarjetas. Se recuerda en este navegador. */
export type VistaMesas = 'mapa' | 'lista';
const CLAVE_VISTA = 'barhub.vistaMesas';
/** Por debajo de este ancho (móvil) se empieza en la lista: el plano no se lee bien en pequeño. */
const ANCHO_MINIMO_MAPA = 768;

/** Lo que se sabe de cada mesa ocupada por su cuenta abierta: desde cuándo, cuánto y si hay algo para llevar. */
export function infoDeCuentas(cuentas: CuentaMesa[]): Record<number, InfoMesa> {
  const info: Record<number, InfoMesa> = {};
  for (const cuenta of cuentas) {
    info[cuenta.mesaId] = {
      abiertaEn: cuenta.abiertaEn,
      total: cuenta.total,
      preparados: (cuenta.pedidos ?? []).filter(p => p.estado === 'PREPARADO').length
    };
  }
  return info;
}

/** Nota de la reserva: como en el servidor. */
const NOTA_RESERVA_MAXIMA = 40;

@Component({
    selector: 'app-gestionar-mesas-empleado',
    templateUrl: './gestionar-mesas-empleado.component.html',
    styleUrls: ['../../shared/plano/plano-tablero.css', './gestionar-mesas-empleado.component.css'],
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
  /** Parte de la cuenta a la que se va al abrirla desde el plano («Cobrar» o «Cambiar de mesa»). */
  private irA: 'cobro' | 'mover' | null = null;

  /** Plano de la sala, si el local tiene «Mapa de mesas» y el administrador lo ha dibujado. */
  plano: Plano | null = null;
  vista: VistaMesas = vistaInicial();
  /** Por id de mesa, lo de su cuenta abierta (tiempo, total y pedidos preparados sin servir). */
  info: Record<number, InfoMesa> = {};
  /** Para el tiempo que llevan abiertas las mesas: se actualiza cada 30 s. */
  ahora = Date.now();
  private reloj: ReturnType<typeof setInterval> | null = null;
  /** Mesa tocada en el plano: se enseña lo que se puede hacer con ella. */
  mesaElegida: Mesa | null = null;

  constructor(
    private readonly mesaService: MesaService,
    private readonly codigoQr: CodigoQrService,
    private readonly cdr: ChangeDetectorRef,
    private readonly tiempoReal: TiempoRealService,
    private readonly avisos: AvisoService,
    private readonly auth: AuthService,
    private readonly cuentas: CuentaService,
    private readonly ajustes: AjustesService,
    private readonly planos: PlanoService
  ) {}

  get esAdmin(): boolean {
    return this.auth.hasRole(['ROLE_ADMIN']);
  }

  private readonly destroy$ = new Subject<void>();

  /**
   * Se recarga cuando otro empleado cambia una mesa (aviso del servidor) y, sin conexión, cada 5 s: las
   * mesas, sus cuentas abiertas (para el tiempo, el total y lo preparado sin servir) y, con «Mapa de
   * mesas», el plano.
   */
  ngOnInit() {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.ajustes.obtener().pipe(catchError(() => of(null)))),
      switchMap(ajustes => forkJoin({
        mesas: this.mesaService.get(),
        cuentas: this.cuentas.abiertas().pipe(catchError(() => of([] as CuentaMesa[]))),
        plano: funcionActiva(ajustes, 'mapaMesas') ? this.planos.leer().pipe(catchError(() => of(null))) : of(null)
      }).pipe(catchError(err => {
        console.error('Error al cargar mesas:', err);
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe(({ mesas, cuentas, plano }) => {
      this.plano = plano;
      this.info = infoDeCuentas(cuentas);
      this.ahora = Date.now();
      this.ponerMesas(mesas);
      // La mesa elegida en el plano cambia con las demás (otro camarero la reserva o le abre la cuenta)
      if (this.mesaElegida) {
        this.mesaElegida = this.mesas.find(m => m.id === this.mesaElegida?.id) ?? null;
      }
      // La reserva a medias sigue abierta: se guarda sobre la mesa recién leída
      if (this.reservando) {
        this.reservando = this.mesas.find(m => m.id === this.reservando?.id) ?? null;
      }
      // La cuenta abierta en el panel también cambia (un pedido nuevo, un cobro desde otro móvil)
      if (this.mesaCuenta) {
        this.recargarCuenta();
      }
    });
    this.reloj = setInterval(() => {
      this.ahora = Date.now();
      this.cdr.markForCheck();
    }, 30_000);
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    if (this.reloj) {
      clearInterval(this.reloj);
    }
  }

  // ---------- Plano o lista ----------

  /** El plano se enseña si hay plano con alguna zona y se ha elegido verlo. */
  get conMapa(): boolean {
    return !!this.plano && this.plano.zonas.length > 0;
  }

  get enMapa(): boolean {
    return this.conMapa && this.vista === 'mapa';
  }

  cambiarVista(vista: VistaMesas): void {
    this.vista = vista;
    this.mesaElegida = null;
    try {
      localStorage.setItem(CLAVE_VISTA, vista);
    } catch {
      // Sin almacenamiento (modo privado): vale para esta visita
    }
  }

  elegirMesa(mesa: Mesa): void {
    this.mesaElegida = mesa;
    this.reservando = null;
  }

  cerrarMesaElegida(): void {
    this.mesaElegida = null;
    this.reservando = null;
  }

  /** «Mesa 7» (o su código si aún no tiene número). */
  nombre(mesa: Mesa): string {
    return nombreMesa(mesa);
  }

  /** «7» (o su código si aún no tiene número), para «la mesa 7». */
  numero(mesa: Mesa): string {
    return numeroMesa(mesa);
  }

  /** La zona del plano de la mesa, para la tarjeta; sin plano, su código. */
  zonaDe(mesa: Mesa): string {
    const suya = this.plano?.mesas.find(m => m.id === mesa.id);
    const zona = suya?.zona ? this.plano?.zonas.find(z => z.clave === suya.zona) : null;
    return zona ? zona.nombre : `Código ${mesa.codigoqr}`;
  }

  /** La zona del plano de la mesa, o null si no está colocada. */
  zonaNombre(mesa: Mesa): string | null {
    const suya = this.plano?.mesas.find(m => m.id === mesa.id);
    return (suya?.zona && this.plano?.zonas.find(z => z.clave === suya.zona)?.nombre) || null;
  }

  /** Plazas de la mesa según el plano. */
  plazasDe(mesa: Mesa): number {
    return this.plano?.mesas.find(m => m.id === mesa.id)?.plazas ?? 4;
  }

  /** «Libre», «Ocupada» o «Reservada», para el panel de la mesa elegida. */
  estadoCorto(estado: string): string {
    return estado === 'disponible' ? 'Libre' : this.getLabelForEstado(estado);
  }

  /** Lo que lleva abierta la cuenta de la mesa («1 h 5 min»), o vacío si no tiene. */
  tiempoDe(mesa: Mesa): string {
    const info = mesa.id == null ? null : this.info[mesa.id];
    return info ? duracion(minutosAbierta(info.abiertaEn, this.ahora)) : '';
  }

  /** El total de la cuenta abierta, o null si no tiene. */
  totalDe(mesa: Mesa): number | null {
    return mesa.id == null ? null : this.info[mesa.id]?.total ?? null;
  }

  /** «Abierta hace 35 min · 24,50 €», para las mesas ocupadas. */
  resumenCuenta(mesa: Mesa): string {
    const info = mesa.id == null ? null : this.info[mesa.id];
    if (!info) return '';
    return `Abierta hace ${duracion(minutosAbierta(info.abiertaEn, this.ahora))} · ${this.euros(info.total)}`;
  }

  preparados(mesa: Mesa): number {
    return mesa.id == null ? 0 : this.info[mesa.id]?.preparados ?? 0;
  }

  describir(mesa: Mesa): string {
    return describirMesa(mesa, mesa.id == null ? null : this.info[mesa.id] ?? null, this.ahora);
  }

  /** Desde el plano: la cuenta, yendo a cobrar o a cambiarla de mesa. */
  abrirCuenta(mesa: Mesa, irA: 'cobro' | 'mover' | null = null): void {
    this.mesaElegida = null;
    this.irA = irA;
    this.verCuenta(mesa);
  }

  /** Desde el plano: reservar pide la nota; quitar la reserva se hace al momento. */
  reservarDesdePlano(mesa: Mesa, estado: 'reservada' | 'disponible'): void {
    this.setEstado(mesa, estado);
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
        this.avisos.flotante(`${nombreMesa(mesa)}: ${etiqueta}`);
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

  /** Lleva el foco a la parte de la cuenta que se pidió desde el plano, cuando ya está dibujada. */
  private irAParte(): void {
    const parte = this.irA;
    this.irA = null;
    if (!parte) return;
    setTimeout(() => {
      const destino = document.getElementById(parte === 'cobro' ? 'cuenta-cobro' : 'mover-cuenta');
      destino?.scrollIntoView({ block: 'center' });
      destino?.focus();
    });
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
          this.irAParte();
        }
      },
      error: err => {
        if (this.mesaCuenta !== mesa) return;
        // Sin cuenta abierta (otro empleado la ha cerrado o movido): el panel se cierra
        this.avisos.flotante(err?.status === 404
          ? `La mesa ${numeroMesa(mesa)} no tiene la cuenta abierta.`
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
        this.avisos.flotante(`Cuenta pasada a la mesa ${numeroMesa(destino)}`);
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
        this.avisos.flotante(`QR nuevo para la mesa ${numeroMesa(mesa)}: imprime este, el anterior ya no vale`);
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
    return `barhub-mesa-${mesa.numero ?? mesa.id}-qr.png`;
  }
}

/** La vista guardada en este navegador o, la primera vez, el plano salvo en pantallas pequeñas. */
function vistaInicial(): VistaMesas {
  try {
    const guardada = localStorage.getItem(CLAVE_VISTA);
    if (guardada === 'mapa' || guardada === 'lista') {
      return guardada;
    }
  } catch {
    // Sin almacenamiento: se decide por el ancho
  }
  return typeof window !== 'undefined' && window.innerWidth < ANCHO_MINIMO_MAPA ? 'lista' : 'mapa';
}