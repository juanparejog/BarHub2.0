import {
  ChangeDetectionStrategy, Component, ElementRef, HostListener, OnInit, computed, inject, signal, viewChild
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { AvisoService } from '../../../shared/avisos/aviso.service';
import { PlanoService } from '../../../shared/plano/plano.service';
import {
  ElementoDelPlano, FormaMesa, Giro, LIMITES_PLANO, MesaConSillas, MesaDelPlano, NOMBRES_DE_ZONA, NOMBRE_ELEMENTO, NOMBRE_FORMA,
  NOMBRE_TIPO_ZONA, Plano, TipoElementoPlano, TipoZona, ZonaPlano, ajustarAZona, cabeEnZona, hueco, mesaConSillas, mesasMontadas,
  nombreMesa, numeroMesa, sitioLibre, tipoPorNombre, vistaZona
} from '../../../shared/plano/plano';

type Seleccion = { tipo: 'mesa'; cosa: MesaDelPlano } | { tipo: 'elemento'; cosa: ElementoDelPlano };

/** Tamaño con el que se añade cada elemento fijo, en casillas. */
const TAMANO_ELEMENTO: Readonly<Record<TipoElementoPlano, { ancho: number; alto: number }>> = {
  BARRA: { ancho: 6, alto: 1 },
  PUERTA: { ancho: 2, alto: 1 },
  PARED: { ancho: 6, alto: 1 },
  COLUMNA: { ancho: 1, alto: 1 }
};

/**
 * Lo que impide guardar el plano, en frases: mesas que se montan o que se salen de su zona (al hacerla
 * más pequeña), números repetidos y zonas sin nombre o con el nombre repetido. El servidor lo vuelve a
 * comprobar.
 */
export function problemasDelPlano(plano: Plano): string[] {
  const zonas = new Map(plano.zonas.map(z => [z.clave, z]));
  const problemas = [
    ...problemasDeZonas(plano.zonas),
    ...problemasDeMesas(plano.mesas, zonas),
    ...problemasDeElementos(plano.elementos, zonas)
  ];
  const montadas = [...mesasMontadas(plano.mesas)].map(m => m.numero).sort((a, b) => (a ?? 0) - (b ?? 0));
  if (montadas.length) {
    problemas.push(`Se montan unas mesas sobre otras: ${montadas.join(', ')}.`);
  }
  return problemas;
}

/** Zonas sin nombre o con el nombre repetido. */
function problemasDeZonas(zonas: ZonaPlano[]): string[] {
  const problemas: string[] = [];
  const nombres = new Set<string>();
  for (const z of zonas) {
    const nombre = z.nombre.trim();
    if (!nombre) {
      problemas.push('Hay una zona sin nombre.');
    } else if (nombres.has(nombre.toLowerCase())) {
      problemas.push(`Hay dos zonas que se llaman «${nombre}».`);
    }
    nombres.add(nombre.toLowerCase());
  }
  return problemas;
}

/** Mesas que se salen de su zona y números repetidos. */
function problemasDeMesas(mesas: MesaDelPlano[], zonas: Map<string, ZonaPlano>): string[] {
  const problemas: string[] = [];
  const numeros = new Map<number, number>();
  for (const m of mesas) {
    if (m.numero != null) {
      numeros.set(m.numero, (numeros.get(m.numero) ?? 0) + 1);
    }
    const zona = m.zona ? zonas.get(m.zona) : undefined;
    if (zona && !cabeEnZona(hueco(m), zona)) {
      problemas.push(`La mesa ${numeroMesa(m)} se sale de «${zona.nombre}».`);
    }
  }
  numeros.forEach((veces, numero) => {
    if (veces > 1) {
      problemas.push(`Hay ${veces} mesas con el número ${numero}.`);
    }
  });
  return problemas;
}

/** Elementos fijos que se salen de su zona. */
function problemasDeElementos(elementos: ElementoDelPlano[], zonas: Map<string, ZonaPlano>): string[] {
  const problemas: string[] = [];
  for (const e of elementos) {
    const zona = zonas.get(e.zona);
    if (zona && !cabeEnZona(hueco(e), zona)) {
      problemas.push(`${NOMBRE_ELEMENTO[e.tipo]} se sale de «${zona.nombre}».`);
    }
  }
  return problemas;
}

/**
 * Editor del plano de la sala, para el administrador (función «Mapa de mesas»). El local se divide en
 * zonas con el nombre que se quiera (Planta 1, Terraza 1...), cada una en su pestaña y dibujada como
 * interior o como terraza. Cada zona es una cuadrícula en la que se añaden mesas (nuevas o de las que
 * ya hay) y elementos fijos, se arrastran y se ajustan a la rejilla; una mesa se puede pasar a otra zona. Con teclado: Tab para elegir, flechas para mover, R para girar y Supr para
 * quitar. Se guarda todo el plano a la vez; si otro administrador lo ha cambiado mientras tanto, el
 * servidor no lo guarda y se avisa para recargarlo.
 */
@Component({
  selector: 'app-editor-plano',
  standalone: true,
  imports: [FormsModule, RouterLink],
  templateUrl: './editor-plano.component.html',
  styleUrls: ['../../../shared/plano/plano-tablero.css', '../../../shared/plano/plano-dibujo.css', './editor-plano.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class EditorPlanoComponent implements OnInit {
  private readonly planos = inject(PlanoService);
  private readonly avisos = inject(AvisoService);

  readonly lienzo = viewChild<ElementRef<SVGSVGElement>>('lienzo');

  readonly limites = LIMITES_PLANO;
  readonly nombreElemento = NOMBRE_ELEMENTO;
  readonly nombreForma = NOMBRE_FORMA;
  readonly tiposElemento = Object.keys(NOMBRE_ELEMENTO) as TipoElementoPlano[];
  readonly formas = Object.keys(NOMBRE_FORMA) as FormaMesa[];
  readonly nombreTipoZona = NOMBRE_TIPO_ZONA;
  readonly tiposZona = Object.keys(NOMBRE_TIPO_ZONA) as TipoZona[];

  /** La copia de trabajo: se cambia en el sitio y se vuelve a poner para que se redibuje. */
  readonly plano = signal<Plano | null>(null);
  readonly cargando = signal(true);
  readonly guardando = signal(false);
  readonly sinGuardar = signal(false);
  readonly error = signal('');
  /** Otro administrador ha guardado el plano mientras se editaba: hay que recargar. */
  readonly conflicto = signal(false);
  readonly zonaActiva = signal<string | null>(null);
  readonly seleccion = signal<Seleccion | null>(null);
  readonly borrandoZona = signal(false);

  private nuevas = 0;
  private arrastre: { cosa: MesaDelPlano | ElementoDelPlano; dx: number; dy: number } | null = null;

  readonly zonas = computed(() => this.plano()?.zonas ?? []);
  readonly zona = computed<ZonaPlano | null>(() =>
    this.zonas().find(z => z.clave === this.zonaActiva()) ?? this.zonas()[0] ?? null);
  readonly mesasDeZona = computed(() => {
    const zona = this.zona();
    return zona ? (this.plano()?.mesas ?? []).filter(m => m.zona === zona.clave) : [];
  });
  readonly elementosDeZona = computed(() => {
    const zona = this.zona();
    return zona ? (this.plano()?.elementos ?? []).filter(e => e.zona === zona.clave) : [];
  });
  readonly sinColocar = computed(() => {
    const plano = this.plano();
    if (!plano) {
      return [];
    }
    const claves = new Set(plano.zonas.map(z => z.clave));
    return plano.mesas.filter(m => !m.zona || !claves.has(m.zona));
  });
  readonly montadas = computed(() => mesasMontadas(this.plano()?.mesas ?? []));
  /** Nombres rápidos para la zona elegida: los de la lista que no tiene ya otra zona. */
  readonly sugerencias = computed(() => {
    const usados = new Set(this.zonas().map(z => z.nombre.trim().toLowerCase()));
    return NOMBRES_DE_ZONA.filter(n => !usados.has(n.toLowerCase()));
  });
  readonly problemas = computed(() => {
    const plano = this.plano();
    return plano ? problemasDelPlano(plano) : [];
  });

  ngOnInit(): void {
    this.recargar();
  }

  /** Avisa antes de salir de la página con cambios sin guardar. */
  @HostListener('window:beforeunload', ['$event'])
  avisarAlSalir(evento: BeforeUnloadEvent): void {
    if (this.sinGuardar()) {
      evento.preventDefault();
    }
  }

  recargar(): void {
    this.cargando.set(true);
    this.error.set('');
    this.planos.leer().subscribe({
      next: plano => this.poner(plano),
      error: (err: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error.set(err?.error?.message || 'No se ha podido cargar el plano. Inténtalo de nuevo.');
      }
    });
  }

  private poner(plano: Plano): void {
    const activa = this.zonaActiva();
    this.plano.set(plano);
    this.cargando.set(false);
    this.sinGuardar.set(false);
    this.conflicto.set(false);
    this.seleccion.set(null);
    this.borrandoZona.set(false);
    if (!plano.zonas.some(z => z.clave === activa)) {
      this.zonaActiva.set(plano.zonas[0]?.clave ?? null);
    }
  }

  /** Tras cambiar algo en el sitio: se redibuja y queda pendiente de guardar. */
  cambiado(): void {
    const plano = this.plano();
    if (!plano) {
      return;
    }
    this.plano.set({ ...plano, zonas: [...plano.zonas], mesas: [...plano.mesas], elementos: [...plano.elementos] });
    this.sinGuardar.set(true);
    this.error.set('');
  }

  // ---------- Zonas ----------

  elegirZona(zona: ZonaPlano): void {
    this.zonaActiva.set(zona.clave);
    this.seleccion.set(null);
    this.borrandoZona.set(false);
  }

  /** Una zona nueva con el primer nombre libre de la lista (Planta 1, Planta 2...): se cambia en el panel. */
  anadirZona(): void {
    const plano = this.plano();
    if (!plano || plano.zonas.length >= LIMITES_PLANO.zonas) {
      return;
    }
    const usados = new Set(plano.zonas.map(z => z.nombre.trim().toLowerCase()));
    let nombre: string = NOMBRES_DE_ZONA.find(n => !usados.has(n.toLowerCase())) ?? '';
    let n = plano.zonas.length + 1;
    while (!nombre || usados.has(nombre.toLowerCase())) {
      nombre = `Zona ${n}`;
      n++;
    }
    const zona: ZonaPlano = {
      id: null, clave: `nueva-${++this.nuevas}`, nombre, orden: plano.zonas.length, ancho: 24, alto: 16, tipo: tipoPorNombre(nombre)
    };
    plano.zonas.push(zona);
    this.zonaActiva.set(zona.clave);
    this.seleccion.set(null);
    this.borrandoZona.set(false);
    this.cambiado();
  }

  /** Un nombre de la lista: si suena a exterior («Terraza 2»), la zona pasa a dibujarse como terraza. */
  ponerNombre(zona: ZonaPlano, nombre: string): void {
    zona.nombre = nombre;
    zona.tipo = tipoPorNombre(nombre);
    this.cambiado();
  }

  ponerTipo(zona: ZonaPlano, tipo: TipoZona): void {
    if (zona.tipo !== tipo) {
      zona.tipo = tipo;
      this.cambiado();
    }
  }

  esPrimera(zona: ZonaPlano): boolean {
    return this.zonas()[0] === zona;
  }

  esUltima(zona: ZonaPlano): boolean {
    return this.zonas().at(-1) === zona;
  }

  moverZona(zona: ZonaPlano, paso: -1 | 1): void {
    const zonas = this.plano()?.zonas;
    if (!zonas) {
      return;
    }
    const i = zonas.indexOf(zona);
    const j = i + paso;
    if (i < 0 || j < 0 || j >= zonas.length) {
      return;
    }
    [zonas[i], zonas[j]] = [zonas[j], zonas[i]];
    zonas.forEach((z, orden) => (z.orden = orden));
    this.cambiado();
  }

  /** Borra la zona activa: sus mesas quedan sin colocar y sus elementos se quitan. */
  borrarZona(): void {
    const plano = this.plano();
    const zona = this.zona();
    if (!plano || !zona) {
      return;
    }
    plano.zonas.splice(plano.zonas.indexOf(zona), 1);
    plano.zonas.forEach((z, orden) => (z.orden = orden));
    plano.mesas.filter(m => m.zona === zona.clave).forEach(m => (m.zona = null));
    plano.elementos = plano.elementos.filter(e => e.zona !== zona.clave);
    this.zonaActiva.set(plano.zonas[0]?.clave ?? null);
    this.seleccion.set(null);
    this.borrandoZona.set(false);
    this.cambiado();
  }

  // ---------- Mesas y elementos ----------

  /** Una mesa nueva (cuadrada, de 4) en el primer hueco de la zona, con el siguiente número. */
  anadirMesaNueva(): void {
    const plano = this.plano();
    const zona = this.zona();
    if (!plano || !zona) {
      return;
    }
    const numero = Math.max(0, ...plano.mesas.map(m => m.numero ?? 0)) + 1;
    const mesa: MesaDelPlano = {
      id: null, numero, zona: zona.clave, x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4
    };
    this.ponerEnHueco(mesa, zona, [...plano.mesas, ...plano.elementos]);
    plano.mesas.push(mesa);
    this.seleccionar({ tipo: 'mesa', cosa: mesa });
    this.cambiado();
  }

  /** Una mesa que ya existe y no está en el plano, al primer hueco de la zona activa. */
  colocar(mesa: MesaDelPlano): void {
    const plano = this.plano();
    const zona = this.zona();
    if (!plano || !zona) {
      return;
    }
    mesa.zona = zona.clave;
    this.ponerEnHueco(mesa, zona, [...plano.mesas.filter(m => m !== mesa), ...plano.elementos]);
    this.seleccionar({ tipo: 'mesa', cosa: mesa });
    this.cambiado();
  }

  anadirElemento(tipo: TipoElementoPlano): void {
    const plano = this.plano();
    const zona = this.zona();
    if (!plano || !zona || plano.elementos.length >= LIMITES_PLANO.elementos) {
      return;
    }
    const tamano = TAMANO_ELEMENTO[tipo];
    const elemento: ElementoDelPlano = {
      id: null, zona: zona.clave, tipo, x: 0, y: 0,
      ancho: Math.min(tamano.ancho, zona.ancho), alto: Math.min(tamano.alto, zona.alto), giro: 0
    };
    plano.elementos.push(elemento);
    this.seleccionar({ tipo: 'elemento', cosa: elemento });
    this.cambiado();
  }

  /** Pasa la mesa a otra zona, al primer hueco libre, y enseña esa zona con la mesa elegida. */
  moverAZona(mesa: MesaDelPlano, clave: string | null): void {
    const plano = this.plano();
    const destino = plano?.zonas.find(z => z.clave === clave);
    if (!plano || !destino || mesa.zona === destino.clave) {
      return;
    }
    mesa.zona = destino.clave;
    this.ponerEnHueco(mesa, destino, [...plano.mesas.filter(m => m !== mesa), ...plano.elementos]);
    this.zonaActiva.set(destino.clave);
    this.seleccionar({ tipo: 'mesa', cosa: mesa });
    this.cambiado();
  }

  ponerForma(mesa: MesaDelPlano, forma: FormaMesa): void {
    if (mesa.forma !== forma) {
      mesa.forma = forma;
      this.cambiado();
    }
  }

  private ponerEnHueco(mesa: MesaDelPlano, zona: ZonaPlano, otras: (MesaDelPlano | ElementoDelPlano)[]): void {
    const sitio = sitioLibre(mesa, zona, otras) ?? ajustarAZona(mesa, 0, 0, zona);
    mesa.x = sitio.x;
    mesa.y = sitio.y;
  }

  seleccionar(seleccion: Seleccion | null): void {
    this.seleccion.set(seleccion);
  }

  esSeleccionada(cosa: MesaDelPlano | ElementoDelPlano): boolean {
    return this.seleccion()?.cosa === cosa;
  }

  /** Mesa: queda sin colocar (no se borra: tiene su QR y su historial). Elemento: se quita. */
  quitar(seleccion: Seleccion | null = this.seleccion()): void {
    const plano = this.plano();
    if (!plano || !seleccion) {
      return;
    }
    if (seleccion.tipo === 'mesa') {
      seleccion.cosa.zona = null;
    } else {
      plano.elementos = plano.elementos.filter(e => e !== seleccion.cosa);
    }
    this.seleccion.set(null);
    this.cambiado();
  }

  girar(cosa: MesaDelPlano | ElementoDelPlano): void {
    const zona = this.zona();
    if (!zona) {
      return;
    }
    cosa.giro = (cosa.giro === 90 ? 0 : 90) as Giro;
    const sitio = ajustarAZona(cosa, cosa.x, cosa.y, zona);
    cosa.x = sitio.x;
    cosa.y = sitio.y;
    this.cambiado();
  }

  mover(cosa: MesaDelPlano | ElementoDelPlano, x: number, y: number): void {
    const zona = this.zona();
    if (!zona) {
      return;
    }
    const sitio = ajustarAZona(cosa, x, y, zona);
    if (sitio.x !== cosa.x || sitio.y !== cosa.y) {
      cosa.x = sitio.x;
      cosa.y = sitio.y;
      this.cambiado();
    }
  }

  /** Teclado sobre una mesa o un elemento: flechas, R, Supr y Escape. */
  teclear(evento: KeyboardEvent, seleccion: Seleccion): void {
    const cosa = seleccion.cosa;
    const pasos: Record<string, [number, number]> = {
      ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1]
    };
    const paso = pasos[evento.key];
    if (paso) {
      evento.preventDefault();
      this.seleccion.set(seleccion);
      this.mover(cosa, cosa.x + paso[0], cosa.y + paso[1]);
    } else if (evento.key === 'r' || evento.key === 'R') {
      evento.preventDefault();
      this.seleccion.set(seleccion);
      this.girar(cosa);
    } else if (evento.key === 'Delete' || evento.key === 'Backspace') {
      evento.preventDefault();
      this.quitar(seleccion);
    } else if (evento.key === 'Escape') {
      this.seleccion.set(null);
    } else if (evento.key === 'Enter' || evento.key === ' ') {
      evento.preventDefault();
      this.seleccion.set(seleccion);
    }
  }

  // ---------- Arrastrar ----------

  empezarArrastre(evento: PointerEvent, seleccion: Seleccion): void {
    const punto = this.casilla(evento);
    this.seleccion.set(seleccion);
    if (!punto) {
      return;
    }
    evento.preventDefault();
    (evento.currentTarget as Element | null)?.setPointerCapture?.(evento.pointerId);
    this.arrastre = { cosa: seleccion.cosa, dx: punto.x - seleccion.cosa.x, dy: punto.y - seleccion.cosa.y };
  }

  arrastrar(evento: PointerEvent): void {
    if (!this.arrastre) {
      return;
    }
    const punto = this.casilla(evento);
    if (punto) {
      this.mover(this.arrastre.cosa, punto.x - this.arrastre.dx, punto.y - this.arrastre.dy);
    }
  }

  soltar(): void {
    this.arrastre = null;
  }

  /** El punto del puntero en casillas de la cuadrícula (con decimales). */
  private casilla(evento: PointerEvent): { x: number; y: number } | null {
    const svg = this.lienzo()?.nativeElement;
    const matriz = svg?.getScreenCTM?.();
    if (!svg || !matriz) {
      return null;
    }
    const punto = svg.createSVGPoint();
    punto.x = evento.clientX;
    punto.y = evento.clientY;
    const enPlano = punto.matrixTransform(matriz.inverse());
    return { x: enPlano.x, y: enPlano.y };
  }

  // ---------- Dibujar ----------

  sitio(cosa: MesaDelPlano | ElementoDelPlano): { x: number; y: number; ancho: number; alto: number } {
    const h = hueco(cosa);
    return { x: h.x1, y: h.y1, ancho: h.x2 - h.x1, alto: h.y2 - h.y1 };
  }

  /** La mesa con sus sillas, como la verá el camarero. */
  dibujo(mesa: MesaDelPlano): MesaConSillas {
    return mesaConSillas(this.sitio(mesa), mesa.forma, mesa.plazas);
  }

  vista(zona: ZonaPlano): string {
    return vistaZona(zona);
  }

  nombre(mesa: MesaDelPlano): string {
    return nombreMesa(mesa);
  }

  etiquetaMesa(mesa: MesaDelPlano): string {
    return `${nombreMesa(mesa)}, ${NOMBRE_FORMA[mesa.forma].toLowerCase()}, ${mesa.plazas} plazas, columna ${mesa.x + 1}, fila ${mesa.y + 1}`
      + (mesa.giro === 90 ? ', girada' : '') + (this.montadas().has(mesa) ? ', se monta sobre otra mesa' : '');
  }

  etiquetaElemento(elemento: ElementoDelPlano): string {
    return `${NOMBRE_ELEMENTO[elemento.tipo]}, columna ${elemento.x + 1}, fila ${elemento.y + 1}`;
  }

  // ---------- Guardar ----------

  guardar(): void {
    const plano = this.plano();
    if (!plano || this.guardando() || this.problemas().length) {
      return;
    }
    this.guardando.set(true);
    this.error.set('');
    const enviar: Plano = {
      ...plano,
      zonas: plano.zonas.map((z, orden) => ({ ...z, nombre: z.nombre.trim(), orden }))
    };
    this.planos.guardar(enviar).subscribe({
      next: guardado => {
        this.guardando.set(false);
        this.poner(guardado);
        this.avisos.flotante('Plano guardado: el camarero ya lo ve así');
      },
      error: (err: HttpErrorResponse) => {
        this.guardando.set(false);
        this.conflicto.set(err?.status === 409);
        this.error.set(err?.error?.message || 'No se ha podido guardar el plano. Inténtalo de nuevo.');
      }
    });
  }
}
