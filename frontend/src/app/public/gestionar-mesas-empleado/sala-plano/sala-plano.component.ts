import { ChangeDetectionStrategy, Component, computed, effect, input, output, signal } from '@angular/core';
import { Mesa } from '../../../admin/pages/mesas/interface/mesa';
import {
  ElementoDelPlano, MesaConSillas, MesaDelPlano, NOMBRE_ELEMENTO, Plano, ZonaPlano, hueco, mesaConSillas, nombreMesa, vistaZona
} from '../../../shared/plano/plano';

/** Lo que se sabe de una mesa ocupada por su cuenta abierta. */
export interface InfoMesa {
  /** Cuándo se abrió la cuenta (hora de Madrid, sin zona). */
  abiertaEn: string;
  total: number;
  /** Pedidos de la cuenta Preparados y aún sin servir. */
  preparados: number;
}

/** Una mesa del plano, lista para dibujar. */
export interface MesaDibujada {
  mesa: Mesa;
  plano: MesaDelPlano;
  x: number;
  y: number;
  ancho: number;
  alto: number;
  estado: string;
  info: InfoMesa | null;
  etiqueta: string;
  /** Una o dos líneas cortas debajo del número. */
  detalle: string[];
  /** El tablero y sus sillas. */
  dibujo: MesaConSillas;
}

/** Dónde se dibuja algo, ya girado; los elementos fijos llevan además su tipo y su nombre. */
interface Sitio {
  x: number;
  y: number;
  ancho: number;
  alto: number;
  tipo?: string;
  texto?: string;
}

/** Qué mesas se resaltan: todas o solo las de un estado (las demás se ven apagadas). */
export type FiltroSala = 'todas' | 'disponible' | 'ocupada' | 'reservada';

const FILTROS: readonly { valor: FiltroSala; texto: string }[] = [
  { valor: 'todas', texto: 'Todas' },
  { valor: 'disponible', texto: 'Libres' },
  { valor: 'ocupada', texto: 'Ocupadas' },
  { valor: 'reservada', texto: 'Reservadas' }
];

/** Lo que se acerca o se aleja el plano, sobre el ancho que hay en pantalla. */
const ESCALAS = [0.6, 0.8, 1, 1.25, 1.5, 2] as const;
/** Lo que cabe debajo del número de la mesa sin salirse de ella. */
const NOTA_CORTA = 8;

const NOMBRES: Readonly<Record<string, string>> = {
  disponible: 'Libre',
  ocupada: 'Ocupada',
  reservada: 'Reservada'
};

const EUROS = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });

/** Minutos desde que se abrió la cuenta («2026-12-12T21:05:00», hora local del bar). */
export function minutosAbierta(abiertaEn: string, ahora: number): number {
  const desde = new Date(abiertaEn).getTime();
  return Number.isNaN(desde) ? 0 : Math.max(0, Math.floor((ahora - desde) / 60_000));
}

/** Añade el valor a la lista de su clave, creándola si aún no la hay. */
function anadirA<T>(porClave: Record<string, T[]>, clave: string, valor: T): void {
  const lista = porClave[clave];
  if (lista) {
    lista.push(valor);
  } else {
    porClave[clave] = [valor];
  }
}

/** «35 min» o «1 h 20 min». */
export function duracion(minutos: number): string {
  if (minutos < 60) {
    return `${minutos} min`;
  }
  const resto = minutos % 60;
  const conMinutos = resto ? ` ${resto} min` : '';
  return `${Math.floor(minutos / 60)} h${conMinutos}`;
}

/** «35 min» o «1h 20», para que quepa dentro de la mesa. */
export function duracionCorta(minutos: number): string {
  if (minutos < 60) {
    return `${minutos} min`;
  }
  const resto = minutos % 60;
  const conMinutos = resto ? ` ${String(resto).padStart(2, '0')}` : '';
  return `${Math.floor(minutos / 60)}h${conMinutos}`;
}

/** Lo que se lee de la mesa en voz alta y en su título: estado, tiempo, total, reserva y si hay algo para llevar. */
export function describirMesa(mesa: Mesa, info: InfoMesa | null, ahora: number): string {
  const partes = [nombreMesa(mesa), NOMBRES[mesa.estado] ?? mesa.estado];
  if (mesa.estado === 'ocupada' && info) {
    partes.push(`abierta hace ${duracion(minutosAbierta(info.abiertaEn, ahora))}`, EUROS.format(info.total));
    if (info.preparados > 0) {
      partes.push(info.preparados === 1 ? '1 pedido preparado sin servir' : `${info.preparados} pedidos preparados sin servir`);
    }
  }
  if (mesa.estado === 'reservada') {
    partes.push(mesa.nota_reserva ? `reserva: ${mesa.nota_reserva}` : 'sin nota');
  }
  return partes.join(', ');
}

/**
 * La sala en plano para el camarero. Con varias zonas se empieza en el mapa general, con todas las zonas
 * una al lado de otra, y cada zona tiene además su pestaña. Cada mesa se dibuja donde está, con sus
 * sillas y un color por estado (Libre, Ocupada con el tiempo y el total de su cuenta, Reservada con su
 * nota) y una marca si tiene algo preparado sin servir. Se pueden resaltar las mesas de un estado y
 * acercar o alejar el plano. Al tocar una mesa (o con Intro), se avisa al padre, que enseña lo que se
 * puede hacer con ella. Es SVG sin librerías: la cuadrícula mide una unidad por casilla.
 */
@Component({
  selector: 'app-sala-plano',
  standalone: true,
  templateUrl: './sala-plano.component.html',
  styleUrls: ['../../../shared/plano/plano-tablero.css', '../../../shared/plano/plano-dibujo.css', './sala-plano.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class SalaPlanoComponent {
  readonly plano = input.required<Plano>();
  readonly mesas = input.required<Mesa[]>();
  /** Por id de mesa, lo de su cuenta abierta. */
  readonly info = input<Record<number, InfoMesa>>({});
  /** Para el tiempo que llevan abiertas (lo pasa el padre, que lo actualiza cada minuto). */
  readonly ahora = input(Date.now());
  readonly seleccionada = input<number | null>(null);
  readonly elegir = output<Mesa>();

  /** La zona de la pestaña elegida; null, el mapa general. */
  readonly zonaActiva = signal<string | null>(null);
  readonly filtro = signal<FiltroSala>('todas');
  readonly escala = signal(1);
  readonly filtros = FILTROS;
  readonly escalaMinima = Math.min(...ESCALAS);
  readonly escalaMaxima = Math.max(...ESCALAS);
  readonly nombres = NOMBRES;
  readonly nombreElemento = NOMBRE_ELEMENTO;

  readonly zonas = computed(() => [...this.plano().zonas].sort((a, b) => a.orden - b.orden));

  /** En el mapa general si no se ha elegido una zona (o si solo hay una). */
  readonly enGeneral = computed(() => this.zonaActiva() === null);

  readonly zonasVisibles = computed<ZonaPlano[]>(() => {
    const zonas = this.zonas();
    const activa = this.zonaActiva();
    return activa === null ? zonas : zonas.filter(z => z.clave === activa);
  });

  /** Por clave de zona, sus elementos fijos ya colocados. */
  private readonly elementosPorZona = computed(() => {
    const porZona: Record<string, Sitio[]> = {};
    for (const e of this.plano().elementos) {
      anadirA(porZona, e.zona, this.colocar(e));
    }
    return porZona;
  });

  /** Por clave de zona, sus mesas listas para dibujar. */
  private readonly mesasPorZona = computed(() => {
    const porId = new Map(this.mesas().filter(m => m.id != null).map(m => [m.id as number, m]));
    const ahora = this.ahora();
    const porZona: Record<string, MesaDibujada[]> = {};
    for (const suya of this.plano().mesas) {
      const mesa = suya.id == null ? undefined : porId.get(suya.id);
      if (!mesa || !suya.zona) {
        continue;
      }
      const info = this.info()[mesa.id as number] ?? null;
      const sitio = this.colocar(suya);
      anadirA(porZona, suya.zona, {
        mesa, plano: suya, ...sitio, estado: mesa.estado, info,
        etiqueta: describirMesa(mesa, info, ahora),
        detalle: this.detalle(mesa, info, ahora, sitio.ancho),
        dibujo: mesaConSillas(sitio, suya.forma, suya.plazas)
      });
    }
    return porZona;
  });

  /** Las mesas que no están en ninguna zona del plano: se pueden tocar igual, desde la lista de abajo. */
  readonly sinColocar = computed(() => {
    const claves = new Set(this.plano().zonas.map(z => z.clave));
    const colocadas = new Set(this.plano().mesas.filter(m => m.zona && claves.has(m.zona)).map(m => m.id));
    return this.mesas().filter(m => !colocadas.has(m.id ?? null));
  });

  /** Mesas de cada zona con algo preparado sin servir, para la marca de su pestaña. */
  readonly avisosPorZona = computed(() => {
    const cuenta: Record<string, number> = {};
    const info = this.info();
    for (const m of this.plano().mesas) {
      if (m.zona && m.id != null && (info[m.id]?.preparados ?? 0) > 0) {
        cuenta[m.zona] = (cuenta[m.zona] ?? 0) + 1;
      }
    }
    return cuenta;
  });

  constructor() {
    // Si la zona elegida desaparece del plano (otro administrador la ha borrado), se vuelve al general
    effect(() => {
      const activa = this.zonaActiva();
      if (activa && !this.zonas().some(z => z.clave === activa)) {
        this.zonaActiva.set(null);
      }
    });
  }

  elegirZona(clave: string | null): void {
    this.zonaActiva.set(clave);
  }

  elementosDe(zona: ZonaPlano): Sitio[] {
    return this.elementosPorZona()[zona.clave] ?? [];
  }

  mesasDe(zona: ZonaPlano): MesaDibujada[] {
    return this.mesasPorZona()[zona.clave] ?? [];
  }

  vista(zona: ZonaPlano): string {
    return vistaZona(zona);
  }

  /** Un paso más cerca (1) o más lejos (-1). */
  ampliar(paso: 1 | -1): void {
    const i = ESCALAS.indexOf(this.escala() as typeof ESCALAS[number]);
    const j = Math.min(ESCALAS.length - 1, Math.max(0, (i < 0 ? ESCALAS.indexOf(1) : i) + paso));
    this.escala.set(ESCALAS[j]);
  }

  tocar(mesa: Mesa): void {
    this.elegir.emit(mesa);
  }

  teclear(evento: KeyboardEvent, mesa: Mesa): void {
    if (evento.key === 'Enter' || evento.key === ' ') {
      evento.preventDefault();
      this.tocar(mesa);
    }
  }

  nombre(mesa: Mesa): string {
    return nombreMesa(mesa);
  }

  /**
   * Lo que se ve debajo del número, en una línea corta: el tiempo si está ocupada (y el total, si la mesa
   * es larga), la nota si está reservada y «Libre» si no. El resto sale en el panel de la mesa.
   */
  private detalle(mesa: Mesa, info: InfoMesa | null, ahora: number, ancho: number): string[] {
    if (mesa.estado === 'ocupada' && info) {
      const tiempo = duracionCorta(minutosAbierta(info.abiertaEn, ahora));
      return ancho >= 3 ? [`${tiempo} · ${EUROS.format(info.total)}`] : [tiempo];
    }
    if (mesa.estado === 'reservada') {
      const nota = mesa.nota_reserva || 'Reservada';
      return [nota.length > NOTA_CORTA ? `${nota.slice(0, NOTA_CORTA - 1)}…` : nota];
    }
    return [NOMBRES[mesa.estado] ?? mesa.estado];
  }

  private colocar(cosa: ElementoDelPlano | MesaDelPlano): Sitio {
    const h = hueco(cosa);
    const base = { x: h.x1, y: h.y1, ancho: h.x2 - h.x1, alto: h.y2 - h.y1 };
    return 'tipo' in cosa ? { ...base, tipo: cosa.tipo, texto: NOMBRE_ELEMENTO[cosa.tipo] } : base;
  }
}
