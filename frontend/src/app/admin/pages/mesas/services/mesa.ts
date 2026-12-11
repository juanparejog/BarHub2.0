import { Injectable } from "@angular/core";
import { Observable } from "rxjs";
import { HttpClient } from "@angular/common/http";
import { environment } from "src/environments/environment";
import { Mesa, QrMesa } from "../interface/mesa";

@Injectable({
  providedIn: 'root'
})
export class MesaService {

  private readonly URL_MESAS = `${environment.urlBackendSpring}/mesas/`;

  constructor(
    private readonly httpClient: HttpClient
  ) { }

  //----------------------------------------------------------
  // Funciones para realizar peticiones al backend
  //----------------------------------------------------------

  /**
   * Obtiene todas las mesas
   * @returns devuelve un observable con la lista de mesas
   */
  get(): Observable<Mesa[]> {
    return this.httpClient.get<Mesa[]>(this.URL_MESAS);
  }

  /**
   * Recibe una mesa y la añade
   * @param mesa que se va a añadir
   * @returns un observable con la mesa añadida
   */
  post(mesa: Mesa): Observable<Mesa> {
    return this.httpClient.post<Mesa>(this.URL_MESAS, mesa);
  }

  /**
   * Se busca una mesa con el id que se pasa por parámetros
   * @param id de la mesas que va a buscar
   * @returns un observable con la mesas
   */
   getId(id: string): Observable<Mesa> {
    return this.httpClient.get<Mesa>(`${this.URL_MESAS}${id}`);
  }

  /**
   * Se realiza una petición para actualizar una mesa
   * @param mesa mesa actualizada
   * @returns un observable con la mesa actualizada
   */
  put(mesa: Mesa): Observable<Mesa> {
    const url = `${this.URL_MESAS}${mesa.id}`;
    return this.httpClient.put<Mesa>(url, mesa);
  }

  /**
   * Reserva una mesa o le quita la reserva. Ocupada no se pone a mano: la mesa se ocupa con su primer
   * pedido. Lo pueden hacer los empleados; editar el resto de la mesa (PUT) es cosa del administrador.
   * @param id de la mesa
   * @param estado DISPONIBLE o RESERVADA, en cualquier caja
   * @param nota de la reserva («García, 21:30»), hasta 40 caracteres
   * @returns un observable con la mesa actualizada
   */
  cambiarEstado(id: number, estado: string, nota: string | null = null): Observable<Mesa> {
    return this.httpClient.patch<Mesa>(`${this.URL_MESAS}${id}/estado`, { estado: estado.toUpperCase(), nota });
  }

  /**
   * Enlace del QR de una mesa: su token, que va en la URL de la carta (?mesa=ID&t=TOKEN). Solo el
   * personal lo puede pedir.
   */
  qr(id: number): Observable<QrMesa> {
    return this.httpClient.get<QrMesa>(`${this.URL_MESAS}${id}/qr`);
  }

  /** Token nuevo para el QR de una mesa: el impreso deja de valer. Solo el administrador. */
  renovarQr(id: number): Observable<QrMesa> {
    return this.httpClient.post<QrMesa>(`${this.URL_MESAS}${id}/qr`, {});
  }

  /**
   * Se realiza una petición para eliminar una mesa
   * @param mesa mesa que se va a eliminar
   * @returns un observable con la mesa eliminada
   */
  del(mesa: Mesa): Observable<Mesa> {
    const url = `${this.URL_MESAS}${mesa.id}`;
    return this.httpClient.delete<Mesa>(url);
  }
}