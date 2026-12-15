import { DOCUMENT, Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, of, shareReplay, tap } from 'rxjs';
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
  /** Lo que tienen que sumar los productos de un pedido a domicilio (sin gastos de envío); null: sin mínimo. */
  domicilioMinimo?: number | null;
  /** Si un pedido a domicilio tiene que llevar algo que no sea bebida. */
  domicilioExigeComida?: boolean;
  /** Minutos que tiene el cliente para cancelar su pedido mientras está pendiente; 0, solo el personal. */
  cancelacionClienteMinutos?: number;
  /** Si en la mesa cada cliente pone su nombre al pedir y la cuenta se separa por comensal. */
  cuentaPorComensal?: boolean;
  /** Si el local lleva el stock de sus productos (unidades, «Agotado» y la pantalla de stock). */
  stockProductos?: boolean;
  /** Si el local lleva el catálogo de ingredientes con sus agotados (necesita el stock de productos). */
  ingredientesProveedores?: boolean;
  /**
   * Horario en el que se puede pedir (hora de Madrid): siete días, de lunes a domingo, con hasta dos
   * franjas cada uno. null: sin horario, se pide siempre.
   */
  horarioPedidos?: FranjaHoraria[][] | null;
  /** Minutos antes del cierre de cada franja en los que ya no se pide para recoger ni a domicilio. */
  cierreAntesMinutos?: number;
  /** Minutos que se tarda de normal en cada forma de pedir; 0, sin estimación. */
  minutosMesa?: number;
  minutosRecoger?: number;
  minutosDomicilio?: number;
  /** Códigos postales a los que se reparte; vacía, a cualquiera. */
  codigosPostales?: string[];
  /** Si el local tiene el plano de la sala: el administrador lo dibuja y el camarero ve las mesas en él. */
  mapaMesas?: boolean;
  /** Facturas simplificadas con registro VERI*FACTU al cobrar (apagadas si no llega). */
  facturas?: boolean;
  pagoEfectivo: boolean;
  cajaActiva: boolean;
  pantallaCocina: boolean;
  cuentasCliente: boolean;
  colorPrincipal: string | null;
  colorAcento: string | null;
  titular: string | null;
  nif: string | null;
  // Imágenes del local (nombre del fichero). Solo lectura: se cambian con subirImagen y quitarImagen
  logo?: string | null;
  fotoCarrusel1?: string | null;
  fotoCarrusel2?: string | null;
  fotoCarrusel3?: string | null;
  fotoInterior?: string | null;
}

/** Una franja del horario de pedidos, con la hora de Madrid en HH:MM. Si acaba antes de empezar, pasa de las 00:00. */
export interface FranjaHoraria {
  desde: string;
  hasta: string;
}

/** Huecos de imagen del local, como en la URL de /ajustes/imagenes/{hueco}. */
export type HuecoImagen = 'logo' | 'carrusel1' | 'carrusel2' | 'carrusel3' | 'interior';

/** Ruta pública de una imagen subida por el local (la sirve Caddy desde su volumen). */
export function rutaImagen(nombre: string): string {
  return `assets/images/local/${nombre}`;
}

/** Las fotos del carrusel que ha subido el local, en orden (vacío: se usan las de demostración). */
export function fotosCarrusel(ajustes: AjustesLocal): string[] {
  return [ajustes.fotoCarrusel1, ajustes.fotoCarrusel2, ajustes.fotoCarrusel3]
    .filter((foto): foto is string => !!foto)
    .map(rutaImagen);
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

/** Luminancia relativa de un color #rrggbb (WCAG 2.1). */
function luminancia(hex: string): number {
  const canal = (i: number) => {
    const c = Number.parseInt(hex.slice(i, i + 2), 16) / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  };
  return 0.2126 * canal(1) + 0.7152 * canal(3) + 0.0722 * canal(5);
}

/** Contraste entre dos colores #rrggbb, de 1 a 21 (WCAG pide 4,5 para el texto normal). */
export function contraste(a: string, b: string): number {
  const [claro, oscuro] = [luminancia(a), luminancia(b)].sort((x, y) => y - x);
  return (claro + 0.05) / (oscuro + 0.05);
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
  private readonly documento = inject(DOCUMENT);
  private readonly url = `${environment.urlBackendSpring}/ajustes`;
  private readonly valor = signal<AjustesLocal | null>(null);
  /** La petición en curso, compartida por todos los que la esperan. */
  private peticion?: Observable<AjustesLocal>;

  readonly ajustes = this.valor.asReadonly();

  /**
   * Los ajustes: los ya leídos o, si aún no han llegado, la misma petición para todos (una sola al
   * servidor). Si falla, la siguiente llamada vuelve a pedirlos.
   */
  obtener(): Observable<AjustesLocal> {
    const actuales = this.valor();
    if (actuales) {
      return of(actuales);
    }
    this.peticion ??= this.http.get<AjustesLocal>(this.url).pipe(
      tap({ next: ajustes => this.fijar(ajustes), error: () => (this.peticion = undefined) }),
      shareReplay(1)
    );
    return this.peticion;
  }

  /** Pide los ajustes si aún no se han pedido, para leerlos con la señal {@link ajustes}. */
  cargar(): void {
    this.obtener().subscribe({ error: () => undefined });
  }

  /** Los ajustes recién leídos del servidor, sin la copia compartida (para el formulario del administrador). */
  leer(): Observable<AjustesLocal> {
    return this.http.get<AjustesLocal>(this.url);
  }

  /** Guarda todos los ajustes. Si el servidor los rechaza, responde 400 con `errores`. */
  guardar(ajustes: AjustesLocal): Observable<AjustesLocal> {
    return this.http.put<AjustesLocal>(this.url, ajustes).pipe(tap(guardados => this.fijar(guardados)));
  }

  /** Sube la imagen de un hueco (jpg, png o webp de hasta 5 MB); la anterior se borra en el servidor. */
  subirImagen(hueco: HuecoImagen, fichero: File): Observable<AjustesLocal> {
    const datos = new FormData();
    datos.append('file', fichero);
    return this.http.post<AjustesLocal>(`${this.url}/imagenes/${hueco}`, datos).pipe(tap(a => this.fijar(a)));
  }

  /** Quita la imagen de un hueco: vuelve la de demostración. */
  quitarImagen(hueco: HuecoImagen): Observable<AjustesLocal> {
    return this.http.delete<AjustesLocal>(`${this.url}/imagenes/${hueco}`).pipe(tap(a => this.fijar(a)));
  }

  /** Guarda la copia compartida y pone los colores del local en toda la web (o los de serie si no tiene). */
  private fijar(ajustes: AjustesLocal): void {
    this.valor.set(ajustes);
    const raiz = this.documento.documentElement.style;
    for (const [variable, color] of [['--brand-blue', ajustes.colorPrincipal], ['--brand-accent', ajustes.colorAcento]]) {
      if (color) {
        raiz.setProperty(variable as string, color);
      } else {
        raiz.removeProperty(variable as string);
      }
    }
  }
}
