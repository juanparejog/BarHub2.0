import { ChangeDetectorRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../../auth/auth.service';
import { AjustesService, type AjustesLocal } from '../../services/ajustes.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { ProveedorService } from '../gestionar-proveedores/proveedor.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { GestionarStockComponent, coincide, leerUnidades } from './gestionar-stock.component';
import { StockService, type StockProducto } from './stock.service';

function producto(datos: Partial<StockProducto>): StockProducto {
  return {
    id: 1, nombre: 'Coca-Cola', tipoProducto: 'BEBIDA', imagen: null, agotado: false, unidades: null,
    minimo: null, bajoMinimo: false, sinExistencias: false, ...datos
  };
}

describe('leerUnidades', () => {
  it('vacío es sin contar; un entero de 0 a 99.999 vale; lo demás no', () => {
    expect(leerUnidades('')).toBeNull();
    expect(leerUnidades('  ')).toBeNull();
    expect(leerUnidades(' 12 ')).toBe(12);
    expect(leerUnidades('0')).toBe(0);
    expect(leerUnidades(7)).toBe(7);
    expect(leerUnidades('-1')).toBeUndefined();
    expect(leerUnidades('2,5')).toBeUndefined();
    expect(leerUnidades('100000')).toBeUndefined();
  });
});

describe('coincide', () => {
  const lata = producto({ nombre: 'Café con leche', tipoProducto: 'BEBIDA' });

  it('busca sin mayúsculas ni tildes, también por tipo', () => {
    expect(coincide(lata, 'CAFE', false)).toBe(true);
    expect(coincide(lata, 'bebida', false)).toBe(true);
    expect(coincide(lata, 'tortilla', false)).toBe(false);
  });

  it('el filtro deja lo bajo mínimo y lo agotado', () => {
    expect(coincide(lata, '', true)).toBe(false);
    expect(coincide({ ...lata, bajoMinimo: true }, '', true)).toBe(true);
    expect(coincide({ ...lata, sinExistencias: true }, '', true)).toBe(true);
  });
});

describe('GestionarStockComponent', () => {
  let listar: ReturnType<typeof vi.fn>;
  let ajustar: ReturnType<typeof vi.fn>;
  let sumar: ReturnType<typeof vi.fn>;
  let flotante: ReturnType<typeof vi.fn>;
  let avisos: Subject<void>;
  let admin: boolean;
  let ajustes: ReturnType<typeof signal<AjustesLocal | null>>;
  let listarProveedores: ReturnType<typeof vi.fn>;
  let asignarProducto: ReturnType<typeof vi.fn>;

  function crear() {
    TestBed.configureTestingModule({
      providers: [
        { provide: StockService, useValue: { listar, ajustar, sumar } },
        { provide: AuthService, useValue: { hasRole: () => admin } },
        { provide: AjustesService, useValue: { ajustes } },
        { provide: ProveedorService, useValue: { listar: listarProveedores, asignarProducto } },
        { provide: TiempoRealService, useValue: { recargas: () => avisos } },
        { provide: AvisoService, useValue: { flotante } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: vi.fn() } }
      ]
    });
    const componente = TestBed.runInInjectionContext(() => new GestionarStockComponent());
    componente.ngOnInit();
    return componente;
  }

  beforeEach(() => {
    TestBed.resetTestingModule();
    avisos = new Subject<void>();
    listar = vi.fn(() => of([
      producto({ id: 1, nombre: 'Coca-Cola', unidades: 2, minimo: 3, bajoMinimo: true }),
      producto({ id: 2, nombre: 'Tortilla', tipoProducto: 'TAPA' })
    ]));
    ajustar = vi.fn((id: number, a: { unidades: number | null; minimo: number | null; agotado: boolean }) =>
      of(producto({ id, unidades: a.unidades, minimo: a.minimo, agotado: a.agotado, sinExistencias: a.agotado })));
    sumar = vi.fn((id: number, cantidad: number) => of(producto({ id, unidades: 2 + cantidad, minimo: 3 })));
    flotante = vi.fn();
    admin = false;
    ajustes = signal<AjustesLocal | null>(null);
    listarProveedores = vi.fn(() => of([{ id: 4, nombre: 'Bebidas', telefono: null, correo: null, notas: null, ingredientes: 0, productos: 0 }]));
    asignarProducto = vi.fn((id: number, proveedorId: number | null) =>
      of(producto({ id, unidades: 2, minimo: 3, proveedorId, proveedor: proveedorId ? 'Bebidas' : null })));
  });

  it('la columna de proveedor solo sale con los proveedores encendidos; el administrador lo elige', () => {
    admin = true;
    const c = crear();
    avisos.next();
    expect(c.conProveedores).toBe(false);
    expect(listarProveedores).not.toHaveBeenCalled();

    ajustes.set({ stockProductos: true, ingredientesProveedores: true } as AjustesLocal);
    avisos.next();
    expect(c.conProveedores).toBe(true);
    expect(c.proveedores.map(p => p.nombre)).toEqual(['Bebidas']);
    c.asignarProveedor(c.productos[0], '4');
    expect(asignarProducto).toHaveBeenCalledWith(1, 4);
    expect(c.productos[0].proveedor).toBe('Bebidas');
    c.asignarProveedor(c.productos[0], '4');
    expect(asignarProducto).toHaveBeenCalledTimes(1);
  });

  it('carga con cada aviso del servidor y filtra lo bajo mínimo', () => {
    const c = crear();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(c.productos).toHaveLength(2);
    expect(c.avisosDeStock).toBe(1);
    c.soloBajoMinimo = true;
    expect(c.filtrados.map(p => p.id)).toEqual([1]);
    avisos.next();
    expect(listar).toHaveBeenCalledTimes(2);
  });

  it('+1 / −1 envía el cambio y pone lo que responde el servidor', () => {
    const c = crear();
    avisos.next();
    c.sumar(c.productos[0], 1);
    expect(sumar).toHaveBeenCalledWith(1, 1);
    expect(c.productos[0].unidades).toBe(3);
    expect(c.guardando).toBeNull();
  });

  it('marcar agotado no toca las unidades', () => {
    const c = crear();
    avisos.next();
    c.alternarAgotado(c.productos[0]);
    expect(ajustar).toHaveBeenCalledWith(1, { unidades: 2, minimo: 3, agotado: true });
    expect(c.productos[0].sinExistencias).toBe(true);
  });

  it('poner unidades: vacío es dejar de contar; un número mal escrito no se envía', () => {
    const c = crear();
    avisos.next();
    const tortilla = c.productos[1];
    c.editar(tortilla);
    c.ediciones[2] = { unidades: '12', minimo: '' };
    c.guardarEdicion(tortilla);
    expect(ajustar).toHaveBeenCalledWith(2, { unidades: 12, minimo: null, agotado: false });
    expect(c.ediciones[2]).toBeUndefined();

    c.editar(c.productos[1]);
    c.ediciones[2] = { unidades: 'doce', minimo: '' };
    c.guardarEdicion(c.productos[1]);
    expect(ajustar).toHaveBeenCalledTimes(1);
    expect(flotante).toHaveBeenCalledWith(expect.stringContaining('números enteros'), 'error');
  });

  it('enseña el motivo del servidor si no se puede guardar', () => {
    sumar = vi.fn(() => throwError(() => ({ error: { message: 'No quedan tantas unidades de «Coca-Cola»: hay 2.' } })));
    const c = crear();
    avisos.next();
    c.sumar(c.productos[0], -5);
    expect(flotante).toHaveBeenCalledWith('No quedan tantas unidades de «Coca-Cola»: hay 2.', 'error');
    expect(c.guardando).toBeNull();
  });

  it('con la función apagada (409) lo dice', () => {
    listar = vi.fn(() => throwError(() => ({ status: 409, error: { message: 'El stock de productos está desactivado.' } })));
    const c = crear();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(flotante).toHaveBeenCalledWith('El stock de productos está desactivado.', 'error');
  });
});
