import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { EMPTY, Observable, Subject, of } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { type EstadoIngrediente, type IngredienteCatalogo, IngredienteService } from './ingrediente.service';
import { type Proveedor, ProveedorService } from '../gestionar-proveedores/proveedor.service';

/** Los tres estados, en el orden de los botones. */
export const ESTADOS: readonly { valor: EstadoIngrediente; texto: string }[] = [
  { valor: 'DISPONIBLE', texto: 'Disponible' },
  { valor: 'QUEDA_POCO', texto: 'Queda poco' },
  { valor: 'AGOTADO', texto: 'Agotado' }
];

/** Lo mismo que acepta el servidor: de 1 a 40 caracteres y sin comas (separan los quitados en el pedido). */
export const MAX_NOMBRE = 40;

/** El nombre con espacios simples; null si no vale. */
export function nombreValido(texto: string | null | undefined): string | null {
  const limpio = (texto ?? '').replace(/\s+/g, ' ').trim();
  return limpio && limpio.length <= MAX_NOMBRE && !/[,;]/.test(limpio) ? limpio : null;
}

/** Si el ingrediente entra en lo que se busca (sin mayúsculas ni tildes, también por producto) y en el filtro. */
export function coincide(ingrediente: IngredienteCatalogo, busqueda: string, soloPorPedir: boolean): boolean {
  if (soloPorPedir && ingrediente.estado === 'DISPONIBLE') {
    return false;
  }
  const normalizar = (texto: string) => texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();
  const termino = normalizar(busqueda.trim());
  return !termino || normalizar(`${ingrediente.nombre} ${ingrediente.productos.join(' ')}`).includes(termino);
}

/**
 * Pantalla «Ingredientes» del personal: cada ingrediente del catálogo está Disponible, Queda poco o
 * Agotado. Uno agotado que no se puede quitar deja sus productos agotados en la carta; uno quitable
 * hace que se sirvan sin él. El administrador además añade, renombra, borra los que no se usan y elige
 * a qué proveedor se le pide cada uno (lista de la compra). Se
 * recarga sola con cada cambio (tiempo real). Solo se abre con «Ingredientes y proveedores» encendido.
 */
@Component({
  selector: 'app-gestionar-ingredientes',
  templateUrl: './gestionar-ingredientes.component.html',
  styleUrls: ['./gestionar-ingredientes.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class GestionarIngredientesComponent implements OnInit, OnDestroy {
  private readonly servicio = inject(IngredienteService);
  private readonly servicioProveedores = inject(ProveedorService);
  private readonly tiempoReal = inject(TiempoRealService);
  private readonly avisos = inject(AvisoService);
  private readonly auth = inject(AuthService);
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly destroy$ = new Subject<void>();

  readonly estados = ESTADOS;
  readonly maxNombre = MAX_NOMBRE;
  readonly esAdmin = this.auth.hasRole(['ROLE_ADMIN']);

  ingredientes: IngredienteCatalogo[] = [];
  /** Para elegir el proveedor de cada uno (solo administradores). */
  proveedores: Proveedor[] = [];
  cargando = true;
  busqueda = '';
  soloPorPedir = false;
  nuevo = '';
  /** Nombres que se están cambiando, por id. */
  renombrando: Record<number, string> = {};
  /** Lo que se está guardando (un id, o «nuevo»): sus botones no se pulsan dos veces. */
  guardando: number | 'nuevo' | null = null;

  ngOnInit(): void {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.servicio.listar().pipe(catchError((error: HttpErrorResponse) => {
        this.cargando = false;
        this.avisos.flotante(this.mensaje(error, 'No se pudieron cargar los ingredientes.'), 'error');
        this.cdr.markForCheck();
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe(ingredientes => {
      this.ingredientes = ingredientes;
      this.cargando = false;
      this.cdr.markForCheck();
    });
    if (this.esAdmin) {
      this.tiempoReal.recargas('personal').pipe(
        switchMap(() => this.servicioProveedores.listar().pipe(catchError(() => of([] as Proveedor[])))),
        takeUntil(this.destroy$)
      ).subscribe(proveedores => {
        this.proveedores = proveedores;
        this.cdr.markForCheck();
      });
    }
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  get filtrados(): IngredienteCatalogo[] {
    return this.ingredientes.filter(i => coincide(i, this.busqueda, this.soloPorPedir));
  }

  /** Cuántos quedan poco o están agotados, para el botón del filtro. */
  get porPedir(): number {
    return this.ingredientes.filter(i => i.estado !== 'DISPONIBLE').length;
  }

  cambiarEstado(ingrediente: IngredienteCatalogo, estado: EstadoIngrediente): void {
    if (ingrediente.estado === estado) {
      return;
    }
    this.enviar(ingrediente.id, this.servicio.cambiarEstado(ingrediente.id, estado), actualizado => this.poner(actualizado));
  }

  crear(): void {
    const nombre = nombreValido(this.nuevo);
    if (!nombre) {
      this.avisos.flotante(`El nombre tiene que tener entre 1 y ${MAX_NOMBRE} caracteres, sin comas.`, 'error');
      return;
    }
    this.enviar('nuevo', this.servicio.crear(nombre), creado => {
      this.ingredientes = [...this.ingredientes, creado]
        .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es', { sensitivity: 'base' }));
      this.nuevo = '';
    });
  }

  empezarARenombrar(ingrediente: IngredienteCatalogo): void {
    this.renombrando[ingrediente.id] = ingrediente.nombre;
  }

  cancelarRenombrar(ingrediente: IngredienteCatalogo): void {
    delete this.renombrando[ingrediente.id];
  }

  renombrar(ingrediente: IngredienteCatalogo): void {
    const nombre = nombreValido(this.renombrando[ingrediente.id]);
    if (!nombre) {
      this.avisos.flotante(`El nombre tiene que tener entre 1 y ${MAX_NOMBRE} caracteres, sin comas.`, 'error');
      return;
    }
    this.enviar(ingrediente.id, this.servicio.renombrar(ingrediente.id, nombre), actualizado => {
      this.poner(actualizado);
      this.cancelarRenombrar(ingrediente);
    });
  }

  /** Solo los que no lleva ningún producto (el servidor lo comprueba igual). */
  borrar(ingrediente: IngredienteCatalogo): void {
    if (ingrediente.productos.length) {
      return;
    }
    this.enviar(ingrediente.id, this.servicio.borrar(ingrediente.id), () => {
      this.ingredientes = this.ingredientes.filter(i => i.id !== ingrediente.id);
    });
  }

  /** A quién se le pide (null: a nadie). */
  asignarProveedor(ingrediente: IngredienteCatalogo, valor: string): void {
    const proveedorId = valor ? Number(valor) : null;
    if ((ingrediente.proveedorId ?? null) === proveedorId) {
      return;
    }
    this.enviar(ingrediente.id, this.servicioProveedores.asignarIngrediente<IngredienteCatalogo>(ingrediente.id, proveedorId),
      actualizado => this.poner(actualizado));
  }

  private poner(actualizado: IngredienteCatalogo): void {
    this.ingredientes = this.ingredientes.map(i => i.id === actualizado.id ? actualizado : i);
  }

  private enviar<T>(clave: number | 'nuevo', peticion: Observable<T>, alTerminar: (respuesta: T) => void): void {
    if (this.guardando !== null) {
      return;
    }
    this.guardando = clave;
    peticion.subscribe({
      next: respuesta => {
        this.guardando = null;
        alTerminar(respuesta);
        this.cdr.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando = null;
        this.avisos.flotante(this.mensaje(error, 'No se pudo guardar el ingrediente.'), 'error');
        this.cdr.markForCheck();
      }
    });
  }

  private mensaje(error: HttpErrorResponse, porDefecto: string): string {
    const texto = error?.error?.message;
    return typeof texto === 'string' && texto ? texto : porDefecto;
  }
}
