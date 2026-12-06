import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { EMPTY, Subject, from } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { MesaService } from '../../admin/pages/mesas/services/mesa';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { Mesa } from '../../admin/pages/mesas/interface/mesa';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AuthService } from '../../auth/auth.service';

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

  constructor(
    private readonly mesaService: MesaService,
    private readonly codigoQr: CodigoQrService,
    private readonly cdr: ChangeDetectorRef,
    private readonly tiempoReal: TiempoRealService,
    private readonly avisos: AvisoService,
    private readonly auth: AuthService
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
    ).subscribe(data => this.ponerMesas(data));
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

  setEstado(mesa: Mesa, estado: string) {
    if (mesa.estado === estado || mesa.id == null) return;

    this.mesaService.cambiarEstado(mesa.id, estado).subscribe({
      next: () => {
        mesa.estado = estado;
        this.cdr.markForCheck();
        const etiqueta = this.estados.find(e => e.value === String(estado).toLowerCase())?.label ?? estado;
        this.avisos.flotante(`Mesa ${mesa.codigoqr || mesa.id}: ${etiqueta}`);
      },
      error: (err) => {
        console.error('Detalle del error del backend:', err);
        this.avisos.flotante('No se ha podido cambiar el estado de la mesa. Inténtalo de nuevo.', 'error');
      }
    });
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