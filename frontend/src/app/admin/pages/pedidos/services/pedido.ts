import { Injectable } from "@angular/core";
import { HttpHeaders, HttpClient } from '@angular/common/http';
import { Observable } from "rxjs";
import { environment } from "src/environments/environment";
import { Pedido } from "../interface/pedido";
import { MotivoCancelacion } from "src/app/shared/estados";

/** Respuesta al cancelar: el pedido y, si hace falta, qué tiene que hacer el personal con el dinero. */
export interface PedidoCancelado {
  pedido: Pedido;
  aviso: string | null;
}

@Injectable({ providedIn: 'root' })
export class PedidoService {
  private readonly URL_PEDIDOS = `${environment.urlBackendSpring}/pedidos`;

  constructor(private readonly httpClient: HttpClient) { }

  // Método auxiliar para obtener cabeceras con Token JWT
  private getHeaders(): HttpHeaders {
    const token = localStorage.getItem('token');
    return new HttpHeaders({
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${token || ''}`
    });
  }

  get(): Observable<Pedido[]> {
    return this.httpClient.get<Pedido[]>(`${this.URL_PEDIDOS}`, { headers: this.getHeaders() });
  }

  getId(id: string | number): Observable<Pedido> {
    return this.httpClient.get<Pedido>(`${this.URL_PEDIDOS}/${id}`, { headers: this.getHeaders() });
  }

  /** Cambia solo los campos que se envían (estado, estado del pago, dirección y teléfono). */
  put(pedido: Partial<Pedido>): Observable<Pedido> {
    return this.httpClient.put<Pedido>(`${this.URL_PEDIDOS}/${pedido.id}`, pedido, { headers: this.getHeaders() });
  }

  /**
   * Cancela el pedido con su motivo (los pedidos no se borran). El servidor devuelve el pago con
   * tarjeta; {@code aviso} dice qué hacer si queda algo a mano (devolver el efectivo).
   */
  cancelar(id: number, motivo: MotivoCancelacion, nota: string | null): Observable<PedidoCancelado> {
    return this.httpClient.post<PedidoCancelado>(`${this.URL_PEDIDOS}/${id}/cancelar`, { motivo, nota },
      { headers: this.getHeaders() });
  }

  postCrearSeguro(dto: any): Observable<any> {
    return this.httpClient.post<any>(`${this.URL_PEDIDOS}`, dto, {
      headers: this.getHeaders()
    });
  }
}