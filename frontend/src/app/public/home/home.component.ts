import { Component, ChangeDetectionStrategy, computed, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { AjustesService, enlaceMapa, redesSociales, textoEnIdioma } from '../../services/ajustes.service';
import { IdiomaService } from '../../shared/i18n/idioma.service';

@Component({
    selector: 'app-home',
    templateUrl: './home.component.html',
    styleUrls: ['./home.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class HomeComponent {
  private readonly ajustesService = inject(AjustesService);
  private readonly idiomaService = inject(IdiomaService);

  /** Los botones de inicio de sesion y registro solo se muestran sin sesion. */
  readonly isAuthenticated$: Observable<boolean>;

  /** Datos del local (nombre, presentacion, horario, contacto, redes...): null mientras llegan. */
  readonly ajustes = this.ajustesService.ajustes;
  readonly presentacion = computed(() => {
    const a = this.ajustes();
    return a ? textoEnIdioma(a, 'presentacion', this.idiomaService.idioma()) : '';
  });
  readonly horario = computed(() => {
    const a = this.ajustes();
    return a ? textoEnIdioma(a, 'horario', this.idiomaService.idioma()) : '';
  });
  readonly redes = computed(() => {
    const a = this.ajustes();
    return a ? redesSociales(a) : [];
  });
  /** tel: sin espacios, para llamar desde el movil. */
  readonly enlaceTelefono = computed(() => 'tel:' + (this.ajustes()?.telefono ?? '').replace(/\s/g, ''));
  readonly mapa = computed(() => {
    const a = this.ajustes();
    return a ? enlaceMapa(a) : '';
  });

  constructor(authService: AuthService) {
    this.isAuthenticated$ = authService.isAuthenticated$;
    this.ajustesService.cargar();
  }
}
