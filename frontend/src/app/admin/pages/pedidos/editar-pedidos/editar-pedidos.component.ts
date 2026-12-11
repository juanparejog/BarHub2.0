import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from "@angular/forms";
import { ActivatedRoute, Router } from "@angular/router";
import { switchMap } from 'rxjs';
import { PedidoService } from "../services/pedido";
import { Pedido } from "../interface/pedido";
import {
  ESTADOS_PAGO, ESTADOS_PEDIDO, ICONO_TIPO, TipoPedido, claseTipo, nombreEstado, nombreEstadoPago, tipoDePedido
} from 'src/app/shared/estados';

/**
 * Edición de un pedido desde el panel. Solo deja cambiar lo que el servidor cambia (PUT /pedidos/{id}):
 * el estado, el cobro y, si se lleva o se recoge, la dirección y el teléfono. Lo demás (cliente, tipo,
 * mesa, fecha y total) se muestra pero no se edita: el total sale de los precios de la carta.
 * Los pedidos se crean desde la carta, no desde aquí.
 */
@Component({
    selector: 'app-editar-pedido',
    templateUrl: './editar-pedido.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class EditarPedidoComponent implements OnInit {

  readonly estados = ESTADOS_PEDIDO;
  readonly estadosPago = ESTADOS_PAGO;
  readonly nombreEstado = nombreEstado;
  readonly nombreEstadoPago = nombreEstadoPago;
  readonly claseTipo = claseTipo;
  readonly ICONO_TIPO = ICONO_TIPO;

  pedido: Pedido | null = null;
  tipo: TipoPedido = 'MESA';
  error = '';
  guardando = false;

  readonly formulario: FormGroup;

  constructor(
    private readonly activatedRoute: ActivatedRoute,
    private readonly fb: FormBuilder,
    private readonly router: Router,
    private readonly pedidoService: PedidoService,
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
    this.formulario.reset({
      estado: String(pedido.estado ?? 'PENDIENTE').toUpperCase(),
      estado_pago: String(pedido.estado_pago ?? 'PENDIENTE').toUpperCase(),
      direccion_envio: pedido.direccion_envio ?? '',
      telefono_contacto: pedido.telefono_contacto ?? ''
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
