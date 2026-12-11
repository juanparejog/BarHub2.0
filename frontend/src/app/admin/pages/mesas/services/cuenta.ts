import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Lo pedido por un comensal de la mesa. La clave vacía es lo pedido sin nombre (lo de la mesa). */
export interface ComensalCuenta {
  clave: string;
  nombre: string | null;
  total: number;
  pendiente: number;
  pedidos: number[];
}

export interface LineaCuenta {
  id_producto: number;
  producto_nombre?: string | null;
  cantidad: number;
  precio_unitario: number;
  sin?: string[];
  nota?: string | null;
}

export interface PedidoCuenta {
  id: number;
  fecha: string;
  estado: string;
  estado_pago: string;
  metodo_pago: string;
  precio_total: number;
  comensal?: string | null;
  motivo_cancelacion?: string | null;
  detalles: LineaCuenta[];
}

/** La cuenta de una mesa como la ve el personal (GET /cuentas/...). */
export interface CuentaMesa {
  id: number;
  mesaId: number;
  mesa: string;
  abiertaEn: string;
  total: number;
  pagado: number;
  pendiente: number;
  /** Si el local separa la cuenta por comensal (ajustes); si no, comensales llega vacío. */
  porComensal: boolean;
  /** Lo que falta para poder cerrarla; null si se puede. */
  noSePuedeCerrar: string | null;
  comensales: ComensalCuenta[];
  pedidos: PedidoCuenta[];
}

/** En efectivo o con el datáfono del local (en la caja cuenta como tarjeta). */
export type MetodoCobro = 'EFECTIVO' | 'DATAFONO';

/** Cuentas de las mesas: solo para el personal. */
@Injectable({ providedIn: 'root' })
export class CuentaService {

  private readonly url = `${environment.urlBackendSpring}/cuentas`;

  constructor(private readonly http: HttpClient) {}

  abiertas(): Observable<CuentaMesa[]> {
    return this.http.get<CuentaMesa[]>(`${this.url}/abiertas`);
  }

  deMesa(mesaId: number): Observable<CuentaMesa> {
    return this.http.get<CuentaMesa>(`${this.url}/mesa/${mesaId}`);
  }

  /** Cobra todo lo pendiente o, con la clave de un comensal, solo lo suyo. */
  cobrar(id: number, metodo: MetodoCobro, comensal: string | null = null): Observable<CuentaMesa> {
    return this.http.post<CuentaMesa>(`${this.url}/${id}/cobrar`, { metodo, comensal });
  }

  cerrar(id: number): Observable<CuentaMesa> {
    return this.http.post<CuentaMesa>(`${this.url}/${id}/cerrar`, {});
  }

  /** Pasa la cuenta a otra mesa libre (los clientes se cambian de sitio). */
  mover(id: number, mesa: number): Observable<CuentaMesa> {
    return this.http.post<CuentaMesa>(`${this.url}/${id}/mover`, { mesa });
  }
}

/**
 * Lo que toca a cada uno si se paga a partes iguales, en céntimos para no perder ninguno: los que
 * sobran se reparten de uno en uno entre los primeros. 10 € entre 3: 3,34 + 3,33 + 3,33.
 */
export function partesIguales(total: number, personas: number): number[] {
  const n = Math.max(1, Math.floor(personas));
  const centimos = Math.round(total * 100);
  const base = Math.floor(centimos / n);
  const sobran = centimos - base * n;
  return Array.from({ length: n }, (_, i) => (base + (i < sobran ? 1 : 0)) / 100);
}
