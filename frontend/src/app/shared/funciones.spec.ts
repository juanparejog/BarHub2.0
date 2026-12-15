import { TestBed } from '@angular/core/testing';
import { type ActivatedRouteSnapshot, Router, type RouterStateSnapshot, UrlTree } from '@angular/router';
import { Observable, firstValueFrom, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AjustesService } from '../services/ajustes.service';
import { AvisoService } from './avisos/aviso.service';
import { IdiomaService } from './i18n/idioma.service';
import { funcionActiva, funcionGuard } from './funciones';

describe('funciones del local', () => {
  const flotante = vi.fn();

  function abrir(ajustes: Observable<unknown>, funcion?: string) {
    TestBed.configureTestingModule({
      providers: [
        { provide: AjustesService, useValue: { obtener: () => ajustes } },
        { provide: AvisoService, useValue: { flotante } },
        { provide: IdiomaService, useValue: { t: (clave: string) => clave } }
      ]
    });
    const ruta = { data: funcion ? { funcion } : {} } as unknown as ActivatedRouteSnapshot;
    return TestBed.runInInjectionContext(() => funcionGuard(ruta, {} as RouterStateSnapshot));
  }

  beforeEach(() => {
    flotante.mockReset();
    TestBed.resetTestingModule();
  });

  it('una función está activa salvo que los ajustes la apaguen', () => {
    expect(funcionActiva(null, 'cajaActiva')).toBe(true);
    expect(funcionActiva({ cajaActiva: true } as any, 'cajaActiva')).toBe(true);
    expect(funcionActiva({ cajaActiva: false } as any, 'cajaActiva')).toBe(false);
    expect(funcionActiva({} as any, 'cuentaPorComensal')).toBe(true);
  });

  it('el stock empieza apagado: solo está si los ajustes lo encienden', () => {
    expect(funcionActiva(null, 'stockProductos')).toBe(false);
    expect(funcionActiva({} as any, 'stockProductos')).toBe(false);
    expect(funcionActiva({ stockProductos: false } as any, 'stockProductos')).toBe(false);
    expect(funcionActiva({ stockProductos: true } as any, 'stockProductos')).toBe(true);
  });

  it('los ingredientes empiezan apagados y sin el stock no cuentan', () => {
    expect(funcionActiva(null, 'ingredientesProveedores')).toBe(false);
    expect(funcionActiva({ stockProductos: true } as any, 'ingredientesProveedores')).toBe(false);
    expect(funcionActiva({ ingredientesProveedores: true } as any, 'ingredientesProveedores')).toBe(false);
    expect(funcionActiva({ stockProductos: true, ingredientesProveedores: true } as any, 'ingredientesProveedores')).toBe(true);
  });

  it('el mapa de mesas empieza apagado: solo está si los ajustes lo encienden', () => {
    expect(funcionActiva(null, 'mapaMesas')).toBe(false);
    expect(funcionActiva({} as any, 'mapaMesas')).toBe(false);
    expect(funcionActiva({ mapaMesas: true } as any, 'mapaMesas')).toBe(true);
  });

  it('las facturas empiezan apagadas y sin la caja de BarHub no cuentan', () => {
    expect(funcionActiva(null, 'facturas')).toBe(false);
    expect(funcionActiva({ facturas: true } as any, 'facturas')).toBe(true);
    expect(funcionActiva({ facturas: true, cajaActiva: false } as any, 'facturas')).toBe(false);
  });

  it('con el stock apagado la pantalla de stock no abre', async () => {
    const resultado = abrir(of({ cajaActiva: true }), 'stockProductos') as Observable<unknown>;
    expect(await firstValueFrom(resultado)).toBeInstanceOf(UrlTree);
  });

  it('con la función activa abre la ruta', async () => {
    const resultado = abrir(of({ pantallaCocina: true }), 'pantallaCocina') as Observable<unknown>;
    expect(await firstValueFrom(resultado)).toBe(true);
    expect(flotante).not.toHaveBeenCalled();
  });

  it('con la función apagada vuelve al inicio y lo avisa', async () => {
    const resultado = abrir(of({ cajaActiva: false }), 'cajaActiva') as Observable<unknown>;
    const destino = await firstValueFrom(resultado);
    expect(destino).toBeInstanceOf(UrlTree);
    expect(TestBed.inject(Router).serializeUrl(destino as UrlTree)).toBe('/home');
    expect(flotante).toHaveBeenCalledWith('funcion.desactivada', 'info');
  });

  it('sin función en la ruta deja pasar', () => {
    expect(abrir(of({}))).toBe(true);
  });

  it('sin poder leer los ajustes deja pasar: la pantalla y el servidor responden', async () => {
    const resultado = abrir(throwError(() => new Error('sin red')), 'cajaActiva') as Observable<unknown>;
    expect(await firstValueFrom(resultado)).toBe(true);
  });
});
