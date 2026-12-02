import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { AjustesService } from '../../services/ajustes.service';

@Component({
    selector: 'app-contacto',
    templateUrl: './contacto.component.html',
    styleUrls: ['./contacto.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class ContactoComponent {
  private readonly ajustesService = inject(AjustesService);

  /** Nombre, direccion, telefono y correo del local: null mientras llegan. */
  readonly ajustes = this.ajustesService.ajustes;

  constructor() {
    this.ajustesService.cargar();
  }

  /** Para el enlace tel:, sin espacios. */
  sinEspacios(telefono: string): string {
    return telefono.replace(/\s/g, '');
  }
}
