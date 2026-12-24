import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Cómo entra el personal (GET y PUT /ajustes/acceso). No sale en los ajustes públicos. */
export interface AccesoPersonal {
  /** Si el administrador y los empleados tienen que usar la verificación en dos pasos. */
  dosPasosObligatoria: boolean;
}

@Injectable({ providedIn: 'root' })
export class AccesoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/ajustes/acceso`;

  leer(): Observable<AccesoPersonal> {
    return this.http.get<AccesoPersonal>(this.url);
  }

  /** El servidor puede pedir antes el código o la contraseña: lo resuelve el interceptor con su ventana. */
  guardar(acceso: AccesoPersonal): Observable<AccesoPersonal> {
    return this.http.put<AccesoPersonal>(this.url, acceso);
  }
}
