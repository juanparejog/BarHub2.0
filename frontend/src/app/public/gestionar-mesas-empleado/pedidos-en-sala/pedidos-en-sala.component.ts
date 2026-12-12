import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { EMPTY, Subject } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { PedidoService } from '../../../admin/pages/pedidos/services/pedido';
import { TiempoRealService } from '../../../services/tiempo-real.service';
import { AjustesService } from '../../../services/ajustes.service';
import { AvisoService } from '../../../shared/avisos/aviso.service';
import { funcionActiva } from '../../../shared/funciones';
import {
  type EstadoPedido, type MotivoCancelacion, MOTIVOS_DEL_PERSONAL, PASOS_PEDIDO, claseEstado, claseTipo,
  nombreEstado, nombreMotivo, tipoDePedido
} from '../../../shared/estados';
import { ubicacionComanda } from '../../gestionar-comandas/comanda';

interface Cancelacion {
  id: number;
  motivo: MotivoCancelacion | '';
  nota: string;
  enviando: boolean;
}

/**
 * Pedidos en curso para la sala cuando el local no tiene pantalla de cocina (ajustes): sin ella nadie
 * los avanzaría y la cuenta de la mesa no se podría cerrar. El camarero los pasa al siguiente paso o
 * los cancela desde aquí. Con la pantalla de cocina no enseña nada: eso se hace en las comandas.
 */
@Component({
  selector: 'app-pedidos-en-sala',
  templateUrl: './pedidos-en-sala.component.html',
  styleUrls: ['./pedidos-en-sala.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class PedidosEnSalaComponent implements OnInit, OnDestroy {
  private readonly pedidoService = inject(PedidoService);
  private readonly tiempoReal = inject(TiempoRealService);
  private readonly ajustesService = inject(AjustesService);
  private readonly avisos = inject(AvisoService);
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly destroy$ = new Subject<void>();

  /** Solo sin pantalla de cocina. */
  visible = false;
  pedidos: any[] = [];
  cancelacion: Cancelacion | null = null;
  /** Pedido que se está guardando: sus botones no se pulsan dos veces. */
  guardando: number | null = null;

  readonly motivos = MOTIVOS_DEL_PERSONAL;
  readonly nombreMotivo = nombreMotivo;
  readonly nombreEstado = nombreEstado;
  readonly claseEstado = claseEstado;
  readonly claseTipo = claseTipo;
  readonly ubicacion = ubicacionComanda;

  ngOnInit(): void {
    this.ajustesService.obtener().pipe(takeUntil(this.destroy$)).subscribe({
      next: ajustes => {
        this.visible = !funcionActiva(ajustes, 'pantallaCocina');
        if (this.visible) {
          this.escuchar();
        }
        this.cdr.markForCheck();
      },
      error: () => undefined
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  /** Se recarga con cada aviso del servidor (pedido nuevo, otro camarero lo avanza) y, sin conexión, cada 5 s. */
  private escuchar(): void {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.pedidoService.get().pipe(catchError(() => EMPTY))),
      takeUntil(this.destroy$)
    ).subscribe(pedidos => {
      this.pedidos = (pedidos as any[])
        .filter(p => !['SERVIDO', 'CANCELADO'].includes(String(p.estado).toUpperCase()))
        .sort((a, b) => String(a.fecha).localeCompare(String(b.fecha)));
      this.cdr.markForCheck();
    });
  }

  /** Los pasos que quedan por delante, en orden (al último se puede saltar directamente). */
  siguientes(pedido: any): EstadoPedido[] {
    const pasos = PASOS_PEDIDO[tipoDePedido(pedido?.tipo_pedido ?? pedido?.tipoPedido)];
    const i = pasos.indexOf(String(pedido?.estado).toUpperCase() as EstadoPedido);
    return pasos.slice(i + 1);
  }

  avanzar(pedido: any, estado: EstadoPedido): void {
    if (this.guardando !== null) return;
    this.guardando = pedido.id;
    this.pedidoService.put({ id: pedido.id, estado } as any).subscribe({
      next: () => {
        this.guardando = null;
        pedido.estado = estado;
        if (estado === 'SERVIDO') {
          this.pedidos = this.pedidos.filter(p => p.id !== pedido.id);
        }
        this.avisos.flotante(`Pedido #${pedido.id}: ${nombreEstado(estado)}`);
        this.cdr.markForCheck();
      },
      error: err => {
        this.guardando = null;
        this.avisos.flotante(err?.error?.message || 'No se ha podido cambiar el pedido. Inténtalo de nuevo.', 'error');
        this.cdr.markForCheck();
      }
    });
  }

  cancelacionDe(pedido: any): Cancelacion | null {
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
    if (!c || c.id !== pedido.id || !c.motivo || c.enviando) return;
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
        this.cdr.markForCheck();
      },
      error: err => {
        c.enviando = false;
        this.avisos.flotante(err?.error?.message || 'No se ha podido cancelar el pedido. Inténtalo de nuevo.', 'error');
        this.cdr.markForCheck();
      }
    });
  }

  nombreProducto(linea: any): string {
    return linea?.producto_nombre || linea?.producto?.nombre || 'Producto';
  }
}
