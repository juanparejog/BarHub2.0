import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Como está un ingrediente: no se pesan cantidades, el personal lo marca a ojo. */
export type EstadoIngrediente = 'DISPONIBLE' | 'QUEDA_POCO' | 'AGOTADO';

/** Un ingrediente del catálogo (GET /ingredientes), con los productos que lo llevan y a quién se le pide. */
export interface IngredienteCatalogo {
  id: number;
  nombre: string;
  estado: EstadoIngrediente;
  productos: string[];
  /** Su proveedor (id y nombre); null, a nadie todavía. */
  proveedorId?: number | null;
  proveedor?: string | null;
}

/** API del catálogo de ingredientes (solo personal; añadir, renombrar y borrar, solo administradores). */
@Injectable({ providedIn: 'root' })
export class IngredienteService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/ingredientes`;

  listar(): Observable<IngredienteCatalogo[]> {
    return this.http.get<IngredienteCatalogo[]>(this.url);
  }

  cambiarEstado(id: number, estado: EstadoIngrediente): Observable<IngredienteCatalogo> {
    return this.http.put<IngredienteCatalogo>(`${this.url}/${id}/estado`, { estado });
  }

  crear(nombre: string): Observable<IngredienteCatalogo> {
    return this.http.post<IngredienteCatalogo>(this.url, { nombre });
  }

  renombrar(id: number, nombre: string): Observable<IngredienteCatalogo> {
    return this.http.put<IngredienteCatalogo>(`${this.url}/${id}`, { nombre });
  }

  borrar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
