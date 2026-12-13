import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { EMPTY, Observable, Subject, forkJoin, merge } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';
import { AjustesService } from '../../services/ajustes.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import {
  type DatosProveedor, type GrupoCompra, type LineaCompra, type Proveedor, ProveedorService
} from './proveedor.service';

/** Tope de unidades de un producto al recibirlo de golpe (como en el servidor). */
export const MAX_RECIBIDO = 1000;

/** Lo que se va a pedir de una línea: si entra en el pedido y cuánto (texto libre en los ingredientes). */
export interface EdicionLinea {
  incluir: boolean;
  cantidad: string;
}

/** Una línea con lo que se ha escrito, lista para el mensaje. */
export interface LineaPedido {
  nombre: string;
  tipo: LineaCompra['tipo'];
  cantidad: string;
}

/** Clave de una línea de la lista (un ingrediente y un producto pueden tener el mismo id). */
export function clave(linea: Pick<LineaCompra, 'tipo' | 'id'>): string {
  return `${linea.tipo}-${linea.id}`;
}

/** Lo que se propone pedir: las unidades sugeridas en los productos; en los ingredientes, nada (se escribe). */
export function cantidadInicial(linea: LineaCompra): string {
  return linea.tipo === 'PRODUCTO' && linea.sugerido != null ? String(linea.sugerido) : '';
}

/** «24» → 24; lo que no sea un entero de 1 a 1.000 → null (no se puede recibir). */
export function leerCantidad(texto: string | null | undefined): number | null {
  const limpio = (texto ?? '').trim();
  if (!/^\d{1,4}$/.test(limpio)) {
    return null;
  }
  const valor = Number(limpio);
  return valor >= 1 && valor <= MAX_RECIBIDO ? valor : null;
}

/**
 * El número para wa.me: solo cifras y con prefijo. Un número español sin prefijo (9 cifras) lleva el
 * 34; «0034...» y «+34...» se quedan en «34...». Null si no hay teléfono.
 */
export function numeroWhatsApp(telefono: string | null | undefined): string | null {
  const texto = (telefono ?? '').trim();
  let cifras = texto.replace(/\D/g, '');
  if (!cifras) {
    return null;
  }
  if (!texto.startsWith('+') && cifras.startsWith('00')) {
    cifras = cifras.slice(2);
  } else if (!texto.startsWith('+') && cifras.length === 9) {
    cifras = `34${cifras}`;
  }
  return cifras;
}

/** El mensaje del pedido, igual para WhatsApp y para el correo. */
export function textoPedido(local: string, proveedor: string, lineas: readonly LineaPedido[]): string {
  const filas = lineas.map(l => {
    const cantidad = l.cantidad.trim();
    if (!cantidad) {
      return `- ${l.nombre}`;
    }
    return l.tipo === 'PRODUCTO' && /^\d+$/.test(cantidad) ? `- ${l.nombre}: ${cantidad} uds.` : `- ${l.nombre}: ${cantidad}`;
  });
  const quien = local.trim() ? ` de ${local.trim()}` : '';
  return [`Hola, ${proveedor}. Os pasamos el pedido${quien}:`, ...filas, 'Gracias.'].join('\n');
}

/** Abre WhatsApp con el mensaje escrito; BarHub no envía nada por su cuenta. */
export function enlaceWhatsApp(telefono: string | null | undefined, texto: string): string | null {
  const numero = numeroWhatsApp(telefono);
  return numero ? `https://wa.me/${numero}?text=${encodeURIComponent(texto)}` : null;
}

/** Abre el programa de correo con todo puesto. */
export function enlaceCorreo(correo: string | null | undefined, asunto: string, texto: string): string | null {
  const destino = (correo ?? '').trim();
  return destino
    ? `mailto:${encodeURIComponent(destino).replace('%40', '@')}?subject=${encodeURIComponent(asunto)}&body=${encodeURIComponent(texto)}`
    : null;
}

/** «1 ingrediente», «3 ingredientes»; vacío si no hay ninguno. */
function cuantos(n: number, uno: string, varios: string): string {
  if (!n) {
    return '';
  }
  return `${n} ${n === 1 ? uno : varios}`;
}

const FORMULARIO_VACIO: DatosProveedor = { nombre: '', telefono: '', correo: '', notas: '' };

/**
 * Pantalla «Proveedores» del personal: la lista de la compra junta, por proveedor, los ingredientes que
 * quedan poco o están agotados y los productos sin unidades o bajo mínimo. Se elige qué pedir y cuánto,
 * y se envía por WhatsApp o por correo con el mensaje escrito. «Recibido» suma las unidades y deja los
 * ingredientes en Disponible. El administrador además da de alta, cambia y borra proveedores. Se
 * recarga sola con cada cambio (tiempo real). Solo se abre con «Ingredientes y proveedores» encendido.
 */
@Component({
  selector: 'app-gestionar-proveedores',
  templateUrl: './gestionar-proveedores.component.html',
  styleUrls: ['./gestionar-proveedores.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class GestionarProveedoresComponent implements OnInit, OnDestroy {
  private readonly servicio = inject(ProveedorService);
  private readonly tiempoReal = inject(TiempoRealService);
  private readonly avisos = inject(AvisoService);
  private readonly auth = inject(AuthService);
  private readonly ajustes = inject(AjustesService).ajustes;
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly recargar$ = new Subject<void>();
  private readonly destroy$ = new Subject<void>();

  readonly esAdmin = this.auth.hasRole(['ROLE_ADMIN']);

  grupos: GrupoCompra[] = [];
  proveedores: Proveedor[] = [];
  cargando = true;
  /** Qué se pide de cada línea y cuánto, por {@link clave}. Se mantiene al recargar. */
  ediciones: Record<string, EdicionLinea> = {};
  formulario: DatosProveedor = { ...FORMULARIO_VACIO };
  /** El proveedor que se está cambiando en el formulario; null, uno nuevo. */
  editando: number | null = null;
  /** El que va a borrarse si se confirma. */
  confirmandoBorrar: number | null = null;
  /** Lo que se está guardando: sus botones no se pulsan dos veces. */
  guardando: string | null = null;

  ngOnInit(): void {
    merge(this.tiempoReal.recargas('personal'), this.recargar$).pipe(
      switchMap(() => forkJoin([this.servicio.listaDeLaCompra(), this.servicio.listar()]).pipe(
        catchError((error: HttpErrorResponse) => {
          this.cargando = false;
          this.avisos.flotante(this.mensaje(error, 'No se pudo cargar la lista de la compra.'), 'error');
          this.cdr.markForCheck();
          return EMPTY;
        }))),
      takeUntil(this.destroy$)
    ).subscribe(([grupos, proveedores]) => {
      this.grupos = grupos;
      this.proveedores = proveedores;
      for (const linea of grupos.flatMap(g => g.lineas)) {
        this.ediciones[clave(linea)] ??= { incluir: true, cantidad: cantidadInicial(linea) };
      }
      this.cargando = false;
      this.cdr.markForCheck();
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  clave = clave;

  /** Las líneas marcadas de un proveedor, con lo que se ha escrito. */
  seleccion(grupo: GrupoCompra): LineaPedido[] {
    return grupo.lineas
      .filter(l => this.ediciones[clave(l)]?.incluir)
      .map(l => ({ nombre: l.nombre, tipo: l.tipo, cantidad: this.ediciones[clave(l)].cantidad }));
  }

  texto(grupo: GrupoCompra): string {
    return textoPedido(this.ajustes()?.nombre ?? '', grupo.proveedor?.nombre ?? '', this.seleccion(grupo));
  }

  whatsApp(grupo: GrupoCompra): string | null {
    return this.seleccion(grupo).length ? enlaceWhatsApp(grupo.proveedor?.telefono, this.texto(grupo)) : null;
  }

  correo(grupo: GrupoCompra): string | null {
    if (!this.seleccion(grupo).length) {
      return null;
    }
    const local = this.ajustes()?.nombre?.trim();
    return enlaceCorreo(grupo.proveedor?.correo, local ? `Pedido de ${local}` : 'Pedido', this.texto(grupo));
  }

  /** Ha llegado lo marcado: suma las unidades escritas y deja los ingredientes disponibles. */
  recibir(grupo: GrupoCompra): void {
    const marcadas = grupo.lineas.filter(l => this.ediciones[clave(l)]?.incluir);
    if (!marcadas.length) {
      this.avisos.flotante('Marca qué ha llegado.', 'error');
      return;
    }
    const productos: { id: number; unidades: number }[] = [];
    for (const linea of marcadas.filter(l => l.tipo === 'PRODUCTO')) {
      const unidades = leerCantidad(this.ediciones[clave(linea)].cantidad);
      if (unidades === null) {
        this.avisos.flotante(`Escribe cuántas unidades de «${linea.nombre}» han llegado (de 1 a ${MAX_RECIBIDO}).`, 'error');
        return;
      }
      productos.push({ id: linea.id, unidades });
    }
    const ingredientes = marcadas.filter(l => l.tipo === 'INGREDIENTE').map(l => l.id);
    const recepcion = { proveedorId: grupo.proveedor?.id ?? null, productos, ingredientes };
    this.enviar(`recibir-${grupo.proveedor?.id ?? 'sin'}`, this.servicio.recibir(recepcion), respuesta => {
      for (const linea of marcadas) {
        delete this.ediciones[clave(linea)];
      }
      this.avisos.flotante(`Recibido: ${respuesta.cambios.join(', ')}.`);
      this.recargar$.next();
    });
  }

  // ---------- proveedores (administrador) ----------

  editar(proveedor: Proveedor): void {
    this.editando = proveedor.id;
    this.formulario = {
      nombre: proveedor.nombre,
      telefono: proveedor.telefono ?? '',
      correo: proveedor.correo ?? '',
      notas: proveedor.notas ?? ''
    };
  }

  cancelarEdicion(): void {
    this.editando = null;
    this.formulario = { ...FORMULARIO_VACIO };
  }

  guardar(): void {
    if (!this.formulario.nombre.trim()) {
      this.avisos.flotante('Escribe el nombre del proveedor.', 'error');
      return;
    }
    const id = this.editando;
    const peticion = id === null ? this.servicio.crear(this.formulario) : this.servicio.editar(id, this.formulario);
    this.enviar('formulario', peticion, guardado => {
      this.proveedores = id === null
        ? [...this.proveedores, guardado].sort((a, b) => a.nombre.localeCompare(b.nombre, 'es', { sensitivity: 'base' }))
        : this.proveedores.map(p => p.id === guardado.id ? guardado : p);
      this.avisos.flotante(id === null ? `«${guardado.nombre}» añadido.` : `«${guardado.nombre}» guardado.`);
      this.cancelarEdicion();
      this.recargar$.next();
    });
  }

  borrar(proveedor: Proveedor): void {
    if (this.confirmandoBorrar !== proveedor.id) {
      this.confirmandoBorrar = proveedor.id;
      return;
    }
    this.enviar(`borrar-${proveedor.id}`, this.servicio.borrar(proveedor.id), () => {
      this.confirmandoBorrar = null;
      this.proveedores = this.proveedores.filter(p => p.id !== proveedor.id);
      if (this.editando === proveedor.id) {
        this.cancelarEdicion();
      }
      this.recargar$.next();
    });
  }

  /** «3 ingredientes y 1 producto», o «Nada asignado». */
  asignados(proveedor: Proveedor): string {
    const partes = [
      cuantos(proveedor.ingredientes, 'ingrediente', 'ingredientes'),
      cuantos(proveedor.productos, 'producto', 'productos')
    ].filter(Boolean);
    return partes.length ? partes.join(' y ') : 'Nada asignado';
  }

  private enviar<T>(que: string, peticion: Observable<T>, alTerminar: (respuesta: T) => void): void {
    if (this.guardando !== null) {
      return;
    }
    this.guardando = que;
    peticion.subscribe({
      next: respuesta => {
        this.guardando = null;
        alTerminar(respuesta);
        this.cdr.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando = null;
        this.avisos.flotante(this.mensaje(error, 'No se pudo guardar.'), 'error');
        this.cdr.markForCheck();
      }
    });
  }

  private mensaje(error: HttpErrorResponse, porDefecto: string): string {
    const texto = error?.error?.message;
    return typeof texto === 'string' && texto ? texto : porDefecto;
  }
}
