import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';
import { Plano } from './plano';

/** Plano de la sala: el personal lo lee; solo el administrador lo guarda, entero y con su versión. */
@Injectable({ providedIn: 'root' })
export class PlanoService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/plano`;

  leer(): Observable<Plano> {
    return this.http.get<Plano>(this.url);
  }

  /** 409 si otro administrador lo ha cambiado desde que se leyó; 400 con el motivo si algo no cabe. */
  guardar(plano: Plano): Observable<Plano> {
    return this.http.put<Plano>(this.url, plano);
  }
}
