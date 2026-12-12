import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';

export type FormaDePedir = 'MESA' | 'RECOGER' | 'DOMICILIO';

/** Por qué ahora no se puede pedir de una forma: apagada en los ajustes, en pausa o fuera de horario. */
export type Cierre = 'DESACTIVADO' | 'PAUSA' | 'HORARIO';

/** Cómo está ahora una forma de pedir (GET /pedidos/disponibilidad). Las horas, de Madrid. */
export interface EstadoPedidos {
  tipo: FormaDePedir;
  /** Si el local la acepta en sus ajustes. */
  admite: boolean;
  /** Si un cliente puede pedir ahora. El personal puede anotar pedidos igualmente. */
  abierto: boolean;
  cerrado: Cierre | null;
  /** Lo que ha escrito el personal al pausarla; lo ve el cliente. */
  motivoPausa: string | null;
  /** Cuándo se reanuda sola la pausa (null: hasta que alguien la quite). */
  pausaHasta: string | null;
  /** Cuándo se podrá volver a pedir, si se sabe. */
  abre: string | null;
  /** Cuánto se tarda ahora (los de serie más los de más); null si el local no da estimación. */
  minutos: number | null;
  minutosBase: number;
  minutosExtra: number;
}

/** Hasta cuántos minutos de más se pueden poner (como el servidor). */
export const MINUTOS_EXTRA_MAXIMOS = 120;

/**
 * Si ahora se puede pedir de cada forma y cuánto se tarda. Lo lee cualquiera; la pausa y los minutos
 * de más los cambia el personal (comandas y ajustes) y quedan en la auditoría.
 */
@Injectable({ providedIn: 'root' })
export class DisponibilidadService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/pedidos/disponibilidad`;

  estados(): Observable<EstadoPedidos[]> {
    return this.http.get<EstadoPedidos[]>(this.url);
  }

  /** Pausa una forma de pedir con un motivo opcional y, si se quiere, la hora (HH:MM) a la que vuelve sola. */
  pausar(tipo: FormaDePedir, motivo: string | null, hasta: string | null): Observable<EstadoPedidos> {
    return this.http.put<EstadoPedidos>(`${this.url}/${tipo}/pausa`, { motivo, hasta });
  }

  reanudar(tipo: FormaDePedir): Observable<EstadoPedidos> {
    return this.http.delete<EstadoPedidos>(`${this.url}/${tipo}/pausa`);
  }

  /** Los minutos de más que se tarda ahora (de 0 a 120): se suman a la hora estimada de los pedidos nuevos. */
  minutosExtra(tipo: FormaDePedir, minutos: number): Observable<EstadoPedidos> {
    return this.http.put<EstadoPedidos>(`${this.url}/${tipo}/minutos-extra`, { minutos });
  }
}
