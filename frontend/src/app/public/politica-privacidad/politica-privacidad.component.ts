import { Component, ChangeDetectionStrategy, computed, inject } from '@angular/core';
import { AjustesService } from '../../services/ajustes.service';

/** Política de privacidad. El responsable de los datos es el local (su titular), no BarHub. */
@Component({
    selector: 'app-politica-privacidad',
    templateUrl: './politica-privacidad.component.html',
    styleUrls: ['./politica-privacidad.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class PoliticaPrivacidadComponent {
  private readonly ajustesService = inject(AjustesService);

  readonly ajustes = this.ajustesService.ajustes;
  /** El titular del local si está en los ajustes; si no, el propio local. */
  readonly responsable = computed(() => this.ajustes()?.titular || this.ajustes()?.nombre || '');

  constructor() {
    this.ajustesService.cargar();
  }
}
