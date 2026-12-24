import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { AccesoService } from './acceso.service';

/**
 * Si el personal tiene que usar la verificación en dos pasos para entrar o decide cada uno. Va aparte
 * del formulario de los ajustes: se guarda al momento y pide confirmar la identidad.
 */
@Component({
  selector: 'app-acceso-ajustes',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Las mismas secciones que el resto de los ajustes
  styleUrls: ['./ajustes-local.component.css'],
  template: `
    <fieldset class="crud-card ajustes-seccion" data-testid="ajustes-acceso">
      <legend>Acceso del personal</legend>
      @if (obligatoria() !== null) {
        <div class="form-check form-switch">
          <input #casilla id="aj-dosPasos" class="form-check-input" type="checkbox" [checked]="obligatoria()"
                 [disabled]="guardando()" (change)="cambiar(casilla)" aria-describedby="aj-dosPasos-ayuda">
          <label for="aj-dosPasos" class="form-check-label">Exigir la verificación en dos pasos</label>
        </div>
        <div id="aj-dosPasos-ayuda" class="form-text ajustes-ayuda-casilla">
          @if (obligatoria()) {
            El administrador y los empleados entran con su contraseña y el código de una app del móvil. Quien no la tenga la configura la próxima vez que entre.
          } @else {
            El personal entra solo con su contraseña. Quien quiera la activa en Mi perfil, Seguridad, y a quien ya la tiene se le sigue pidiendo. Recomendable al menos para el administrador.
          }
          Este cambio se guarda al momento.
        </div>
      }
      @if (mensaje(); as m) {
        <output class="d-block small mt-2" [class.text-success]="m.ok" [class.text-danger]="!m.ok" data-testid="ajustes-acceso-resultado">{{ m.texto }}</output>
      }
    </fieldset>
  `
})
export class AccesoAjustesComponent implements OnInit {
  private readonly acceso = inject(AccesoService);

  /** null mientras no se sabe. */
  readonly obligatoria = signal<boolean | null>(null);
  readonly guardando = signal(false);
  readonly mensaje = signal<{ ok: boolean; texto: string } | null>(null);

  ngOnInit(): void {
    this.acceso.leer().subscribe({
      next: a => this.obligatoria.set(a.dosPasosObligatoria),
      error: () => this.mensaje.set({ ok: false, texto: 'No se pudo leer cómo entra el personal. Recarga la página.' })
    });
  }

  cambiar(casilla: HTMLInputElement): void {
    const dosPasosObligatoria = casilla.checked;
    this.guardando.set(true);
    this.mensaje.set(null);
    this.acceso.guardar({ dosPasosObligatoria }).subscribe({
      next: a => {
        this.guardando.set(false);
        this.obligatoria.set(a.dosPasosObligatoria);
        this.mensaje.set({
          ok: true,
          texto: a.dosPasosObligatoria
            ? 'Guardado: el personal tiene que usar la verificación en dos pasos.'
            : 'Guardado: la verificación en dos pasos es opcional para el personal.'
        });
      },
      error: (error: HttpErrorResponse) => {
        this.guardando.set(false);
        // La casilla vuelve a como estaba: el servidor no lo ha cambiado
        casilla.checked = this.obligatoria() === true;
        // Si cancela la ventana de confirmar su identidad no hace falta otro aviso
        if (error.error?.code !== 'REAUTENTICACION_REQUERIDA') {
          this.mensaje.set({ ok: false, texto: 'No se pudo guardar. Inténtalo de nuevo.' });
        }
      }
    });
  }
}
