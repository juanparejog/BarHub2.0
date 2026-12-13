import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../../auth/auth.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { GestionarIngredientesComponent, coincide, nombreValido } from './gestionar-ingredientes.component';
import { IngredienteService, type IngredienteCatalogo } from './ingrediente.service';
import { ProveedorService } from '../gestionar-proveedores/proveedor.service';

function ingrediente(datos: Partial<IngredienteCatalogo>): IngredienteCatalogo {
  return { id: 1, nombre: 'Cebolla', estado: 'DISPONIBLE', productos: [], ...datos };
}

describe('nombreValido', () => {
  it('quita espacios de más; vacío, largo o con comas no vale', () => {
    expect(nombreValido('  Pimiento   verde ')).toBe('Pimiento verde');
    expect(nombreValido('   ')).toBeNull();
    expect(nombreValido('Sal, pimienta')).toBeNull();
    expect(nombreValido('x'.repeat(41))).toBeNull();
    expect(nombreValido(null)).toBeNull();
  });
});

describe('coincide (ingredientes)', () => {
  const cebolla = ingrediente({ nombre: 'Cebolla', productos: ['Tortilla española'] });

  it('busca sin mayúsculas ni tildes, también por producto', () => {
    expect(coincide(cebolla, 'CEBOLLA', false)).toBe(true);
    expect(coincide(cebolla, 'espanola', false)).toBe(true);
    expect(coincide(cebolla, 'ajo', false)).toBe(false);
  });

  it('el filtro deja lo que queda poco o está agotado', () => {
    expect(coincide(cebolla, '', true)).toBe(false);
    expect(coincide({ ...cebolla, estado: 'QUEDA_POCO' }, '', true)).toBe(true);
    expect(coincide({ ...cebolla, estado: 'AGOTADO' }, '', true)).toBe(true);
  });
});

describe('GestionarIngredientesComponent', () => {
  let listar: ReturnType<typeof vi.fn>;
  let cambiarEstado: ReturnType<typeof vi.fn>;
  let crear: ReturnType<typeof vi.fn>;
  let renombrar: ReturnType<typeof vi.fn>;
  let borrar: ReturnType<typeof vi.fn>;
  let asignarIngrediente: ReturnType<typeof vi.fn>;
  let listarProveedores: ReturnType<typeof vi.fn>;
  let flotante: ReturnType<typeof vi.fn>;
  let avisos: Subject<void>;
  let admin: boolean;

  function crearComponente() {
    TestBed.configureTestingModule({
      providers: [
        { provide: IngredienteService, useValue: { listar, cambiarEstado, crear, renombrar, borrar } },
        { provide: ProveedorService, useValue: { listar: listarProveedores, asignarIngrediente } },
        { provide: TiempoRealService, useValue: { recargas: () => avisos } },
        { provide: AvisoService, useValue: { flotante } },
        { provide: AuthService, useValue: { hasRole: () => admin } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: vi.fn() } }
      ]
    });
    const componente = TestBed.runInInjectionContext(() => new GestionarIngredientesComponent());
    componente.ngOnInit();
    return componente;
  }

  beforeEach(() => {
    TestBed.resetTestingModule();
    avisos = new Subject<void>();
    admin = false;
    listar = vi.fn(() => of([
      ingrediente({ id: 1, nombre: 'Cebolla', productos: ['Tortilla'] }),
      ingrediente({ id: 2, nombre: 'Patata', estado: 'QUEDA_POCO', productos: ['Tortilla', 'Bravas'] }),
      ingrediente({ id: 3, nombre: 'Perejil' })
    ]));
    cambiarEstado = vi.fn((id: number, estado: IngredienteCatalogo['estado']) => of(ingrediente({ id, estado })));
    crear = vi.fn((nombre: string) => of(ingrediente({ id: 9, nombre })));
    renombrar = vi.fn((id: number, nombre: string) => of(ingrediente({ id, nombre })));
    borrar = vi.fn(() => of(undefined));
    listarProveedores = vi.fn(() => of([{ id: 7, nombre: 'Huerta', telefono: null, correo: null, notas: null, ingredientes: 0, productos: 0 }]));
    asignarIngrediente = vi.fn((id: number, proveedorId: number | null) =>
      of(ingrediente({ id, proveedorId, proveedor: proveedorId ? 'Huerta' : null })));
    flotante = vi.fn();
  });

  it('carga con cada aviso del servidor y filtra lo que hay que pedir', () => {
    const c = crearComponente();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(c.ingredientes).toHaveLength(3);
    expect(c.porPedir).toBe(1);
    c.soloPorPedir = true;
    expect(c.filtrados.map(i => i.id)).toEqual([2]);
    avisos.next();
    expect(listar).toHaveBeenCalledTimes(2);
  });

  it('cambia el estado y pone lo que responde el servidor; el mismo estado no se envía', () => {
    const c = crearComponente();
    avisos.next();
    c.cambiarEstado(c.ingredientes[0], 'AGOTADO');
    expect(cambiarEstado).toHaveBeenCalledWith(1, 'AGOTADO');
    expect(c.ingredientes[0].estado).toBe('AGOTADO');
    expect(c.guardando).toBeNull();
    c.cambiarEstado(c.ingredientes[0], 'AGOTADO');
    expect(cambiarEstado).toHaveBeenCalledTimes(1);
  });

  it('el administrador añade, renombra y borra; un nombre con comas no se envía', () => {
    admin = true;
    const c = crearComponente();
    avisos.next();
    expect(c.esAdmin).toBe(true);

    c.nuevo = '  Ajo   negro ';
    c.crear();
    expect(crear).toHaveBeenCalledWith('Ajo negro');
    expect(c.ingredientes.map(i => i.nombre)).toEqual(['Ajo negro', 'Cebolla', 'Patata', 'Perejil']);
    expect(c.nuevo).toBe('');

    c.nuevo = 'Sal, pimienta';
    c.crear();
    expect(crear).toHaveBeenCalledTimes(1);
    expect(flotante).toHaveBeenCalledWith(expect.stringContaining('sin comas'), 'error');

    const cebolla = c.ingredientes.find(i => i.id === 1)!;
    c.empezarARenombrar(cebolla);
    c.renombrando[1] = 'Cebolleta';
    c.renombrar(cebolla);
    expect(renombrar).toHaveBeenCalledWith(1, 'Cebolleta');
    expect(c.renombrando[1]).toBeUndefined();

    c.borrar(c.ingredientes.find(i => i.id === 2)!);
    expect(borrar).not.toHaveBeenCalled();
    c.borrar(c.ingredientes.find(i => i.id === 3)!);
    expect(borrar).toHaveBeenCalledWith(3);
    expect(c.ingredientes.some(i => i.id === 3)).toBe(false);
  });

  it('el administrador elige el proveedor; el personal no carga la lista de proveedores', () => {
    const empleado = crearComponente();
    avisos.next();
    expect(listarProveedores).not.toHaveBeenCalled();
    expect(empleado.proveedores).toEqual([]);

    TestBed.resetTestingModule();
    admin = true;
    const c = crearComponente();
    avisos.next();
    expect(c.proveedores.map(p => p.nombre)).toEqual(['Huerta']);
    c.asignarProveedor(c.ingredientes[0], '7');
    expect(asignarIngrediente).toHaveBeenCalledWith(1, 7);
    expect(c.ingredientes[0].proveedor).toBe('Huerta');
    // El mismo no se envía; vacío es «sin proveedor»
    c.asignarProveedor(c.ingredientes[0], '7');
    expect(asignarIngrediente).toHaveBeenCalledTimes(1);
    c.asignarProveedor(c.ingredientes[0], '');
    expect(asignarIngrediente).toHaveBeenLastCalledWith(1, null);
  });

  it('enseña el motivo del servidor (función apagada o error al guardar)', () => {
    listar = vi.fn(() => throwError(() => ({ status: 409, error: { message: 'Los ingredientes son solo informativos.' } })));
    const c = crearComponente();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(flotante).toHaveBeenCalledWith('Los ingredientes son solo informativos.', 'error');
  });
});
