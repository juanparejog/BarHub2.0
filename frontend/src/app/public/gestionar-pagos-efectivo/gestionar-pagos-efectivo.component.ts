import { Component, OnInit, OnDestroy, ChangeDetectionStrategy } from '@angular/core';
import { EMPTY, Subject } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { PedidoService } from '../services/pedido';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { Pedido } from '../../public/interface/pedido';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { TipoPedido, claseTipo, tipoDePedido } from '../../shared/estados';

const EUROS = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });

@Component({
    selector: 'app-gestionar-pagos-efectivo',
    templateUrl: './gestionar-pagos-efectivo.component.html',
    styleUrls: ['./gestionar-pagos-efectivo.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class GestionarPagosEfectivoComponent implements OnInit, OnDestroy {
  pedidosPendientes: Pedido[] = [];
  cargando: boolean = false;
  
  pedidoSeleccionado: Pedido | null = null;
  montoEntregado: number = 0;
  cambioDevolver: number = 0;

  private readonly destroy$ = new Subject<void>();

  constructor(
    private readonly pedidoService: PedidoService,
    private readonly tiempoReal: TiempoRealService,
    private readonly avisos: AvisoService
  ) {}

  /** Se recarga cuando entra o cambia un pedido (aviso del servidor) y, sin conexión, cada 5 s. */
  ngOnInit(): void {
    this.cargando = true;
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.pedidoService.getPendientesEfectivo().pipe(catchError(err => {
        console.error('Error al cargar pedidos pendientes de pago:', err);
        this.cargando = false;
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe(pedidos => this.ponerPendientes(pedidos));
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  /**
   * Pone la lista nueva. Si el pedido que se estaba cobrando ya no está (lo ha cobrado otra persona),
   * se quita la selección para no cobrarlo dos veces.
   */
  private ponerPendientes(pedidos: Pedido[] | null): void {
    this.pedidosPendientes = pedidos || [];
    this.cargando = false;
    const seleccionado = this.pedidoSeleccionado;
    if (seleccionado) {
      this.pedidoSeleccionado = this.pedidosPendientes.find(p => p.id === seleccionado.id) ?? null;
    }
  }

  cargarPedidosPendientesDePago(): void {
    this.pedidoService.getPendientesEfectivo().subscribe({
      next: (pedidos) => this.ponerPendientes(pedidos),
      error: (err) => {
        console.error('Error al cargar pedidos pendientes de pago:', err);
        this.cargando = false;
      }
    });
  } 

  seleccionarPedido(pedido: Pedido): void {
    this.pedidoSeleccionado = pedido;
    const total = pedido.precioTotal ?? (pedido as any).precio_total ?? (pedido as any).total ?? 0;
    this.montoEntregado = Number(total);
    this.calcularCambio();
  }

  calcularCambio(): void {
    if (this.pedidoSeleccionado) {
      const total = this.pedidoSeleccionado.precioTotal ?? (this.pedidoSeleccionado as any).precio_total ?? (this.pedidoSeleccionado as any).total ?? 0;
      const cambio = this.montoEntregado - total;
      this.cambioDevolver = Math.max(cambio, 0);
    }
  }

  sumarEfectivo(cantidad: number): void {
    const actual = Number.parseFloat(this.montoEntregado as any) || 0;
    this.montoEntregado = Number.parseFloat((actual + cantidad).toFixed(2));
    this.calcularCambio();
  }

  getTotalPendiente(): number {
    if (!this.pedidosPendientes) return 0;
    return this.pedidosPendientes.reduce((acc, p) => acc + (p.precioTotal ?? (p as any).precio_total ?? 0), 0);
  }

  confirmarCobroEfectivo(): void {
    if (!this.pedidoSeleccionado) return;
  
    const total = this.pedidoSeleccionado.precioTotal ?? (this.pedidoSeleccionado as any).precio_total ?? (this.pedidoSeleccionado as any).total ?? 0;
  
    if (this.montoEntregado < total) {
      this.avisos.flotante('El importe entregado es menor que el total del pedido.', 'error');
      return;
    }

    // El servidor solo cambia lo que recibe: aquí, que el pedido queda cobrado
    const payloadActualizacion = { id: this.pedidoSeleccionado.id, estado_pago: 'COMPLETADO' };

    this.pedidoService.put(payloadActualizacion).subscribe({
      next: () => {
        const entregado = Number(this.montoEntregado);
        this.avisos.exito({
          titulo: 'Cobro registrado',
          mensaje: `El pedido #${payloadActualizacion.id} queda pagado en efectivo.`,
          detalles: [
            { etiqueta: 'Total', valor: EUROS.format(Number(total)) },
            { etiqueta: 'Entregado', valor: EUROS.format(entregado) },
            { etiqueta: 'Cambio', valor: EUROS.format(Math.max(entregado - Number(total), 0)) }
          ]
        });
        this.pedidoSeleccionado = null;
        this.cargarPedidosPendientesDePago();
      },
      error: (err) => {
        console.error('Error al procesar el pago:', err);
        this.avisos.flotante('No se ha podido registrar el cobro. Inténtalo de nuevo.', 'error');
      }
    });
  }

  /* Sin pedido (aún no hay ninguno elegido) se trata como para recoger, que no necesita mesa. */
  private tipo(pedido: any): TipoPedido {
    return pedido ? tipoDePedido(pedido.tipoPedido ?? pedido.tipo_pedido) : 'RECOGER';
  }

  /** Clase con el color del tipo (tipo-mesa, tipo-recoger o tipo-domicilio). */
  getTipoPedidoClass(pedido: any): string {
    return claseTipo(this.tipo(pedido));
  }

  getTipoPedidoIcon(pedido: any): string {
    switch (this.tipo(pedido)) {
      case 'DOMICILIO':
        return 'delivery_dining';
      case 'MESA':
        return 'table_restaurant';
      default:
        return 'shopping_bag';
    }
  }

  getTipoPedidoLabel(pedido: any): string {
    switch (this.tipo(pedido)) {
      case 'DOMICILIO':
        return 'A Domicilio';
      case 'RECOGER':
        return 'Recoger en Tienda';
      default: {
        const mesa = pedido.idMesa ?? pedido.mesaId ?? pedido.id_mesa;
        return (mesa && Number(mesa) > 0) ? `Mesa ${mesa}` : 'Mesa Local';
      }
    }
  }

  getTipoPedidoSubtext(pedido: any): string {
    switch (this.tipo(pedido)) {
      case 'DOMICILIO':
        return 'Entrega a Domicilio';
      case 'RECOGER':
        return 'Pedido para Recoger en Tienda';
      default: {
        const mesa = pedido.idMesa ?? pedido.mesaId ?? pedido.id_mesa;
        return (mesa && Number(mesa) > 0) ? `Mesa ${mesa}` : 'Mesa Local';
      }
    }
  }

  cobrarExacto(): void {
    if (this.pedidoSeleccionado) {
      const total = this.pedidoSeleccionado.precioTotal ?? (this.pedidoSeleccionado as any).precio_total ?? 0;
      this.montoEntregado = Number(total);
      this.calcularCambio();
    }
  }
}