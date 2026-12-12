import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { PedidoService } from '../../../admin/pages/pedidos/services/pedido';
import { TiempoRealService } from '../../../services/tiempo-real.service';
import { AjustesService } from '../../../services/ajustes.service';
import { AvisoService } from '../../../shared/avisos/aviso.service';
import { PedidosEnSalaComponent } from './pedidos-en-sala.component';

/** Sin pantalla de cocina, la sala avanza y cancela los pedidos. */
describe('PedidosEnSalaComponent', () => {
  const pedidos = [
    { id: 2, tipo_pedido: 'RECOGER', estado: 'PENDIENTE', fecha: '2026-12-11T21:05:00', detalles: [] },
    { id: 1, tipo_pedido: 'MESA', id_mesa: 3, comensal: 'Juan', estado: 'PREPARADO', fecha: '2026-12-11T21:00:00', detalles: [] },
    { id: 3, tipo_pedido: 'DOMICILIO', estado: 'SERVIDO', fecha: '2026-12-11T20:00:00', detalles: [] },
    { id: 4, tipo_pedido: 'MESA', estado: 'CANCELADO', fecha: '2026-12-11T20:30:00', detalles: [] }
  ];
  let get: ReturnType<typeof vi.fn>;
  let put: ReturnType<typeof vi.fn>;
  let cancelar: ReturnType<typeof vi.fn>;
  let flotante: ReturnType<typeof vi.fn>;
  let error: ReturnType<typeof vi.fn>;
  let avisos: Subject<void>;

  function crear(pantallaCocina: boolean) {
    TestBed.configureTestingModule({
      providers: [
        { provide: PedidoService, useValue: { get, put, cancelar } },
        { provide: TiempoRealService, useValue: { recargas: () => avisos } },
        { provide: AjustesService, useValue: { obtener: () => of({ pantallaCocina }) } },
        { provide: AvisoService, useValue: { flotante, error } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: vi.fn() } }
      ]
    });
    const componente = TestBed.runInInjectionContext(() => new PedidosEnSalaComponent());
    componente.ngOnInit();
    return componente;
  }

  beforeEach(() => {
    TestBed.resetTestingModule();
    get = vi.fn(() => of(pedidos.map(p => ({ ...p }))));
    put = vi.fn(() => of({}));
    cancelar = vi.fn(() => of({ pedido: {}, aviso: null }));
    flotante = vi.fn();
    error = vi.fn();
    avisos = new Subject<void>();
  });

  it('con pantalla de cocina no enseña nada ni pide pedidos', () => {
    const componente = crear(true);
    avisos.next();
    expect(componente.visible).toBe(false);
    expect(get).not.toHaveBeenCalled();
  });

  it('sin pantalla de cocina enseña los pedidos en curso, del más antiguo al más nuevo, y se recarga con los avisos', () => {
    const componente = crear(false);
    avisos.next();
    expect(componente.visible).toBe(true);
    expect(componente.pedidos.map(p => p.id)).toEqual([1, 2]);
    avisos.next();
    expect(get).toHaveBeenCalledTimes(2);
    componente.ngOnDestroy();
    avisos.next();
    expect(get).toHaveBeenCalledTimes(2);
  });

  it('ofrece los pasos que quedan por delante de cada tipo', () => {
    const componente = crear(false);
    expect(componente.siguientes({ tipo_pedido: 'MESA', estado: 'PENDIENTE' })).toEqual(['PREPARADO', 'SERVIDO']);
    expect(componente.siguientes({ tipo_pedido: 'RECOGER', estado: 'PENDIENTE' })).toEqual(['LISTO_PARA_RECOGER', 'SERVIDO']);
    expect(componente.siguientes({ tipo_pedido: 'DOMICILIO', estado: 'DE_CAMINO' })).toEqual(['SERVIDO']);
  });

  it('servido, el pedido sale de la lista; si el servidor no deja, enseña su motivo', () => {
    const componente = crear(false);
    avisos.next();
    const mesa = componente.pedidos[0];

    componente.avanzar(mesa, 'SERVIDO');
    expect(put).toHaveBeenCalledWith({ id: 1, estado: 'SERVIDO' });
    expect(componente.pedidos.map(p => p.id)).toEqual([2]);

    put.mockReturnValueOnce(throwError(() => ({ error: { message: 'No se puede volver dos pasos atrás.' } })));
    componente.avanzar(componente.pedidos[0], 'LISTO_PARA_RECOGER');
    expect(flotante).toHaveBeenLastCalledWith('No se puede volver dos pasos atrás.', 'error');
    expect(componente.guardando).toBeNull();
  });

  it('cancela con motivo; si hay dinero que devolver, lo deja a la vista', () => {
    cancelar.mockReturnValueOnce(of({ pedido: {}, aviso: 'Devuelve 5,00 € en efectivo al cliente.' }));
    const componente = crear(false);
    avisos.next();
    const pedido = componente.pedidos[1];

    componente.abrirCancelacion(pedido);
    componente.confirmarCancelacion(pedido);
    expect(cancelar).not.toHaveBeenCalled();

    componente.cancelacionDe(pedido)!.motivo = 'AGOTADO';
    componente.confirmarCancelacion(pedido);
    expect(cancelar).toHaveBeenCalledWith(2, 'AGOTADO', null);
    expect(error).toHaveBeenCalledWith({ titulo: 'Pedido #2 cancelado', mensaje: 'Devuelve 5,00 € en efectivo al cliente.' });
    expect(componente.pedidos.map(p => p.id)).toEqual([1]);
  });
});
