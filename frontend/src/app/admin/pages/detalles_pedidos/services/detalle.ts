import { Injectable } from "@angular/core";
import { HttpHeaders, HttpClient } from '@angular/common/http';
import { Observable } from "rxjs";
import { environment } from "src/environments/environment";
import { DetallesPedido } from "../interface/detalle";

/** Líneas de pedido, solo de lectura: se crean con su pedido y no se cambian ni se borran. */
@Injectable({ providedIn: 'root' })
export class DetallesService {
  private readonly URL_DETALLES = `${environment.urlBackendSpring}/detalles_pedidos/`;

  constructor(private readonly httpClient: HttpClient) { }

  private getHeaders(): HttpHeaders {
    const token = localStorage.getItem('token');
    return new HttpHeaders({
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${token || ''}`
    });
  }

  get(): Observable<DetallesPedido[]> {
    return this.httpClient.get<DetallesPedido[]>(this.URL_DETALLES, { headers: this.getHeaders() });
  }

  getId(id: string | number): Observable<DetallesPedido> {
    return this.httpClient.get<DetallesPedido>(`${this.URL_DETALLES}${id}`, { headers: this.getHeaders() });
  }

  getByPedidoId(idPedido: number): Observable<DetallesPedido[]> {
    return this.httpClient.get<DetallesPedido[]>(`${this.URL_DETALLES}pedido/${idPedido}`, { headers: this.getHeaders() });
  }
}