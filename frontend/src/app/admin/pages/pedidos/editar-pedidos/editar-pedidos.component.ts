import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from "@angular/forms";
import { ActivatedRoute, Router } from "@angular/router";
import { switchMap } from 'rxjs';
import { PedidoService } from "../services/pedido";
import { Pedido } from "../interface/pedido";
import {
  EstadoPago, EstadoPedido, ICONO_TIPO, MOTIVOS_DEL_PERSONAL, MotivoCancelacion, TipoPedido, claseTipo, estadosPosibles,
  nombreEstado, nombreEstadoPago, nombreMotivo, tipoDePedido
} from 'src/app/shared/estados';
import { AvisoService } from 'src/app/shared/avisos/aviso.service';

/**
 * Edición de un pedido desde el panel. Solo deja cambiar lo que el servidor cambia (PUT /pedidos/{id}):
 * el paso (uno atrás o cualquiera de los siguientes de su tipo), el cobro en efectivo y, si se lleva o
 * se recoge, la dirección y el teléfono. Lo demás (cliente, tipo, mesa, fecha y total) se muestra pero
 * no se edita: el total sale de los precios de la carta. Los pedidos se crean desde la carta y no se
 * borran: se cancelan con su motivo, y un pedido cancelado ya no cambia.
 */
@Component({
    selector: 'app-editar-pedido',
    templateUrl: './editar-pedido.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class EditarPedidoComponent implements OnInit {

  /** Los pasos a los que puede ir este pedido, y las formas de dejar su cobro. */
  estados: EstadoPedido[] = [];
  estadosPago: EstadoPago[] = [];
  readonly motivos = MOTIVOS_DEL_PERSONAL;
  readonly nombreMotivo = nombreMotivo;
  readonly nombreEstado = nombreEstado;
  readonly nombreEstadoPago = nombreEstadoPago;
  readonly claseTipo = claseTipo;
  readonly ICONO_TIPO = ICONO_TIPO;

  pedido: Pedido | null = null;
  tipo: TipoPedido = 'MESA';
  error = '';
  guardando = false;

  /** Cancelar desde el panel: motivo de la lista y nota opcional. */
  motivoCancelacion: MotivoCancelacion | '' = '';
  notaCancelacion = '';
  cancelando = false;

  readonly formulario: FormGroup;

  constructor(
    private readonly activatedRoute: ActivatedRoute,
    private readonly fb: FormBuilder,
    private readonly router: Router,
    private readonly pedidoService: PedidoService,
    private readonly avisos: AvisoService
  ) {
    this.formulario = this.fb.group({
      estado: ['PENDIENTE', Validators.required],
      estado_pago: ['PENDIENTE', Validators.required],
      direccion_envio: ['', Validators.maxLength(255)],
      telefono_contacto: ['', Validators.maxLength(20)]
    });
  }

  ngOnInit(): void {
    this.activatedRoute.params
      .pipe(switchMap(({ id }) => this.pedidoService.getId(id)))
      .subscribe({
        next: pedido => this.cargar(pedido),
        error: () => void this.router.navigate(['/admin/gestionar-pedidos'])
      });
  }

  private cargar(pedido: Pedido): void {
    this.pedido = pedido;
    this.tipo = tipoDePedido(pedido.tipo_pedido);
    const estado = String(pedido.estado ?? 'PENDIENTE').toUpperCase();
    const pago = String(pedido.estado_pago ?? 'PENDIENTE').toUpperCase() as EstadoPago;
    this.estados = estadosPosibles(this.tipo, estado);
    // En efectivo se cobra o se anula el cobro; con tarjeta lo confirma Stripe y se devuelve cancelando
    const enEfectivo = String(pedido.metodo_pago ?? '').toLowerCase() === 'efectivo';
    this.estadosPago = enEfectivo && !this.cancelado && (pago === 'PENDIENTE' || pago === 'COMPLETADO')
      ? ['PENDIENTE', 'COMPLETADO']
      : [pago];
    this.formulario.reset({
      estado,
      estado_pago: pago,
      direccion_envio: pedido.direccion_envio ?? '',
      telefono_contacto: pedido.telefono_contacto ?? ''
    });
    if (this.cancelado) {
      this.formulario.disable();
    }
  }

  get cancelado(): boolean {
    return String(this.pedido?.estado ?? '').toUpperCase() === 'CANCELADO';
  }

  /** Se puede cancelar mientras no está entregado ni cancelado. */
  get cancelable(): boolean {
    const estado = String(this.pedido?.estado ?? '').toUpperCase();
    return !!this.pedido && estado !== 'SERVIDO' && estado !== 'CANCELADO';
  }

  cancelar(): void {
    if (!this.pedido?.id || !this.motivoCancelacion || this.cancelando) {
      return;
    }
    this.cancelando = true;
    this.error = '';
    this.pedidoService.cancelar(this.pedido.id, this.motivoCancelacion, this.notaCancelacion.trim() || null).subscribe({
      next: ({ pedido, aviso }) => {
        this.cancelando = false;
        if (aviso) {
          this.avisos.error({ titulo: `Pedido #${pedido.id} cancelado`, mensaje: aviso });
        } else {
          this.avisos.flotante(`Pedido #${pedido.id} cancelado`);
        }
        void this.router.navigate(['/admin/gestionar-pedidos']);
      },
      error: err => {
        this.cancelando = false;
        this.error = err?.error?.message || 'No se ha podido cancelar el pedido. Inténtalo de nuevo.';
      }
    });
  }

  get total(): number {
    return Number(this.pedido?.precioTotal ?? this.pedido?.precio_total ?? this.pedido?.total ?? 0);
  }

  guardar(): void {
    if (!this.pedido?.id || this.formulario.invalid || this.guardando) {
      this.formulario.markAllAsTouched();
      return;
    }
    const datos = this.formulario.value;
    const cambios: Partial<Pedido> = {
      id: this.pedido.id,
      estado: datos.estado,
      estado_pago: datos.estado_pago
    };
    if (this.tipo === 'DOMICILIO') {
      cambios.direccion_envio = datos.direccion_envio.trim();
    }
    if (this.tipo !== 'MESA') {
      cambios.telefono_contacto = datos.telefono_contacto.trim();
    }

    this.guardando = true;
    this.error = '';
    this.pedidoService.put(cambios).subscribe({
      next: () => void this.router.navigate(['/admin/gestionar-pedidos']),
      error: err => {
        this.guardando = false;
        this.error = err?.error?.message || 'No se ha podido guardar el pedido. Inténtalo de nuevo.';
      }
    });
  }
}
