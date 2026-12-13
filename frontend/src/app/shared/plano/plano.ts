/**
 * Plano de la sala (función «Mapa de mesas»), como lo da y lo recibe el servidor en `/plano`, y las
 * cuentas que hacen falta para dibujarlo y editarlo. Todo se mide en casillas de la cuadrícula de cada
 * zona; una mesa o un elemento girado 90° cambia su ancho por su alto.
 */

export type FormaMesa = 'CUADRADA' | 'REDONDA' | 'ALARGADA';
export type TipoElementoPlano = 'BARRA' | 'PUERTA' | 'PARED' | 'COLUMNA';
export type Giro = 0 | 90;
/** Solo cambia cómo se dibuja la zona: bajo techo o al aire libre. */
export type TipoZona = 'INTERIOR' | 'TERRAZA';

/**
 * Una zona con el nombre que quiera el bar (Planta 1, Terraza 1...). `clave` es como la nombran sus mesas
 * y elementos: su id, o «nueva-1».
 */
export interface ZonaPlano {
  id: number | null;
  clave: string;
  nombre: string;
  orden: number;
  ancho: number;
  alto: number;
  tipo: TipoZona;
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

export const NOMBRE_TIPO_ZONA: Readonly<Record<TipoZona, string>> = {
  INTERIOR: 'Interior',
  TERRAZA: 'Terraza'
};

/** Nombres que se ofrecen al crear una zona; se puede poner cualquier otro. */
export const NOMBRES_DE_ZONA = ['Planta 1', 'Planta 2', 'Planta 3', 'Terraza 1', 'Terraza 2', 'Salón', 'Barra', 'Reservado'] as const;

/** Lo que se da por hecho del nombre: «Terraza 2» se dibuja como terraza; el resto, como interior. */
export function tipoPorNombre(nombre: string): TipoZona {
  return /terraza|patio|jard[ií]n|exterior/i.test(nombre) ? 'TERRAZA' : 'INTERIOR';
}

// ---------- Dibujo ----------

/** El margen de cada zona alrededor de su cuadrícula, en casillas: a los lados y arriba (para el nombre). */
export const MARCO_ZONA = { lado: 0.6, arriba: 1.6 } as const;

/** El viewBox de una zona con su marco y su nombre encima de la cuadrícula. */
export function vistaZona(zona: { ancho: number; alto: number }): string {
  const { lado, arriba } = MARCO_ZONA;
  return `${-lado} ${-arriba} ${zona.ancho + 2 * lado} ${zona.alto + arriba + lado}`;
}

/** Una silla: un rectángulo redondeado, con su giro alrededor de su centro si va en una mesa redonda. */
export interface Silla {
  x: number;
  y: number;
  ancho: number;
  alto: number;
  rx: number;
  transform: string | null;
}

/** La mesa ya dibujada: el tablero (dentro de su hueco, dejando sitio a las sillas) y sus sillas. */
export interface MesaConSillas {
  redonda: boolean;
  cuerpo: { x: number; y: number; ancho: number; alto: number; rx: number };
  centro: { x: number; y: number };
  sillas: Silla[];
}

/** Largo mínimo del lado del tablero por cada silla que se dibuja. */
const LARGO_POR_SILLA = 0.42;

const r3 = (n: number) => Math.round(n * 1000) / 1000;

/**
 * La mesa con sus sillas alrededor, todo dentro del hueco que ocupa en el plano. Las sillas se reparten
 * por los lados según lo largos que son (o en círculo si es redonda); si no caben todas las plazas, se
 * dibujan las que caben.
 */
export function mesaConSillas(
  sitio: { x: number; y: number; ancho: number; alto: number }, forma: FormaMesa, plazas: number
): MesaConSillas {
  const margen = Math.min(0.36, sitio.ancho * 0.2, sitio.alto * 0.2);
  const fondo = margen * 0.6;
  const separacion = margen * 0.1;
  const cuerpo = {
    x: r3(sitio.x + margen), y: r3(sitio.y + margen),
    ancho: r3(sitio.ancho - 2 * margen), alto: r3(sitio.alto - 2 * margen),
    rx: forma === 'ALARGADA' ? r3(Math.min(0.32, (sitio.alto - 2 * margen) / 3)) : 0.2
  };
  const centro = { x: r3(sitio.x + sitio.ancho / 2), y: r3(sitio.y + sitio.alto / 2) };
  const n = Math.max(0, Math.floor(plazas));
  const sillas: Silla[] = [];

  if (forma === 'REDONDA') {
    const rx = cuerpo.ancho / 2;
    const ry = cuerpo.alto / 2;
    const perimetro = 2 * Math.PI * Math.sqrt((rx * rx + ry * ry) / 2);
    const cuantas = Math.min(n, Math.max(1, Math.floor(perimetro / LARGO_POR_SILLA)));
    const largo = Math.min(0.5, (perimetro / Math.max(cuantas, 1)) * 0.7);
    const fuera = margen - separacion - fondo / 2;
    for (let i = 0; i < cuantas; i++) {
      const angulo = -Math.PI / 2 + (2 * Math.PI * i) / cuantas;
      const px = centro.x + (rx + fuera) * Math.cos(angulo);
      const py = centro.y + (ry + fuera) * Math.sin(angulo);
      sillas.push({
        x: r3(-largo / 2), y: r3(-fondo / 2), ancho: r3(largo), alto: r3(fondo), rx: r3(fondo / 2),
        transform: `translate(${r3(px)} ${r3(py)}) rotate(${r3((angulo * 180) / Math.PI + 90)})`
      });
    }
    return { redonda: true, cuerpo, centro, sillas };
  }

  // Arriba, abajo, izquierda y derecha: cada silla va al lado con más sitio libre
  const largos = [cuerpo.ancho, cuerpo.ancho, cuerpo.alto, cuerpo.alto];
  const caben = largos.map(l => Math.floor(l / LARGO_POR_SILLA));
  const cuenta = [0, 0, 0, 0];
  for (let i = 0; i < n; i++) {
    let mejor = -1;
    for (let lado = 0; lado < 4; lado++) {
      if (cuenta[lado] < caben[lado] && (mejor < 0 || largos[lado] / (cuenta[lado] + 1) > largos[mejor] / (cuenta[mejor] + 1))) {
        mejor = lado;
      }
    }
    if (mejor < 0) {
      break;
    }
    cuenta[mejor]++;
  }
  // Donde empieza el fondo de las sillas en cada lado (arriba, abajo, izquierda y derecha)
  const pegadas = [
    sitio.y + separacion,
    sitio.y + sitio.alto - separacion - fondo,
    sitio.x + separacion,
    sitio.x + sitio.ancho - separacion - fondo
  ];
  cuenta.forEach((cuantas, lado) => {
    const horizontal = lado < 2;
    const largoLado = largos[lado];
    const largo = Math.min(0.5, (largoLado / Math.max(cuantas, 1)) * 0.7);
    for (let j = 0; j < cuantas; j++) {
      const medio = (horizontal ? cuerpo.x : cuerpo.y) + ((j + 0.5) * largoLado) / cuantas;
      const pegada = pegadas[lado];
      sillas.push(horizontal
        ? { x: r3(medio - largo / 2), y: r3(pegada), ancho: r3(largo), alto: r3(fondo), rx: r3(fondo / 2), transform: null }
        : { x: r3(pegada), y: r3(medio - largo / 2), ancho: r3(fondo), alto: r3(largo), rx: r3(fondo / 2), transform: null });
    }
  });
  return { redonda: false, cuerpo, centro, sillas };
}
