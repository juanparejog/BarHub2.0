import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { Idioma } from '../shared/i18n/idiomas';

/** Ajustes del local: lo que cambia de un bar a otro (ver GET /ajustes en docs/backend.md). */
export interface AjustesLocal {
  nombre: string;
  presentacionEs: string;
  presentacionPt: string | null;
  presentacionEn: string | null;
  horarioEs: string;
  horarioPt: string | null;
  horarioEn: string | null;
  direccion: string;
  enlaceMaps: string | null;
  telefono: string | null;
  correo: string | null;
  instagram: string | null;
  facebook: string | null;
  tiktok: string | null;
  x: string | null;
  carrusel: boolean;
  pedidoEnMesa: boolean;
  pedidoRecoger: boolean;
  pedidoDomicilio: boolean;
  pagoEfectivo: boolean;
  cajaActiva: boolean;
  pantallaCocina: boolean;
  cuentasCliente: boolean;
  colorPrincipal: string | null;
  colorAcento: string | null;
  titular: string | null;
  nif: string | null;
}

/** Red social con su enlace, para pintar los iconos de la portada. */
export interface RedSocial {
  nombre: string;
  icono: string;
  enlace: string;
}

/** La presentación o el horario en el idioma elegido; si el bar no lo ha traducido, en español. */
export function textoEnIdioma(ajustes: AjustesLocal, campo: 'presentacion' | 'horario', idioma: Idioma): string {
  if (idioma === 'pt') {
    return (campo === 'presentacion' ? ajustes.presentacionPt : ajustes.horarioPt) ?? textoEnIdioma(ajustes, campo, 'es');
  }
  if (idioma === 'en') {
    return (campo === 'presentacion' ? ajustes.presentacionEn : ajustes.horarioEn) ?? textoEnIdioma(ajustes, campo, 'es');
  }
  return campo === 'presentacion' ? ajustes.presentacionEs : ajustes.horarioEs;
}

/** Las redes que tiene el bar, en orden fijo. */
export function redesSociales(ajustes: AjustesLocal): RedSocial[] {
  const redes: Array<[string, string, string | null]> = [
    ['Instagram', 'bi-instagram', ajustes.instagram],
    ['Facebook', 'bi-facebook', ajustes.facebook],
    ['TikTok', 'bi-tiktok', ajustes.tiktok],
    ['X', 'bi-twitter-x', ajustes.x]
  ];
  return redes
    .filter((red): red is [string, string, string] => !!red[2])
    .map(([nombre, icono, enlace]) => ({ nombre, icono, enlace }));
}

/** Enlace para abrir el local en Google Maps: el que ha puesto el bar o, si no hay, una búsqueda con su dirección. */
export function enlaceMapa(ajustes: AjustesLocal): string {
  return ajustes.enlaceMaps ?? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(ajustes.direccion)}`;
}

/**
 * Lee los ajustes una vez y los comparte como señal (null mientras llegan o si fallan). El
 * administrador los guarda con {@link guardar}, que también actualiza la señal.
 */
@Injectable({ providedIn: 'root' })
export class AjustesService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/ajustes`;
  private readonly valor = signal<AjustesLocal | null>(null);
  private pedidos = false;

  readonly ajustes = this.valor.asReadonly();

  /** Pide los ajustes si aún no se han pedido. Si fallan, se puede volver a llamar. */
  cargar(): void {
    if (this.pedidos) {
      return;
    }
    this.pedidos = true;
    this.http.get<AjustesLocal>(this.url).subscribe({
      next: ajustes => this.valor.set(ajustes),
      error: () => (this.pedidos = false)
    });
  }

  /** Los ajustes recién leídos del servidor, sin la copia compartida (para el formulario del administrador). */
  leer(): Observable<AjustesLocal> {
    return this.http.get<AjustesLocal>(this.url);
  }

  /** Guarda todos los ajustes. Si el servidor los rechaza, responde 400 con `errores`. */
  guardar(ajustes: AjustesLocal): Observable<AjustesLocal> {
    return this.http.put<AjustesLocal>(this.url, ajustes).pipe(tap(guardados => this.valor.set(guardados)));
  }
}
