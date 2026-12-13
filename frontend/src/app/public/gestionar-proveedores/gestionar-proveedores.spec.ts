import { ChangeDetectorRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../../auth/auth.service';
import { AjustesService, type AjustesLocal } from '../../services/ajustes.service';
import { TiempoRealService } from '../../services/tiempo-real.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import {
  GestionarProveedoresComponent, cantidadInicial, clave, enlaceCorreo, enlaceWhatsApp, leerCantidad, numeroWhatsApp,
  textoPedido
} from './gestionar-proveedores.component';
import { type GrupoCompra, type LineaCompra, type Proveedor, ProveedorService } from './proveedor.service';

function proveedor(datos: Partial<Proveedor>): Proveedor {
  return { id: 1, nombre: 'Bebidas', telefono: null, correo: null, notas: null, ingredientes: 0, productos: 0, ...datos };
}

function linea(datos: Partial<LineaCompra>): LineaCompra {
  return { tipo: 'PRODUCTO', id: 1, nombre: 'Coca-Cola', motivo: 'Bajo mínimo', unidades: 2, minimo: 5, sugerido: 8, ...datos };
}

describe('numeroWhatsApp', () => {
  it('deja solo cifras y pone el 34 a los números españoles sin prefijo', () => {
    expect(numeroWhatsApp('600 11 22 33')).toBe('34600112233');
    expect(numeroWhatsApp('+34600112233')).toBe('34600112233');
    expect(numeroWhatsApp('0034600112233')).toBe('34600112233');
    expect(numeroWhatsApp('+351912345678')).toBe('351912345678');
    expect(numeroWhatsApp('')).toBeNull();
    expect(numeroWhatsApp(null)).toBeNull();
  });
});

describe('textoPedido y enlaces', () => {
  const lineas = [
    { nombre: 'Coca-Cola', tipo: 'PRODUCTO' as const, cantidad: '24' },
    { nombre: 'Cebolla', tipo: 'INGREDIENTE' as const, cantidad: ' 2 kg ' },
    { nombre: 'Perejil', tipo: 'INGREDIENTE' as const, cantidad: '' }
  ];

  it('escribe una línea por cosa, con la cantidad si la hay', () => {
    expect(textoPedido('Bar Pepe', 'Bebidas', lineas)).toBe(
      'Hola, Bebidas. Os pasamos el pedido de Bar Pepe:\n- Coca-Cola: 24 uds.\n- Cebolla: 2 kg\n- Perejil\nGracias.');
    expect(textoPedido('', 'Bebidas', [])).toBe('Hola, Bebidas. Os pasamos el pedido:\nGracias.');
  });

  it('WhatsApp y el correo llevan el mensaje codificado; sin teléfono o correo no hay enlace', () => {
    expect(enlaceWhatsApp('600112233', 'Hola & adiós\n- 2')).toBe('https://wa.me/34600112233?text=Hola%20%26%20adi%C3%B3s%0A-%202');
    expect(enlaceWhatsApp(null, 'Hola')).toBeNull();
    expect(enlaceCorreo('pedidos@bebidas.es', 'Pedido de Bar Pepe', 'Hola\n- 2'))
      .toBe('mailto:pedidos@bebidas.es?subject=Pedido%20de%20Bar%20Pepe&body=Hola%0A-%202');
    expect(enlaceCorreo(' ', 'Pedido', 'Hola')).toBeNull();
  });
});

describe('cantidades', () => {
  it('los productos proponen lo sugerido; los ingredientes, nada', () => {
    expect(cantidadInicial(linea({}))).toBe('8');
    expect(cantidadInicial(linea({ tipo: 'INGREDIENTE', sugerido: null, unidades: null }))).toBe('');
    expect(clave(linea({ tipo: 'INGREDIENTE', id: 3 }))).toBe('INGREDIENTE-3');
  });

  it('al recibir, solo vale un entero de 1 a 1.000', () => {
    expect(leerCantidad(' 24 ')).toBe(24);
    expect(leerCantidad('0')).toBeNull();
    expect(leerCantidad('1001')).toBeNull();
    expect(leerCantidad('2 kg')).toBeNull();
    expect(leerCantidad('')).toBeNull();
  });
});

describe('GestionarProveedoresComponent', () => {
  let listaDeLaCompra: ReturnType<typeof vi.fn>;
  let listar: ReturnType<typeof vi.fn>;
  let crear: ReturnType<typeof vi.fn>;
  let editar: ReturnType<typeof vi.fn>;
  let borrar: ReturnType<typeof vi.fn>;
  let recibir: ReturnType<typeof vi.fn>;
  let flotante: ReturnType<typeof vi.fn>;
  let avisos: Subject<void>;
  let admin: boolean;
  /** Los proveedores que tiene «el servidor»: crear, editar y borrar los cambian. */
  let servidor: Proveedor[];

  const bebidas = proveedor({ id: 1, nombre: 'Bebidas', telefono: '600112233', correo: 'b@b.es', productos: 1 });
  const grupos: GrupoCompra[] = [
    { proveedor: bebidas, lineas: [linea({ id: 1 }), linea({ tipo: 'INGREDIENTE', id: 1, nombre: 'Limón', motivo: 'Agotado', unidades: null, minimo: null, sugerido: null })] },
    { proveedor: null, lineas: [linea({ tipo: 'INGREDIENTE', id: 2, nombre: 'Cebolla', motivo: 'Queda poco', unidades: null, minimo: null, sugerido: null })] }
  ];

  function crearComponente() {
    TestBed.configureTestingModule({
      providers: [
        { provide: ProveedorService, useValue: { listaDeLaCompra, listar, crear, editar, borrar, recibir } },
        { provide: TiempoRealService, useValue: { recargas: () => avisos } },
        { provide: AvisoService, useValue: { flotante } },
        { provide: AuthService, useValue: { hasRole: () => admin } },
        { provide: AjustesService, useValue: { ajustes: signal({ nombre: 'Bar Pepe' } as AjustesLocal) } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: vi.fn() } }
      ]
    });
    const componente = TestBed.runInInjectionContext(() => new GestionarProveedoresComponent());
    componente.ngOnInit();
    return componente;
  }

  beforeEach(() => {
    TestBed.resetTestingModule();
    avisos = new Subject<void>();
    admin = false;
    listaDeLaCompra = vi.fn(() => of(structuredClone(grupos)));
    servidor = [bebidas];
    listar = vi.fn(() => of([...servidor]));
    crear = vi.fn((datos: { nombre: string }) => {
      const nuevo = proveedor({ id: 9, nombre: datos.nombre });
      servidor = [...servidor, nuevo];
      return of(nuevo);
    });
    editar = vi.fn((id: number, datos: { nombre: string }) => {
      const cambiado = proveedor({ id, nombre: datos.nombre });
      servidor = servidor.map(p => p.id === id ? cambiado : p);
      return of(cambiado);
    });
    borrar = vi.fn((id: number) => {
      servidor = servidor.filter(p => p.id !== id);
      return of(undefined);
    });
    recibir = vi.fn(() => of({ cambios: ['Coca-Cola +8', 'Limón disponible'] }));
    flotante = vi.fn();
  });

  it('carga la lista con cada aviso y propone qué pedir, sin pisar lo escrito', () => {
    const c = crearComponente();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(c.grupos).toHaveLength(2);
    expect(c.ediciones['PRODUCTO-1']).toEqual({ incluir: true, cantidad: '8' });
    expect(c.ediciones['INGREDIENTE-1']).toEqual({ incluir: true, cantidad: '' });
    c.ediciones['PRODUCTO-1'].cantidad = '12';
    avisos.next();
    expect(c.ediciones['PRODUCTO-1'].cantidad).toBe('12');
  });

  it('el mensaje lleva solo lo marcado; sin nada marcado no hay enlace', () => {
    const c = crearComponente();
    avisos.next();
    c.ediciones['INGREDIENTE-1'].cantidad = '3 kg';
    expect(c.texto(c.grupos[0])).toBe('Hola, Bebidas. Os pasamos el pedido de Bar Pepe:\n- Coca-Cola: 8 uds.\n- Limón: 3 kg\nGracias.');
    expect(c.whatsApp(c.grupos[0])).toContain('https://wa.me/34600112233?text=');
    expect(c.correo(c.grupos[0])).toContain('mailto:b@b.es?subject=Pedido%20de%20Bar%20Pepe');
    c.ediciones['PRODUCTO-1'].incluir = false;
    c.ediciones['INGREDIENTE-1'].incluir = false;
    expect(c.whatsApp(c.grupos[0])).toBeNull();
    expect(c.correo(c.grupos[0])).toBeNull();
  });

  it('«Recibido» envía las unidades de los productos y los ingredientes marcados', () => {
    const c = crearComponente();
    avisos.next();
    c.recibir(c.grupos[0]);
    expect(recibir).toHaveBeenCalledWith({ proveedorId: 1, productos: [{ id: 1, unidades: 8 }], ingredientes: [1] });
    expect(flotante).toHaveBeenCalledWith('Recibido: Coca-Cola +8, Limón disponible.');
    // Vuelve a pedir la lista
    expect(listaDeLaCompra).toHaveBeenCalledTimes(2);
  });

  it('no recibe un producto sin unidades válidas, ni nada si no hay nada marcado', () => {
    const c = crearComponente();
    avisos.next();
    c.ediciones['PRODUCTO-1'].cantidad = '2,5';
    c.recibir(c.grupos[0]);
    expect(recibir).not.toHaveBeenCalled();
    expect(flotante).toHaveBeenCalledWith(expect.stringContaining('Coca-Cola'), 'error');
    c.ediciones['INGREDIENTE-2'].incluir = false;
    c.recibir(c.grupos[1]);
    expect(recibir).not.toHaveBeenCalled();
    expect(flotante).toHaveBeenLastCalledWith('Marca qué ha llegado.', 'error');
  });

  it('el administrador añade, cambia y borra (con confirmación) proveedores', () => {
    admin = true;
    const c = crearComponente();
    avisos.next();

    c.guardar();
    expect(crear).not.toHaveBeenCalled();
    c.formulario = { nombre: 'Huerta', telefono: '', correo: 'h@h.es', notas: '' };
    c.guardar();
    expect(crear).toHaveBeenCalledWith({ nombre: 'Huerta', telefono: '', correo: 'h@h.es', notas: '' });
    expect(c.proveedores.map(p => p.nombre)).toEqual(['Bebidas', 'Huerta']);
    expect(c.formulario.nombre).toBe('');

    c.editar(bebidas);
    expect(c.formulario).toEqual({ nombre: 'Bebidas', telefono: '600112233', correo: 'b@b.es', notas: '' });
    c.formulario.nombre = 'Bebidas del Sur';
    c.guardar();
    expect(editar).toHaveBeenCalledWith(1, expect.objectContaining({ nombre: 'Bebidas del Sur' }));
    expect(c.editando).toBeNull();

    c.borrar(c.proveedores[0]);
    expect(borrar).not.toHaveBeenCalled();
    expect(c.confirmandoBorrar).toBe(1);
    c.borrar(c.proveedores[0]);
    expect(borrar).toHaveBeenCalledWith(1);
    expect(c.proveedores.some(p => p.id === 1)).toBe(false);
  });

  it('cuenta lo que se le pide a cada proveedor', () => {
    const c = crearComponente();
    expect(c.asignados(proveedor({ ingredientes: 3, productos: 1 }))).toBe('3 ingredientes y 1 producto');
    expect(c.asignados(proveedor({}))).toBe('Nada asignado');
  });

  it('enseña el motivo del servidor (función apagada)', () => {
    listaDeLaCompra = vi.fn(() => throwError(() => ({ status: 409, error: { message: 'Los ingredientes y proveedores están desactivados.' } })));
    const c = crearComponente();
    avisos.next();
    expect(c.cargando).toBe(false);
    expect(flotante).toHaveBeenCalledWith('Los ingredientes y proveedores están desactivados.', 'error');
  });
});
