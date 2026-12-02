import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { AjustesService } from '../../services/ajustes.service';

@Component({
    selector: 'app-terminos-condiciones',
    templateUrl: './terminos-condiciones.component.html',
    styleUrls: ['./terminos-condiciones.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class TerminosCondicionesComponent {
  private readonly ajustesService = inject(AjustesService);

  /** Datos del local para el aviso legal (nombre, titular, NIF, direccion y correo). */
  readonly ajustes = this.ajustesService.ajustes;

  constructor() {
    this.ajustesService.cargar();
  }
}
