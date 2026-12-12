import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** El stock de un producto como lo ve el personal (GET /stock). */
export interface StockProducto {
  id: number;
  nombre: string;
  tipoProducto: string | null;
  imagen: string | null;
  /** Marcado a mano («la tortilla del día»). */
  agotado: boolean;
  /** Unidades que quedan; null si no se lleva la cuenta. */
  unidades: number | null;
  /** Con estas unidades o menos sale en «Bajo mínimo»; null, sin aviso. */
  minimo: number | null;
  bajoMinimo: boolean;
  /** Si ahora no se puede pedir: agotado a mano, sin unidades o sin un ingrediente que no se puede quitar. */
  sinExistencias: boolean;
  /** El ingrediente que no se puede quitar y se ha agotado (con «Ingredientes y proveedores»); si no, null. */
  ingredienteAgotado?: string | null;
  /** A quién se le piden las unidades (con «Ingredientes y proveedores»); null, a nadie. */
  proveedorId?: number | null;
  proveedor?: string | null;
}

/** Lo que se guarda de un producto: unidades y mínimo (null: sin contar / sin aviso) y agotado a mano. */
export interface AjusteStock {
  unidades: number | null;
  minimo: number | null;
  agotado: boolean;
}

/** API de la pantalla de stock (solo personal; con la función apagada responde 409). */
@Injectable({ providedIn: 'root' })
export class StockService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/stock`;

  listar(): Observable<StockProducto[]> {
    return this.http.get<StockProducto[]>(this.url);
  }

  ajustar(id: number, ajuste: AjusteStock): Observable<StockProducto> {
    return this.http.put<StockProducto>(`${this.url}/${id}`, ajuste);
  }

  /** Suma (o resta, en negativo) unidades sin pisar lo vendido mientras tanto. */
  sumar(id: number, cantidad: number): Observable<StockProducto> {
    return this.http.post<StockProducto>(`${this.url}/${id}/sumar`, { cantidad });
  }
}
