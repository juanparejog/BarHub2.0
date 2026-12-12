import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { EMPTY, Subject, of } from 'rxjs';
import { catchError, switchMap, takeUntil } from 'rxjs/operators';
import { AuthService } from '../../auth/auth.service';
import { AjustesService } from '../../services/ajustes.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { funcionActiva } from '../../shared/funciones';
import { type Proveedor, ProveedorService } from '../gestionar-proveedores/proveedor.service';
import { type AjusteStock, StockService, type StockProducto } from './stock.service';

/** Lo que se está escribiendo en una fila: las unidades y el mínimo como texto (vacío: sin contar / sin aviso). */
interface Edicion {
  unidades: string;
  minimo: string;
}

export const MAX_UNIDADES = 99_999;

/** «12» → 12; vacío → null; lo que no sea un entero de 0 a 99.999 → undefined (no se puede guardar). */
export function leerUnidades(texto: string | number | null | undefined): number | null | undefined {
  const limpio = String(texto ?? '').trim();
  if (limpio === '') {
    return null;
  }
  if (!/^\d{1,5}$/.test(limpio)) {
    return undefined;
  }
  const valor = Number(limpio);
  return valor <= MAX_UNIDADES ? valor : undefined;
}

/** Si el producto entra en lo que se busca (sin distinguir mayúsculas ni tildes) y en el filtro. */
export function coincide(producto: StockProducto, busqueda: string, soloBajoMinimo: boolean): boolean {
  if (soloBajoMinimo && !producto.bajoMinimo && !producto.sinExistencias) {
    return false;
  }
  const normalizar = (texto: string) => texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();
  const termino = normalizar(busqueda.trim());
  return !termino || normalizar(`${producto.nombre} ${producto.tipoProducto ?? ''}`).includes(termino);
}

/**
 * Pantalla «Stock» del personal: buscar, +1 / −1, poner las unidades y el mínimo, marcar agotado y
 * ver lo que está bajo mínimo. Con «Ingredientes y proveedores» encendido, también a quién se le pide
 * cada producto (lo elige el administrador). Se recarga sola con cada pedido o ajuste (tiempo real).
 * Solo se abre con «Stock de productos» encendido en los ajustes (funcionGuard).
 */
@Component({
  selector: 'app-gestionar-stock',
  templateUrl: './gestionar-stock.component.html',
  styleUrls: ['./gestionar-stock.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class GestionarStockComponent implements OnInit, OnDestroy {
  private readonly stockService = inject(StockService);
  private readonly tiempoReal = inject(TiempoRealService);
  private readonly avisos = inject(AvisoService);
  private readonly servicioProveedores = inject(ProveedorService);
  private readonly ajustes = inject(AjustesService).ajustes;
  private readonly cdr = inject(ChangeDetectorRef);
  private readonly destroy$ = new Subject<void>();

  readonly esAdmin = inject(AuthService).hasRole(['ROLE_ADMIN']);

  productos: StockProducto[] = [];
  /** Para elegir el proveedor de cada producto (solo administradores, con los proveedores encendidos). */
  proveedores: Proveedor[] = [];
  cargando = true;
  busqueda = '';
  soloBajoMinimo = false;
  /** Filas que se están editando, por id del producto. */
  ediciones: Record<number, Edicion> = {};
  /** Producto que se está guardando: sus botones no se pulsan dos veces. */
  guardando: number | null = null;

  ngOnInit(): void {
    this.tiempoReal.recargas('personal').pipe(
      switchMap(() => this.stockService.listar().pipe(catchError((error: HttpErrorResponse) => {
        this.cargando = false;
        this.avisos.flotante(this.mensaje(error, 'No se pudo cargar el stock.'), 'error');
        this.cdr.markForCheck();
        return EMPTY;
      }))),
      takeUntil(this.destroy$)
    ).subscribe(productos => {
      this.productos = productos;
      this.cargando = false;
      this.cdr.markForCheck();
    });
    if (this.esAdmin) {
      this.tiempoReal.recargas('personal').pipe(
        switchMap(() => this.conProveedores
          ? this.servicioProveedores.listar().pipe(catchError(() => of([] as Proveedor[])))
          : of([] as Proveedor[])),
        takeUntil(this.destroy$)
      ).subscribe(proveedores => {
        this.proveedores = proveedores;
        this.cdr.markForCheck();
      });
    }
  }

  /** Si el local lleva los proveedores: sale la columna «Proveedor». */
  get conProveedores(): boolean {
    return funcionActiva(this.ajustes(), 'ingredientesProveedores');
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  get filtrados(): StockProducto[] {
    return this.productos.filter(p => coincide(p, this.busqueda, this.soloBajoMinimo));
  }

  /** Cuántos están bajo mínimo o agotados, para el botón del filtro. */
  get avisosDeStock(): number {
    return this.productos.filter(p => p.bajoMinimo || p.sinExistencias).length;
  }

  /** +1 / −1 (o lo que se pase). Solo en productos que llevan la cuenta de unidades. */
  sumar(producto: StockProducto, cantidad: number): void {
    this.enviar(producto, this.stockService.sumar(producto.id, cantidad));
  }

  /** Marca o quita «Agotado» al momento, sin tocar las unidades. */
  alternarAgotado(producto: StockProducto): void {
    this.enviar(producto, this.stockService.ajustar(producto.id,
      { unidades: producto.unidades, minimo: producto.minimo, agotado: !producto.agotado }));
  }

  /** A quién se le piden las unidades (null: a nadie). */
  asignarProveedor(producto: StockProducto, valor: string): void {
    const proveedorId = valor ? Number(valor) : null;
    if ((producto.proveedorId ?? null) === proveedorId) {
      return;
    }
    this.enviar(producto, this.servicioProveedores.asignarProducto<StockProducto>(producto.id, proveedorId));
  }

  editar(producto: StockProducto): void {
    this.ediciones[producto.id] = {
      unidades: producto.unidades == null ? '' : String(producto.unidades),
      minimo: producto.minimo == null ? '' : String(producto.minimo)
    };
  }

  cancelarEdicion(producto: StockProducto): void {
    delete this.ediciones[producto.id];
  }

  /** Lo que se ha escrito, listo para guardar; null si algo no vale. */
  ajusteDe(producto: StockProducto): AjusteStock | null {
    const edicion = this.ediciones[producto.id];
    if (!edicion) {
      return null;
    }
    const unidades = leerUnidades(edicion.unidades);
    const minimo = leerUnidades(edicion.minimo);
    if (unidades === undefined || minimo === undefined) {
      return null;
    }
    return { unidades, minimo, agotado: producto.agotado };
  }

  guardarEdicion(producto: StockProducto): void {
    const ajuste = this.ajusteDe(producto);
    if (!ajuste) {
      this.avisos.flotante(`Las unidades y el mínimo son números enteros de 0 a ${MAX_UNIDADES.toLocaleString('es-ES')}, o vacíos.`, 'error');
      return;
    }
    this.enviar(producto, this.stockService.ajustar(producto.id, ajuste), () => this.cancelarEdicion(producto));
  }

  private enviar(producto: StockProducto, peticion: ReturnType<StockService['ajustar']>, despues?: () => void): void {
    if (this.guardando !== null) {
      return;
    }
    this.guardando = producto.id;
    peticion.subscribe({
      next: actualizado => {
        this.productos = this.productos.map(p => p.id === actualizado.id ? actualizado : p);
        this.guardando = null;
        despues?.();
        this.cdr.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.guardando = null;
        this.avisos.flotante(this.mensaje(error, 'No se pudo guardar el stock.'), 'error');
        this.cdr.markForCheck();
      }
    });
  }

  private mensaje(error: HttpErrorResponse, porDefecto: string): string {
    const texto = error?.error?.message;
    return typeof texto === 'string' && texto ? texto : porDefecto;
  }
}
