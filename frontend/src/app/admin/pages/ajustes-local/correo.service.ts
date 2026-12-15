import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Cómo está el correo del servidor (GET /correo/estado). */
export interface EstadoCorreo {
  /** Servidor SMTP; null si no hay ninguno. */
  servidor: string | null;
  puerto: number;
  /** Los correos salen de verdad: hay servidor y no es Mailpit. */
  real: boolean;
  cifrado: boolean;
  remitente: string;
}

/** El correo de la aplicación para el administrador: su estado y un correo de prueba. */
@Injectable({ providedIn: 'root' })
export class CorreoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/correo`;

  estado(): Observable<EstadoCorreo> {
    return this.http.get<EstadoCorreo>(`${this.url}/estado`);
  }

  /** Manda un correo de prueba a la dirección del administrador. */
  prueba(): Observable<{ enviadoA: string; real: boolean }> {
    return this.http.post<{ enviadoA: string; real: boolean }>(`${this.url}/prueba`, {});
  }
}
