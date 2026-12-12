import { ChangeDetectionStrategy, Component, computed, effect, input, output, signal } from '@angular/core';
import { Mesa } from '../../../admin/pages/mesas/interface/mesa';
import {
  ElementoDelPlano, MesaDelPlano, NOMBRE_ELEMENTO, Plano, ZonaPlano, hueco, nombreMesa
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
}

const ICONOS: Readonly<Record<string, string>> = {
  disponible: 'event_available',
  ocupada: 'restaurant',
  reservada: 'event_note'
};

const NOMBRES: Readonly<Record<string, string>> = {
  disponible: 'Disponible',
  ocupada: 'Ocupada',
  reservada: 'Reservada'
};

const EUROS = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });

/** Minutos desde que se abrió la cuenta («2026-12-12T21:05:00», hora local del bar). */
export function minutosAbierta(abiertaEn: string, ahora: number): number {
  const desde = new Date(abiertaEn).getTime();
  return Number.isNaN(desde) ? 0 : Math.max(0, Math.floor((ahora - desde) / 60_000));
}

/** «35 min» o «1 h 20 min». */
export function duracion(minutos: number): string {
  if (minutos < 60) {
    return `${minutos} min`;
  }
  const resto = minutos % 60;
  return `${Math.floor(minutos / 60)} h${resto ? ` ${resto} min` : ''}`;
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
 * La sala en plano para el camarero: cada zona en su pestaña y cada mesa donde está, con un color y un
 * icono por estado (Disponible, Reservada con su nota, Ocupada con el tiempo y el total de su cuenta) y
 * una marca si tiene algo preparado sin servir. Al tocar una mesa (o con Intro), se avisa al padre, que
 * enseña lo que se puede hacer con ella. Es SVG sin librerías: la cuadrícula mide una unidad por casilla.
 */
@Component({
  selector: 'app-sala-plano',
  standalone: true,
  templateUrl: './sala-plano.component.html',
  styleUrls: ['./sala-plano.component.css'],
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

  readonly zonaActiva = signal<string | null>(null);
  readonly iconos = ICONOS;
  readonly nombres = NOMBRES;
  readonly nombreElemento = NOMBRE_ELEMENTO;

  readonly zonas = computed(() => [...this.plano().zonas].sort((a, b) => a.orden - b.orden));

  readonly zona = computed<ZonaPlano | null>(() => {
    const zonas = this.zonas();
    return zonas.find(z => z.clave === this.zonaActiva()) ?? zonas[0] ?? null;
  });

  readonly elementos = computed(() => {
    const zona = this.zona();
    return zona ? this.plano().elementos.filter(e => e.zona === zona.clave).map(e => this.colocar(e)) : [];
  });

  readonly mesasDeZona = computed<MesaDibujada[]>(() => {
    const zona = this.zona();
    if (!zona) {
      return [];
    }
    const porId = new Map(this.mesas().filter(m => m.id != null).map(m => [m.id as number, m]));
    const ahora = this.ahora();
    const dibujadas: MesaDibujada[] = [];
    for (const suya of this.plano().mesas) {
      const mesa = suya.id == null ? undefined : porId.get(suya.id);
      if (!mesa || suya.zona !== zona.clave) {
        continue;
      }
      const info = this.info()[mesa.id as number] ?? null;
      const sitio = this.colocar(suya);
      dibujadas.push({
        mesa, plano: suya, ...sitio, estado: mesa.estado, info,
        etiqueta: describirMesa(mesa, info, ahora),
        detalle: this.detalle(mesa, info, ahora)
      });
    }
    return dibujadas;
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
    // Si la zona elegida desaparece del plano (otro administrador la ha borrado), se vuelve a la primera
    effect(() => {
      const activa = this.zonaActiva();
      if (activa && !this.zonas().some(z => z.clave === activa)) {
        this.zonaActiva.set(null);
      }
    });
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

  /** Lo que se ve debajo del número: el tiempo y el total si está ocupada, la nota si está reservada. */
  private detalle(mesa: Mesa, info: InfoMesa | null, ahora: number): string[] {
    if (mesa.estado === 'ocupada' && info) {
      return [duracion(minutosAbierta(info.abiertaEn, ahora)), EUROS.format(info.total)];
    }
    if (mesa.estado === 'reservada') {
      const nota = mesa.nota_reserva || 'Reservada';
      return [nota.length > 12 ? `${nota.slice(0, 11)}…` : nota];
    }
    return [];
  }

  private colocar(cosa: ElementoDelPlano | MesaDelPlano): { x: number; y: number; ancho: number; alto: number } & { tipo?: string; texto?: string } {
    const h = hueco(cosa);
    const base = { x: h.x1, y: h.y1, ancho: h.x2 - h.x1, alto: h.y2 - h.y1 };
    return 'tipo' in cosa ? { ...base, tipo: cosa.tipo, texto: NOMBRE_ELEMENTO[cosa.tipo] } : base;
  }
}
