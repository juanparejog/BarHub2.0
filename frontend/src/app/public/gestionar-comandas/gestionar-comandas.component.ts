import { Component, OnInit, OnDestroy, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { EMPTY, Subject } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { DetallesService } from '../../admin/pages/detalles_pedidos/services/detalle';
import { PedidoService } from '../../admin/pages/pedidos/services/pedido';
import { EstadoPedido, MOTIVOS_DEL_PERSONAL, MotivoCancelacion, claseColorEstado, claseTipo, nombreMotivo } from '../../shared/estados';
import { ProductoService } from '../../admin/pages/productos/services/producto';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoSonoroService } from '../../services/aviso-sonoro.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { nombreAlergeno } from '../../shared/alergenos/alergenos';
import { AjustesService } from '../../services/ajustes.service';
import { numeroTicket } from '../confirmar-pedido/ticket';
import {
  cobroComanda, etiquetaComanda, telefonoComanda, tipoComanda, totalComanda, ubicacionComanda
} from './comanda';

export interface EstadoOpcion {
  value: string;
  label: string;
  icon: string;
}

@Component({
    selector: 'app-gestionar-comandas',
    templateUrl: './gestionar-comandas.component.html',
    styleUrls: ['./gestionar-comandas.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class GestionarComandasComponent implements OnInit, OnDestroy {
  pedidos: any[] = [];
  filtroEstado: string = 'TODOS';
  /** Sube con cada recarga (aviso del servidor): «Pedidos ahora» vuelve a leer pausas y tiempos. */
  refrescoRitmo = 0;
  
  private readonly destroy$ = new Subject<void>();

  /** Clase con los colores de un estado (estado-pedido-*), para el distintivo y los botones. */
  readonly claseColorEstado = claseColorEstado;
  readonly motivos = MOTIVOS_DEL_PERSONAL;
  readonly nombreMotivo = nombreMotivo;

  /** Comanda que se está cancelando: su motivo y su nota (el formulario sale en su tarjeta). */
  cancelacion: { id: number; motivo: MotivoCancelacion | ''; nota: string; enviando: boolean } | null = null;

  /** Comanda que se está imprimiendo (se pinta solo en la impresión). */
  comandaImpresa: any = null;
  comandaImpresaEn = new Date();
  /** Alérgenos de cada producto, para la comanda impresa. */
  private alergenosPorProducto = new Map<number, string[] | null>();

  constructor(
    private readonly detalleService: DetallesService, 
    private readonly pedidoService: PedidoService,
    private readonly productoService: ProductoService,
    private readonly tiempoReal: TiempoRealService,
    readonly avisoSonoro: AvisoSonoroService,
    private readonly cdr: ChangeDetectorRef,
    private readonly avisos: AvisoService,
    private readonly ajustesService: AjustesService
  ) {}

  /** Ajustes del local, para su nombre en la cabecera de la comanda impresa (null mientras llegan). */
  get ajustes() {
    return this.ajustesService.ajustes();
  }

  readonly cobro = cobroComanda;
  readonly telefono = telefonoComanda;
  readonly total = totalComanda;
  readonly numero = (pedido: any): string => numeroTicket(pedido?.id ?? 0);

  ngOnInit(): void {
    this.ajustesService.cargar();
    this.productoService.get().subscribe({
      next: productos => {
        this.alergenosPorProducto = new Map((productos || [])
          .filter(p => p.id != null)
          .map((p): [number, string[] | null] => [p.id as number, p.alergenos ?? null]));
      },
      error: () => undefined
    });
    this.iniciarRefrescoAutomatico();
  }

  /** Recarga al entrar una comanda o cambiar un pedido (aviso del servidor) y, sin conexión, cada 5 s. */
  iniciarRefrescoAutomatico(): void {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.pedidoService.get().pipe(catchError(err => {
        console.error('Error al refrescar comandas:', err);
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe({
      next: (pedidos: any[]) => {
        this.refrescoRitmo++;
        this.avisarCancelados(pedidos);
        const sinServir = pedidos.filter(p => !this.terminado(p));

        sinServir.forEach(pedido => {
          const necesitaDetalles = !pedido.detalles || 
            pedido.detalles.length === 0 || 
            pedido.detalles.some((d: any) => !this.getNombreProducto(d) || this.getNombreProducto(d) === 'Producto');

          if (necesitaDetalles && pedido.id) {
            this.detalleService.getByPedidoId(pedido.id).subscribe({
              next: (detalles: any[]) => {
                if (detalles && detalles.length > 0) {
                  pedido.detalles = detalles;
                }
              },
              error: (err) => console.error('Error cargando detalles de comanda:', err)
            });
          }
        });

        this.pedidos = sinServir;
        this.anunciarNovedades(sinServir);
      },
      error: (err) => console.error('Error al refrescar comandas:', err)
    });
  }

  /** Una comanda que estaba en pantalla y llega cancelada (por el cliente o desde otra pantalla): se avisa. */
  private avisarCancelados(pedidos: any[]): void {
    for (const p of pedidos) {
      const estaba = this.pedidos.some(v => v.id === p.id && !this.cancelado(v));
      if (estaba && this.cancelado(p) && this.cancelacion?.id !== p.id) {
        this.avisos.flotante(`Pedido #${p.id} cancelado: ${nombreMotivo(p.motivo_cancelacion)}`, 'error', 8000);
        this.anuncioComandas = `Pedido ${p.id} cancelado`;
        this.avisoSonoro.sonar();
      }
    }
  }

  /** Texto que lee el lector de pantalla cuando llega una comanda nueva. */
  anuncioComandas = '';
  private readonly idsPrevios = new Set<unknown>();
  private primeraCargaComandas = true;

  private anunciarNovedades(pedidos: any[]): void {
    const nuevos = pedidos.filter(p => !this.idsPrevios.has(p.id));
    if (!this.primeraCargaComandas && nuevos.length > 0) {
      this.anuncioComandas = nuevos.length === 1
        ? `Nueva comanda: pedido ${nuevos[0].id}`
        : `${nuevos.length} comandas nuevas`;
      this.avisoSonoro.sonar();
    }
    pedidos.forEach(p => this.idsPrevios.add(p.id));
    this.primeraCargaComandas = false;
  }

  getNombreProducto(det: any): string {
    if (!det) return 'Sin nombre';

    const nombre = 
      det.producto?.nombre ||
      det.producto_nombre ||
      det.productoNombre ||
      det.nombreProducto ||
      det.nombre_producto ||
      det.nombre ||
      det.titulo ||
      det.description;

    return (nombre && nombre.trim() !== '') ? nombre : 'Producto';
  }

  /* ==========================================
     LÓGICA DE CLASIFICACIÓN Y ESTADOS
     ========================================== */
  /** Clase con el color del tipo (tipo-mesa, tipo-recoger o tipo-domicilio): franja de la tarjeta y distintivo. */
  getTipoPedidoClass(pedido: any): string {
    return claseTipo(tipoComanda(pedido));
  }

  getTipoPedidoIcon(pedido: any): string {
    switch (tipoComanda(pedido)) {
      case 'DOMICILIO': return 'delivery_dining';
      case 'RECOGER': return 'shopping_bag';
      default: return 'table_restaurant';
    }
  }

  getTipoPedidoLabel(pedido: any): string {
    return etiquetaComanda(pedido);
  }

  obtenerUbicacionPedido(pedido: any): string {
    return ubicacionComanda(pedido);
  }

  /**
   * Genera las opciones de estado dinámicas según el tipo de pedido
   */
  getEstadosParaPedido(pedido: any): EstadoOpcion[] {
    const tipo = tipoComanda(pedido);

    if (tipo === 'DOMICILIO') {
      return [
        { value: 'pendiente', label: 'En Cocina', icon: 'local_fire_department' },
        { value: 'preparado', label: 'Listo', icon: 'done' },
        { value: 'de_camino', label: 'De Camino', icon: 'delivery_dining' },
        { value: 'servido', label: 'Entregado', icon: 'check_circle' }
      ];
    }

    if (tipo === 'RECOGER') {
      return [
        { value: 'pendiente', label: 'En Cocina', icon: 'local_fire_department' },
        { value: 'listo_para_recoger', label: 'Listo p/ Recoger', icon: 'shopping_bag' },
        { value: 'servido', label: 'Entregado', icon: 'check_circle' }
      ];
    }

    // Por defecto: Pedido en Mesa
    return [
      { value: 'pendiente', label: 'En Cocina', icon: 'local_fire_department' },
      { value: 'preparado', label: 'Listo', icon: 'done' },
      { value: 'servido', label: 'Servido', icon: 'check_circle' }
    ];
  }

  cambiarEstado(pedido: any, nuevoEstado: string): void {
    const estadoActual = String(pedido.estado || '').toLowerCase();
    const estadoEnviar = nuevoEstado.toLowerCase();

    if (estadoActual === estadoEnviar) return;

    // Solo el estado: el servidor deja el resto como está. Enviar el pedido entero podía devolver a
    // «sin cobrar» uno que se había cobrado después de cargar esta pantalla.
    const payloadActualizacion = { id: pedido.id, estado: estadoEnviar.toUpperCase() as EstadoPedido };

    this.pedidoService.put(payloadActualizacion).subscribe({
      next: () => {
        pedido.estado = estadoEnviar;
        if (estadoEnviar === 'servido') {
          this.pedidos = this.pedidos.filter(p => p.id !== pedido.id);
        }
        this.avisos.flotante(`Pedido #${pedido.id}: ${this.getLabelEstado(estadoEnviar)}`);
      },
      error: (err) => {
        console.error('Error actualizando el estado de la comanda:', err);
        // El servidor dice por qué (por ejemplo, volver más de un paso atrás)
        this.avisos.flotante(err?.error?.message ?? `No se ha podido cambiar el pedido #${pedido.id}. Inténtalo de nuevo.`, 'error');
      }
    });
  }

  /* ==========================================
     CANCELAR UNA COMANDA (con motivo; no se borra)
     ========================================== */
  /** El formulario de cancelación de esta comanda, si es la que se está cancelando. */
  cancelacionDe(pedido: any) {
    return this.cancelacion?.id === pedido?.id ? this.cancelacion : null;
  }

  abrirCancelacion(pedido: any): void {
    this.cancelacion = { id: pedido.id, motivo: '', nota: '', enviando: false };
  }

  cerrarCancelacion(): void {
    this.cancelacion = null;
  }

  confirmarCancelacion(pedido: any): void {
    const c = this.cancelacion;
    if (!c || c.id !== pedido.id || !c.motivo || c.enviando) {
      return;
    }
    c.enviando = true;
    this.pedidoService.cancelar(pedido.id, c.motivo, c.nota.trim() || null).subscribe({
      next: ({ aviso }) => {
        this.cancelacion = null;
        this.pedidos = this.pedidos.filter(p => p.id !== pedido.id);
        if (aviso) {
          // Hay dinero que devolver a mano: se queda a la vista hasta que se cierra
          this.avisos.error({ titulo: `Pedido #${pedido.id} cancelado`, mensaje: aviso });
        } else {
          this.avisos.flotante(`Pedido #${pedido.id} cancelado`);
        }
      },
      error: err => {
        c.enviando = false;
        this.avisos.flotante(err?.error?.message ?? `No se ha podido cancelar el pedido #${pedido.id}.`, 'error');
      }
    });
  }

  getLabelEstado(estado: string): string {
    if (!estado) return 'Desconocido';
    const est = estado.toLowerCase();
    if (est === 'pendiente') return 'En Cocina';
    if (est === 'preparado') return 'Listo';
    if (est === 'listo_para_recoger') return 'Listo p/ Recoger';
    if (est === 'de_camino') return 'De Camino';
    if (est === 'servido') return 'Servido';
    return estado;
  }

  /* ==========================================
     FILTROS DE PESTAÑAS
     ========================================== */
  private cancelado(pedido: any): boolean {
    return String(pedido?.estado || '').toLowerCase() === 'cancelado';
  }

  /** Servido, entregado o cancelado: ya no está en la cocina. */
  private terminado(pedido: any): boolean {
    return this.cancelado(pedido) || String(pedido?.estado || '').toLowerCase() === 'servido';
  }

  get pedidosNoServidos(): any[] {
    return this.pedidos.filter(pedido => !this.terminado(pedido));
  }

  getPedidosFiltrados(): any[] {
    if (this.filtroEstado === 'TODOS') {
      return this.pedidosNoServidos;
    }
    const filtro = this.filtroEstado.toLowerCase();
    return this.pedidosNoServidos.filter(p => String(p.estado || '').toLowerCase() === filtro);
  }

  getCountPorEstado(estado: string): number {
    const filtro = estado.toLowerCase();
    return this.pedidosNoServidos.filter(p => String(p.estado || '').toLowerCase() === filtro).length;
  }

  /* ==========================================
     IMPRESIÓN DE LA COMANDA (ticket de 80 mm)
     ========================================== */

  /** Alérgenos de una línea de la comanda, por nombre; null si el bar aún no los ha indicado. */
  alergenosDe(det: any): string[] | null {
    const id = det?.id_producto ?? det?.idProducto ?? det?.producto?.id;
    const alergenos = id == null ? undefined : this.alergenosPorProducto.get(Number(id));
    return alergenos == null ? null : alergenos.map(a => nombreAlergeno(a));
  }

  /** Imprime solo esta comanda, con el formato del ticket (ver styles.css, «imprimiendo-comanda»). */
  imprimir(pedido: any): void {
    this.comandaImpresa = pedido;
    this.comandaImpresaEn = new Date();
    // El ticket tiene que estar pintado antes de abrir el diálogo de impresión
    this.cdr.detectChanges();
    document.body.classList.add('imprimiendo-comanda');
    window.addEventListener('afterprint', () => {
      document.body.classList.remove('imprimiendo-comanda');
      this.comandaImpresa = null;
      this.cdr.markForCheck();
    }, { once: true });
    window.print();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    document.body.classList.remove('imprimiendo-comanda');
  }
}
