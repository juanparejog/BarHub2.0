import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { DisponibilidadService, type EstadoPedidos } from '../../services/disponibilidad.service';
import { AvisoService } from '../avisos/aviso.service';
import { RitmoPedidosComponent, cuandoEs, estadoParaElPersonal } from './ritmo-pedidos.component';

function estado(cambios: Partial<EstadoPedidos> = {}): EstadoPedidos {
  return {
    tipo: 'RECOGER', admite: true, abierto: true, cerrado: null, motivoPausa: null, pausaHasta: null,
    abre: null, minutos: 20, minutosBase: 20, minutosExtra: 0, ...cambios
  };
}

/** «Pedidos ahora» para el personal: pausar, reanudar y sumar minutos cuando hay jaleo. */
describe('RitmoPedidosComponent', () => {
  const estados = vi.fn();
  const pausar = vi.fn();
  const reanudar = vi.fn();
  const minutosExtra = vi.fn();
  const flotante = vi.fn();
  // Lunes 14 de diciembre de 2026, a mediodía
  const ahora = new Date(2026, 11, 14, 12, 0);

  function crear() {
    TestBed.configureTestingModule({
      imports: [RitmoPedidosComponent],
      providers: [
        { provide: DisponibilidadService, useValue: { estados, pausar, reanudar, minutosExtra } },
        { provide: AvisoService, useValue: { flotante } }
      ]
    });
    const fixture = TestBed.createComponent(RitmoPedidosComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => [estados, pausar, reanudar, minutosExtra, flotante].forEach(f => f.mockReset()));

  it('enseña solo las formas de pedir que acepta el local, con su estado', () => {
    estados.mockReturnValue(of([
      estado({ tipo: 'MESA', minutosBase: 0, minutos: null }),
      estado(),
      estado({ tipo: 'DOMICILIO', admite: false, abierto: false, cerrado: 'DESACTIVADO' })
    ]));
    const fixture = crear();
    const texto = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(fixture.componentInstance.estados().map(e => e.tipo)).toEqual(['MESA', 'RECOGER']);
    expect(texto).toContain('Para recoger');
    expect(texto).not.toContain('A domicilio');
    expect(texto).toContain('Tiempo estimado: 20 min');
  });

  it('pausa con motivo y hora, y lo avisa', () => {
    estados.mockReturnValue(of([estado()]));
    pausar.mockReturnValue(of(estado({ abierto: false, cerrado: 'PAUSA', motivoPausa: 'Cocina llena' })));
    const componente = crear().componentInstance;

    componente.abrirPausa(estado());
    componente.pausa()!.motivo = ' Cocina llena ';
    componente.pausa()!.hasta = '21:30';
    componente.confirmarPausa();

    expect(pausar).toHaveBeenCalledWith('RECOGER', 'Cocina llena', '21:30');
    expect(componente.estados()[0].cerrado).toBe('PAUSA');
    expect(componente.pausa()).toBeNull();
    expect(flotante).toHaveBeenCalled();
  });

  it('suma y quita minutos de diez en diez, sin bajar de 0 ni pasar de 120', () => {
    estados.mockReturnValue(of([estado()]));
    minutosExtra.mockReturnValue(of(estado({ minutos: 30, minutosExtra: 10 })));
    const componente = crear().componentInstance;

    componente.sumar(estado(), 10);
    expect(minutosExtra).toHaveBeenCalledWith('RECOGER', 10);

    componente.sumar(estado(), -10);
    componente.sumar(estado({ minutosExtra: 120 }), 10);
    expect(minutosExtra).toHaveBeenCalledTimes(1);
  });

  it('si el servidor no lo acepta, dice por qué', () => {
    estados.mockReturnValue(of([estado({ abierto: false, cerrado: 'PAUSA' })]));
    reanudar.mockReturnValue(throwError(() => ({ error: { message: 'No se pudo.' } })));
    const componente = crear().componentInstance;

    componente.reanudar(estado());

    expect(flotante).toHaveBeenCalledWith('No se pudo.', 'error');
    expect(componente.ocupado()).toBeNull();
  });

  it('describe el estado para el personal', () => {
    expect(estadoParaElPersonal(estado(), ahora)).toBe('Abierto');
    expect(estadoParaElPersonal(estado({ abierto: false, cerrado: 'PAUSA' }), ahora)).toBe('En pausa hasta que la reanudéis');
    expect(estadoParaElPersonal(estado({ abierto: false, cerrado: 'PAUSA', pausaHasta: '2026-12-14T21:30:00' }), ahora))
      .toBe('En pausa hasta hoy a las 21:30');
    expect(estadoParaElPersonal(estado({ abierto: false, cerrado: 'HORARIO', abre: '2026-12-15T13:00:00' }), ahora))
      .toBe('Fuera de horario: abre mañana a las 13:00');
    expect(cuandoEs('2026-12-17T13:00:00', ahora)).toBe('el jueves a las 13:00');
  });
});
