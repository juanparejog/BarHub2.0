import { Component, OnInit, OnDestroy, ChangeDetectionStrategy } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { EMPTY, Subject, forkJoin, of, timer } from 'rxjs';
import { switchMap, takeUntil, catchError, map } from 'rxjs/operators';
import { PedidoService } from '../services/pedido';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { Pedido } from '../interface/pedido';
import { EstadoPedido, claseTipo } from '../../shared/estados';
import { IdiomaService } from '../../shared/i18n/idioma.service';
import { type ProductoTraducible, nombreDe } from '../../shared/i18n/producto-idioma';
import { traducirIngrediente } from '../../shared/i18n/ingredientes';
import { ProductoService } from '../../admin/pages/productos/services/producto';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { guardarPedido, pedidosGuardados } from './pedidos-guardados';

/** Cada cuánto se miran los pedidos sin cuenta (no tienen canal de avisos en directo). */
const REFRESCO_SIN_CUENTA = 15_000;

/**
 * Paso del seguimiento de cada estado del servidor: 2 en cocina, 3 listo o de camino, 4 entregado.
 * Cancelado no es un paso: la tarjeta lo dice con su motivo en lugar de los pasos.
 */
const NIVEL_POR_ESTADO: Record<EstadoPedido, number> = {
  PENDIENTE: 2,
  PREPARADO: 3,
  DE_CAMINO: 3,
  LISTO_PARA_RECOGER: 3,
  SERVIDO: 4,
  CANCELADO: 0
};

@Component({
    selector: 'app-seguimiento-pedidos',
    templateUrl: './seguimiento-pedidos.component.html',
    styleUrls: ['./seguimiento-pedidos.component.css', './seguimiento-pasos.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class SeguimientoPedidosComponent implements OnInit, OnDestroy {
  pedidos: Pedido[] = [];
  usuario: any;

  private readonly destroy$ = new Subject<void>();
  private timers: any[] = [];

  constructor(
    private readonly pedidoService: PedidoService,
    private readonly tiempoReal: TiempoRealService,
    private readonly idiomas: IdiomaService,
    private readonly productoService: ProductoService,
    private readonly route: ActivatedRoute,
    private readonly avisos: AvisoService
  ) {}

  /** Sin sesión: los pedidos hechos desde este navegador (o el del enlace), por su token. */
  sinCuenta = false;
  /** Pedido que se está cancelando, para no pulsar dos veces. */
  cancelando: number | null = null;

  /** Los productos de la carta por id, para mostrar el nombre de cada línea en el idioma elegido. */
  private productosPorId = new Map<number, ProductoTraducible>();

  ngOnInit(): void {
    this.usuario = JSON.parse(localStorage.getItem('user') || 'null');
    // El enlace del pedido (?pedido=ID&t=TOKEN) lo guarda en este navegador, con o sin cuenta
    const parametros = this.route.snapshot.queryParamMap;
    const id = Number(parametros.get('pedido'));
    const token = parametros.get('t');
    if (token) {
      guardarPedido(id, token);
    }
    this.sinCuenta = !this.usuario;
    if (this.sinCuenta && pedidosGuardados().length === 0) {
      return;
    }
    this.productoService.get().subscribe({
      next: productos => this.productosPorId = new Map((productos || [])
        .filter(p => p.id != null)
        .map((p): [number, ProductoTraducible] => [p.id as number, p])),
      error: () => undefined
    });
    if (this.sinCuenta) {
      this.iniciarRefrescoSinCuenta();
    } else {
      this.iniciarRefrescoAutomatico();
    }
  }

  /** Sin cuenta no hay canal en directo: se miran los pedidos guardados cada 15 s. */
  private iniciarRefrescoSinCuenta(): void {
    timer(0, REFRESCO_SIN_CUENTA).pipe(
      switchMap(() => this.cargarGuardados()),
      takeUntil(this.destroy$)
    ).subscribe(pedidos => this.mostrar(pedidos));
  }

  private cargarGuardados() {
    const guardados = pedidosGuardados();
    if (guardados.length === 0) {
      return of([] as Pedido[]);
    }
    // Uno que ya no existe o con un token que no vale se deja fuera sin parar los demás
    return forkJoin(guardados.map(g => this.pedidoService.getSeguimiento(g.id, g.token).pipe(
      map(pedido => ({ ...pedido, token_seguimiento: g.token }) as Pedido),
      catchError(() => of(null))
    ))).pipe(map(pedidos => pedidos.filter((p): p is Pedido => p !== null)));
  }

  private mostrar(pedidos: Pedido[]): void {
    this.pedidos = pedidos.filter(pedido => this.filtrarPedidosVisibles(pedido));
    this.anunciarCambios(this.pedidos);
    this.programarEliminaciones();
  }

  /** Si quien hizo el pedido aún puede cancelarlo (pendiente y dentro de los minutos del local). */
  puedeCancelar(pedido: Pedido): boolean {
    const hasta = pedido.cancelable_hasta ? new Date(pedido.cancelable_hasta).getTime() : 0;
    return !!pedido.token_seguimiento && hasta > Date.now();
  }

  /** Hora hasta la que se puede cancelar, en el formato del idioma. */
  horaCancelable(pedido: Pedido): string {
    return pedido.cancelable_hasta
      ? this.idiomas.fecha(pedido.cancelable_hasta, { hour: '2-digit', minute: '2-digit' })
      : '';
  }

  /** Hora a la que debería estar listo, mientras sigue en curso; vacía si no hay estimación. */
  horaEstimada(pedido: Pedido): string {
    return pedido.hora_estimada && !this.cancelado(pedido) && this.nivel(pedido) < 4
      ? this.idiomas.fecha(pedido.hora_estimada, { hour: '2-digit', minute: '2-digit' })
      : '';
  }

  cancelado(pedido: Pedido): boolean {
    return String(pedido?.estado ?? '').toUpperCase() === 'CANCELADO';
  }

  /** El motivo de la cancelación en el idioma elegido. */
  motivoCancelacion(pedido: Pedido): string {
    const motivo = String(pedido.motivo_cancelacion ?? '').toUpperCase();
    return this.idiomas.tSiExiste(`motivo.${motivo}`, this.idiomas.t('motivo.OTRO'));
  }

  /** Pide confirmación y cancela el pedido con el token de su enlace. */
  pedirCancelacion(pedido: Pedido): void {
    this.avisos.error({
      titulo: this.idiomas.t('seguimiento.cancelar.titulo', { id: pedido.id }),
      mensaje: this.idiomas.t('seguimiento.cancelar.texto'),
      acciones: [
        { texto: this.idiomas.t('seguimiento.cancelar.si'), primaria: true, alPulsar: () => this.cancelar(pedido) },
        { texto: this.idiomas.t('seguimiento.cancelar.no') }
      ]
    });
  }

  private cancelar(pedido: Pedido): void {
    if (this.cancelando !== null || !pedido.token_seguimiento) {
      return;
    }
    this.cancelando = pedido.id;
    this.pedidoService.cancelarComoCliente(pedido.id, pedido.token_seguimiento).subscribe({
      next: cancelado => {
        this.cancelando = null;
        Object.assign(pedido, cancelado, { token_seguimiento: pedido.token_seguimiento, cancelable_hasta: null });
        this.avisos.flotante(this.idiomas.t('seguimiento.cancelar.hecho', { id: pedido.id }));
      },
      error: err => {
        this.cancelando = null;
        pedido.cancelable_hasta = null;
        this.avisos.flotante(this.idiomas.delServidor(err?.error?.message, 'seguimiento.cancelar.tarde'), 'error');
      }
    });
  }

  private getNivelEstado(pedido: any): number {
    return NIVEL_POR_ESTADO[String(pedido?.estado ?? '').trim().toUpperCase() as EstadoPedido] ?? 1;
  }

  /** Paso en el que está el pedido: 1 recibido, 2 en cocina, 3 listo o de camino, 4 entregado. */
  nivel(pedido: any): number {
    return this.getNivelEstado(pedido);
  }

  /** Nombre del paso actual, para la etiqueta de la cabecera de la tarjeta. */
  estadoActual(pedido: any): string {
    switch (this.getNivelEstado(pedido)) {
      case 0: return this.idiomas.t('paso.cancelado');
      case 4: return this.idiomas.t('paso.entregado');
      case 3: return this.getPaso3Label(pedido);
      case 2: return this.idiomas.t('paso.cocina');
      default: return this.idiomas.t('paso.recibido');
    }
  }

  /** Los que aún no se han entregado ni cancelado, primero el más reciente. */
  get pedidosEnCurso(): Pedido[] {
    return this.ordenados(this.pedidos.filter(p => this.enCurso(p)));
  }

  /** Los servidos, entregados o cancelados (se ven 30 minutos), primero el más reciente. */
  get pedidosTerminados(): Pedido[] {
    return this.ordenados(this.pedidos.filter(p => !this.enCurso(p)));
  }

  private enCurso(pedido: Pedido): boolean {
    const nivel = this.getNivelEstado(pedido);
    return nivel > 0 && nivel < 4;
  }

  private ordenados(pedidos: Pedido[]): Pedido[] {
    return [...pedidos].sort((a, b) => new Date(b.fecha).getTime() - new Date(a.fecha).getTime());
  }

  isPasoActivo(pedido: any, paso: string): boolean {
    const nivelActual = this.getNivelEstado(pedido);

    if (paso === 'recibido') return nivelActual === 1;
    if (paso === 'preparacion') return nivelActual === 2;
    if (paso === 'camino') return nivelActual === 3;
    if (paso === 'entregado') return nivelActual === 4;

    return false;
  }

  isPasoCompletado(pedido: any, paso: string): boolean {
    const nivelActual = this.getNivelEstado(pedido);

    if (paso === 'recibido') return nivelActual > 1;
    if (paso === 'preparacion') return nivelActual > 2;
    if (paso === 'camino') return nivelActual > 3;
    if (paso === 'entregado') return nivelActual >= 4;

    return false;
  }

  getPaso3Label(pedido: any): string {
    const tipo = (pedido.tipoPedido || pedido.tipo_pedido || 'MESA').toString().toUpperCase();

    if (tipo.includes('RECOGER') || tipo.includes('LLEVAR')) {
      return this.idiomas.t('paso.listoRecoger');
    }
    if (tipo.includes('DOMICILIO')) {
      return this.idiomas.t('paso.camino');
    }
    return this.idiomas.t('paso.listoServir');
  }

  getPaso3Icon(pedido: any): string {
    const tipo = (pedido.tipoPedido || pedido.tipo_pedido || 'MESA').toString().toUpperCase();

    if (tipo.includes('RECOGER') || tipo.includes('LLEVAR')) {
      return 'bi bi-bag-check-fill';
    }
    if (tipo.includes('DOMICILIO')) {
      return 'bi bi-bicycle';
    }
    return 'bi bi-box-seam';
  }

  getTipoPedidoLabel(pedido: any): string {
    const tipo = (pedido.tipoPedido || pedido.tipo_pedido || 'MESA').toString().toUpperCase();

    if (tipo.includes('MESA')) {
      const numMesa = pedido.mesa?.numero || pedido.numMesa || pedido.mesa || '1';
      return this.idiomas.t('tipo.mesa', { mesa: numMesa });
    }

    if (tipo.includes('RECOGER') || tipo.includes('LLEVAR')) {
      return this.idiomas.t('tipo.recoger');
    }

    if (tipo.includes('DOMICILIO')) {
      const direccion = this.obtenerDireccionCorta(pedido);
      return direccion ? this.idiomas.t('tipo.domicilioEn', { direccion }) : this.idiomas.t('tipo.domicilio');
    }

    return this.idiomas.t('tipo.local');
  }

  getTipoPedidoIcon(pedido: any): string {
    const tipo = (pedido.tipoPedido || pedido.tipo_pedido || 'MESA').toString().toUpperCase();

    if (tipo.includes('MESA')) return 'bi bi-shop';
    if (tipo.includes('RECOGER') || tipo.includes('LLEVAR')) return 'bi bi-bag-check';
    if (tipo.includes('DOMICILIO')) return 'bi bi-geo-alt-fill';
    return 'bi bi-receipt';
  }

  /** Clase con el color del tipo (tipo-mesa, tipo-recoger o tipo-domicilio). */
  getTipoPedidoClass(pedido: any): string {
    return claseTipo(pedido.tipoPedido || pedido.tipo_pedido);
  }

  obtenerDireccionCorta(pedido: any): string {
    const u = pedido.user || pedido.usuario || this.usuario || {};
    const calle = pedido.calle || u.calle;
    const portal = pedido.portalNum || u.portalNum;
    const piso = pedido.pisoNum || u.pisoNum;
    const puerta = pedido.puerta || u.puerta;

    if (!calle) return '';

    let dir = calle;
    if (portal) dir += `, Nº ${portal}`;
    if (piso) dir += `, ${piso}º`;
    if (puerta) dir += ` ${puerta}`;

    return dir;
  }

  /** Texto que lee el lector de pantalla cuando cambia el estado de un pedido. */
  anuncioEstado = '';
  private readonly estadosPrevios = new Map<Pedido['id'], string>();
  private primeraCargaEstados = true;

  private anunciarCambios(pedidos: Pedido[]): void {
    const mensajes: string[] = [];
    for (const p of pedidos) {
      const estado = (p.estado || '').toString();
      const antes = this.estadosPrevios.get(p.id);
      if (!this.primeraCargaEstados && antes !== undefined && antes !== estado) {
        const nombre = this.idiomas.tSiExiste(`estado.${estado.toUpperCase()}`, estado.replaceAll('_', ' ').toLowerCase());
        mensajes.push(this.idiomas.t('seguimiento.anuncio', { id: p.id, estado: nombre }));
      }
      this.estadosPrevios.set(p.id, estado);
    }
    this.primeraCargaEstados = false;
    if (mensajes.length > 0) {
      this.anuncioEstado = mensajes.join('. ');
    }
  }

  /** Recarga cuando el servidor avisa de un cambio en un pedido propio y, sin conexión, cada 5 s. */
  private iniciarRefrescoAutomatico() {
    this.tiempoReal.recargas('mis-pedidos').pipe(
      switchMap(() => this.pedidoService.getMisPedidos().pipe(
        catchError(err => {
          // Un fallo puntual no vacía la lista: se queda la última que se cargó
          console.error('Error al obtener mis pedidos:', err);
          return EMPTY;
        })
      )),
      takeUntil(this.destroy$)
    ).subscribe(data => this.mostrar(data));
  }

  private filtrarPedidosVisibles(pedido: Pedido): boolean {
    if (!this.enCurso(pedido)) {
      const ahora = Date.now();
      const fechaReferencia = (pedido as any).updatedAt 
        ? new Date((pedido as any).updatedAt).getTime() 
        : new Date(pedido.fecha).getTime();

      const diferenciaMinutos = (ahora - fechaReferencia) / (1000 * 60);
      return diferenciaMinutos <= 30;
    }

    return this.filtrarPedidosDelDia(pedido);
  }

  private filtrarPedidosDelDia(pedido: Pedido): boolean {
    const ahora = new Date();
    const fechaPedido = new Date(pedido.fecha);
    const fechaLimite = new Date(fechaPedido);
    fechaLimite.setDate(fechaLimite.getDate() + 1);
    fechaLimite.setHours(0, 0, 0, 0);

    return ahora < fechaLimite;
  }

  private programarEliminaciones() {
    this.timers.forEach(t => clearTimeout(t));
    this.timers = [];

    this.pedidos.forEach(pedido => {
      const fechaPedido = new Date(pedido.fecha);
      const fechaLimite = new Date(fechaPedido);
      fechaLimite.setDate(fechaLimite.getDate() + 1);
      fechaLimite.setHours(0, 0, 0, 0);

      const tiempoRestante = fechaLimite.getTime() - Date.now();

      if (tiempoRestante > 0) {
        const t = setTimeout(() => {
          this.pedidos = this.pedidos.filter(p => p.id !== pedido.id);
        }, tiempoRestante);

        this.timers.push(t);
      }
    });
  }

  calcularTotalPedido(pedido: any): number {
    if (!pedido) return 0;

    const totalDirecto = pedido.precioTotal ?? pedido.precio_total ?? pedido.total ?? pedido.importe;
    if (totalDirecto !== undefined && totalDirecto !== null && !Number.isNaN(totalDirecto)) {
      return Number(totalDirecto);
    }

    if (pedido.detalles && Array.isArray(pedido.detalles)) {
      return pedido.detalles.reduce((acc: number, det: any) => {
        const cantidad = det.cantidad || 0;
        const precio = det.precio_unitario ?? det.precioUnitario ?? det.precio ?? 0;
        return acc + (cantidad * precio);
      }, 0);
    }

    return 0;
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    this.timers.forEach(t => clearTimeout(t));
  }

  /** Nombre de una línea del pedido: traducido si el producto sigue en la carta; si no, el guardado. */
  /** «Sin cebolla» en el idioma del cliente; vacío si no se quitó nada. */
  sinLinea(det: any): string {
    const sin: string[] = Array.isArray(det?.sin) ? det.sin : [];
    if (sin.length === 0) {
      return '';
    }
    const idioma = this.idiomas.idioma();
    return this.idiomas.t('linea.sin', { ingredientes: sin.map(n => traducirIngrediente(n, idioma).toLowerCase()).join(', ') });
  }

  nombreLinea(det: any): string {
    const producto = this.productosPorId.get(Number(det?.id_producto ?? det?.producto?.id));
    if (producto) {
      return nombreDe(producto, this.idiomas.idioma());
    }
    return det?.producto?.nombre || det?.nombreProducto || det?.nombre || det?.producto_nombre || '';
  }
}
