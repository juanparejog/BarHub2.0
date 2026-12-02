import { AuthService } from '../auth.service';
import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { catchError, of } from 'rxjs';
import { environment } from '../../../environments/environment';
import { IdiomaService } from '../../shared/i18n/idioma.service';

@Component({
    selector: 'app-register',
    templateUrl: './register.component.html',
    styleUrls: ['./register.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class RegisterComponent {
  private readonly idiomas = inject(IdiomaService);
  form = {
    username: '',
    email: '',
    password: '',
    nombre: '',
    apellido1: '',
    apellido2: '',
    telefono: '',
    calle: '',
    tipoVivienda: 'casa',
    codigoPostal: ''
  };
  aceptaPoliticas = false;
  confirmPassword = '';
  usernameTaken = false;
  usernameRestricted = false;
  showPassword = false;
  showConfirmPassword = false;
  showToast = false;
  /** Tras registrarse: se muestra el aviso de confirmar el correo en lugar del formulario. */
  registrado = false;
  correoEnviadoA = '';
  toastMessage = '';
  toastType: 'success' | 'error' | 'info' = 'info';

  showToastMessage(message: string, type: 'success' | 'error' | 'info' = 'info') {
    this.toastMessage = message;
    this.toastType = type;
    this.showToast = true;
    setTimeout(() => this.showToast = false, 3000);
  }

  constructor(
    private readonly http: HttpClient,
    private readonly authService: AuthService
  ) {}

  onSubmit(): void {
    this.usernameTaken = false;
    this.usernameRestricted = false;

    // Validación estricta para impedir el username 'default' (sin importar mayúsculas/minúsculas)
    if (this.form.username.trim().toLowerCase() === 'default') {
      this.usernameRestricted = true;
      this.showToastMessage(this.idiomas.t('registro.usuario.reservado'));
      return;
    }
  
    if (this.form.password !== this.confirmPassword) {
      this.showToastMessage(this.idiomas.t('auth.noCoinciden'));
      return;
    }
  
    this.http.post(`${environment.urlBackendSpring}/auth/signup`, this.form)
      .pipe(
        catchError((error) => {
          if (error.status === 400 && String(error.error?.message ?? '').includes('nombre de usuario')) {
            this.usernameTaken = true;
          } else if (error.status === 403) {
            // El local no usa cuentas de cliente (ajustes del local): se pide sin registrarse
            this.showToastMessage(this.idiomas.delServidor(error.error?.message, 'registro.sinCuentas'));
          }
          return of(null);
        })
      )
      .subscribe({
        next: (res) => {
          if (res) {
            // La cuenta no se puede usar hasta abrir el enlace del correo
            this.correoEnviadoA = this.form.email;
            this.registrado = true;
          }
        },
        error: (err) => {
          console.error('❌ Error al registrarse', err);
          if (!this.usernameTaken && !this.usernameRestricted) {
            this.showToastMessage(this.idiomas.t('registro.error'));
          }
        }
      });
  }

  reenviarCorreo(): void {
    this.authService.reenviarConfirmacion(this.form.username).subscribe({
      next: res => this.showToastMessage(this.idiomas.delServidor(res.message, 'auth.reenviado'), 'success'),
      error: () => this.showToastMessage(this.idiomas.t('auth.reenviarError'))
    });
  }
}
