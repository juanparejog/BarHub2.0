import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CorreoService, type EstadoCorreo } from './correo.service';

/**
 * El correo en los ajustes del local: si los correos de la aplicación (confirmación de cuentas,
 * recuperación de contraseñas, avisos) salen de verdad o se quedan en Mailpit, y un botón que manda una
 * prueba a la dirección del administrador. El SMTP se configura en el servidor, no aquí.
 */
@Component({
  selector: 'app-correo-ajustes',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Las mismas secciones que el resto de los ajustes
  styleUrls: ['./ajustes-local.component.css'],
  template: `
    <fieldset class="crud-card ajustes-seccion" data-testid="ajustes-correo">
      <legend>Correo</legend>
      @if (estado(); as e) {
        @if (e.real) {
          <p class="mb-2">
            Los correos salen por <strong>{{ e.servidor }}</strong> (puerto {{ e.puerto }}) como «{{ e.remitente }}».
            @if (!e.cifrado) {
              <span class="d-block text-danger-emphasis small mt-1">Van sin cifrar: pon MAIL_STARTTLS=true (puerto 587) o MAIL_SSL=true (465) en el servidor.</span>
            }
          </p>
        } @else {
          <p class="mb-2 text-warning-emphasis" data-testid="ajustes-correo-mailpit">
            Los correos no salen: se quedan en {{ e.servidor || 'ningún servidor' }}. Para que lleguen la confirmación de
            las cuentas y la recuperación de contraseñas hace falta el SMTP real en el servidor (MAIL_HOST y compañía).
          </p>
        }
      }
      <p class="form-text mt-0">La prueba va a tu correo. Si no llega en unos minutos, mira en «correo no deseado»: entonces faltan SPF, DKIM o DMARC en el dominio.</p>
      <button type="button" class="btn btn-outline-secondary btn-sm" (click)="probar()" [disabled]="enviando()"
              data-testid="ajustes-correo-prueba">
        <i class="bi bi-envelope-check me-1" aria-hidden="true"></i>{{ enviando() ? 'Enviando…' : 'Enviarme un correo de prueba' }}
      </button>
      @if (resultado(); as r) {
        <output class="d-block small mt-2" [class.text-success]="r.ok" [class.text-danger]="!r.ok" data-testid="ajustes-correo-resultado">{{ r.texto }}</output>
      }
    </fieldset>
  `
})
export class CorreoAjustesComponent implements OnInit {
  private readonly correo = inject(CorreoService);

  readonly estado = signal<EstadoCorreo | null>(null);
  readonly enviando = signal(false);
  readonly resultado = signal<{ ok: boolean; texto: string } | null>(null);

  ngOnInit(): void {
    this.correo.estado().subscribe({ next: e => this.estado.set(e), error: () => this.estado.set(null) });
  }

  probar(): void {
    this.enviando.set(true);
    this.resultado.set(null);
    this.correo.prueba().subscribe({
      next: r => {
        this.enviando.set(false);
        this.resultado.set({
          ok: true,
          texto: r.real
            ? `Enviado a ${r.enviadoA}: el servidor de correo lo ha aceptado.`
            : `Enviado a ${r.enviadoA}, pero se ha quedado en Mailpit: no llegará a tu bandeja.`
        });
      },
      error: (error: HttpErrorResponse) => {
        this.enviando.set(false);
        this.resultado.set({ ok: false, texto: error.error?.message || 'No se pudo enviar la prueba.' });
      }
    });
  }
}
