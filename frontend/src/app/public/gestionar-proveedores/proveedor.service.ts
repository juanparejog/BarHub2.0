import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Un proveedor (GET /proveedores), con cuántos ingredientes y productos se le piden. */
export interface Proveedor {
  id: number;
  nombre: string;
  /** Solo cifras, con + y prefijo si lo lleva; null si no tiene. */
  telefono: string | null;
  correo: string | null;
  notas: string | null;
  ingredientes: number;
  productos: number;
}

/** Lo que escribe el administrador; vacío se guarda como «sin». */
export interface DatosProveedor {
  nombre: string;
  telefono: string;
  correo: string;
  notas: string;
}

/** Una línea de la lista de la compra. */
export interface LineaCompra {
  tipo: 'INGREDIENTE' | 'PRODUCTO';
  id: number;
  nombre: string;
  /** «Agotado», «Queda poco», «Sin unidades» o «Bajo mínimo». */
  motivo: string;
  /** Las que quedan (productos); null en los ingredientes, que no se cuentan. */
  unidades: number | null;
  minimo: number | null;
  /** Unidades que pedir, hasta el doble del mínimo (productos); null en los ingredientes. */
  sugerido: number | null;
}

/** Lo que hay que pedirle a un proveedor; proveedor null: lo que aún no tiene proveedor. */
export interface GrupoCompra {
  proveedor: Proveedor | null;
  lineas: LineaCompra[];
}

/** Lo que ha llegado: unidades por producto e ingredientes que vuelven a estar disponibles. */
export interface Recepcion {
  proveedorId: number | null;
  productos: { id: number; unidades: number }[];
  ingredientes: number[];
}

/**
 * API de proveedores y lista de la compra (solo personal; dar de alta, cambiar y borrar proveedores, y
 * asignarlos, solo administradores). Con «Ingredientes y proveedores» apagado responde 409.
 */
@Injectable({ providedIn: 'root' })
export class ProveedorService {
  private readonly http = inject(HttpClient);
  private readonly base = environment.urlBackendSpring;
  private readonly url = `${this.base}/proveedores`;

  listar(): Observable<Proveedor[]> {
    return this.http.get<Proveedor[]>(this.url);
  }

  crear(datos: DatosProveedor): Observable<Proveedor> {
    return this.http.post<Proveedor>(this.url, datos);
  }

  editar(id: number, datos: DatosProveedor): Observable<Proveedor> {
    return this.http.put<Proveedor>(`${this.url}/${id}`, datos);
  }

  borrar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  listaDeLaCompra(): Observable<GrupoCompra[]> {
    return this.http.get<GrupoCompra[]>(`${this.url}/lista-compra`);
  }

  recibir(recepcion: Recepcion): Observable<{ cambios: string[] }> {
    return this.http.post<{ cambios: string[] }>(`${this.url}/recibir`, recepcion);
  }

  /** A quién se le pide un ingrediente (null: a nadie). Devuelve el ingrediente como en GET /ingredientes. */
  asignarIngrediente<T>(id: number, proveedorId: number | null): Observable<T> {
    return this.http.put<T>(`${this.base}/ingredientes/${id}/proveedor`, { proveedorId });
  }

  /** A quién se le piden las unidades de un producto (null: a nadie). Devuelve el producto como en GET /stock. */
  asignarProducto<T>(id: number, proveedorId: number | null): Observable<T> {
    return this.http.put<T>(`${this.base}/stock/${id}/proveedor`, { proveedorId });
  }
}
