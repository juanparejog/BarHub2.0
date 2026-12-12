/**
 * Plano de la sala (función «Mapa de mesas»), como lo da y lo recibe el servidor en `/plano`, y las
 * cuentas que hacen falta para dibujarlo y editarlo. Todo se mide en casillas de la cuadrícula de cada
 * zona; una mesa o un elemento girado 90° cambia su ancho por su alto.
 */

export type FormaMesa = 'CUADRADA' | 'REDONDA' | 'ALARGADA';
export type TipoElementoPlano = 'BARRA' | 'PUERTA' | 'PARED' | 'COLUMNA';
export type Giro = 0 | 90;

/** Una zona (Sala, Terraza...). `clave` es como la nombran sus mesas y elementos: su id, o «nueva-1». */
export interface ZonaPlano {
  id: number | null;
  clave: string;
  nombre: string;
  orden: number;
  ancho: number;
  alto: number;
}

export interface ElementoDelPlano {
  id: number | null;
  zona: string;
  tipo: TipoElementoPlano;
  x: number;
  y: number;
  ancho: number;
  alto: number;
  giro: Giro;
}

/** Una mesa: en su zona o sin colocar (`zona` null). Sin id, es nueva: el servidor le pone código y QR. */
export interface MesaDelPlano {
  id: number | null;
  numero: number | null;
  codigoqr?: string | null;
  zona: string | null;
  x: number;
  y: number;
  ancho: number;
  alto: number;
  forma: FormaMesa;
  giro: Giro;
  plazas: number;
}

export interface Plano {
  version: string;
  zonas: ZonaPlano[];
  elementos: ElementoDelPlano[];
  mesas: MesaDelPlano[];
}

/** Lo mismo que comprueba el servidor (PlanoService). */
export const LIMITES_PLANO = {
  zonas: 12,
  nombreZona: 30,
  anchoMinimo: 6,
  anchoMaximo: 40,
  altoMinimo: 4,
  altoMaximo: 30,
  ladoMesa: 6,
  plazas: 30,
  elementos: 300
} as const;

/** Lo que ocupa algo en su zona, ya girado: de (x1, y1) a (x2, y2), sin incluir x2 ni y2. */
export interface Hueco {
  x1: number;
  y1: number;
  x2: number;
  y2: number;
}

export function hueco(cosa: { x: number; y: number; ancho: number; alto: number; giro: number }): Hueco {
  const girada = cosa.giro === 90;
  const ancho = girada ? cosa.alto : cosa.ancho;
  const alto = girada ? cosa.ancho : cosa.alto;
  return { x1: cosa.x, y1: cosa.y, x2: cosa.x + ancho, y2: cosa.y + alto };
}

export function seTocan(a: Hueco, b: Hueco): boolean {
  return a.x1 < b.x2 && b.x1 < a.x2 && a.y1 < b.y2 && b.y1 < a.y2;
}

export function cabeEnZona(h: Hueco, zona: { ancho: number; alto: number }): boolean {
  return h.x1 >= 0 && h.y1 >= 0 && h.x2 <= zona.ancho && h.y2 <= zona.alto;
}

/**
 * La posición más cercana a (x, y) en la que esto cabe dentro de la zona: lo que se arrastra o se mueve
 * con las flechas no se sale de la cuadrícula.
 */
export function ajustarAZona<T extends { x: number; y: number; ancho: number; alto: number; giro: number }>(
  cosa: T, x: number, y: number, zona: { ancho: number; alto: number }
): { x: number; y: number } {
  const h = hueco({ ...cosa, x: 0, y: 0 });
  return {
    x: Math.min(Math.max(0, Math.round(x)), Math.max(0, zona.ancho - h.x2)),
    y: Math.min(Math.max(0, Math.round(y)), Math.max(0, zona.alto - h.y2))
  };
}

/** Los números de las mesas que se montan sobre otra de su zona (el servidor no guarda el plano así). */
export function mesasMontadas(mesas: MesaDelPlano[]): Set<MesaDelPlano> {
  const montadas = new Set<MesaDelPlano>();
  const colocadas = mesas.filter(m => m.zona !== null);
  for (let i = 0; i < colocadas.length; i++) {
    for (let j = i + 1; j < colocadas.length; j++) {
      const a = colocadas[i];
      const b = colocadas[j];
      if (a.zona === b.zona && seTocan(hueco(a), hueco(b))) {
        montadas.add(a);
        montadas.add(b);
      }
    }
  }
  return montadas;
}

/**
 * El primer sitio libre de la zona para una mesa de este tamaño, de arriba abajo, sin pisar otras mesas
 * ni elementos de la zona; null si no cabe.
 */
export function sitioLibre(
  mesa: { ancho: number; alto: number; giro: number }, zona: ZonaPlano,
  ocupados: { zona: string | null; x: number; y: number; ancho: number; alto: number; giro: number }[]
): { x: number; y: number } | null {
  const ocupado = ocupados.filter(o => o.zona === zona.clave).map(hueco);
  for (let y = 0; y < zona.alto; y++) {
    for (let x = 0; x < zona.ancho; x++) {
      const h = hueco({ ...mesa, x, y });
      if (cabeEnZona(h, zona) && !ocupado.some(o => seTocan(h, o))) {
        return { x, y };
      }
    }
  }
  return null;
}

/** El número que se ve de la mesa (7), o su código si aún no tiene número. */
export function numeroMesa(mesa: { numero?: number | null; codigoqr?: string | null; id?: number | null }): string {
  return String(mesa.numero ?? mesa.codigoqr ?? mesa.id ?? '');
}

/** «Mesa 7», o con el código si aún no tiene número. */
export function nombreMesa(mesa: { numero?: number | null; codigoqr?: string | null; id?: number | null }): string {
  return `Mesa ${numeroMesa(mesa)}`.trim();
}

export const NOMBRE_ELEMENTO: Readonly<Record<TipoElementoPlano, string>> = {
  BARRA: 'Barra',
  PUERTA: 'Puerta',
  PARED: 'Pared',
  COLUMNA: 'Columna'
};

export const NOMBRE_FORMA: Readonly<Record<FormaMesa, string>> = {
  CUADRADA: 'Cuadrada',
  REDONDA: 'Redonda',
  ALARGADA: 'Alargada'
};
