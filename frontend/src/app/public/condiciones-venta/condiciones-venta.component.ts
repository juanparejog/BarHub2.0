import { Component, ChangeDetectionStrategy, computed, inject } from '@angular/core';
import { AjustesService } from '../../services/ajustes.service';

/**
 * Condiciones de venta del local: quién vende (el titular del local, no BarHub), precios, pago,
 * cancelación y devoluciones, desistimiento y reclamaciones. Se rellenan con los ajustes del local, y
 * el cliente las acepta al pagar con tarjeta (el servidor no cobra sin ello).
 */
@Component({
    selector: 'app-condiciones-venta',
    templateUrl: './condiciones-venta.component.html',
    // Mismo aspecto que el aviso legal
    styleUrls: ['../terminos-condiciones/terminos-condiciones.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class CondicionesVentaComponent {
  private readonly ajustesService = inject(AjustesService);

  readonly ajustes = this.ajustesService.ajustes;
  /** Quien vende: el titular del local si esta en los ajustes; si no, el propio local. */
  readonly vendedor = computed(() => this.ajustes()?.titular || this.ajustes()?.nombre || '');
  readonly minutosCancelacion = computed(() => this.ajustes()?.cancelacionClienteMinutos ?? 0);

  constructor() {
    this.ajustesService.cargar();
  }
}
