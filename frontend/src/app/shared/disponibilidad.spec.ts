import type { EstadoPedidos } from '../services/disponibilidad.service';
import { cuando, enZonaDeReparto, porTipo, textoCierre } from './disponibilidad';

/** Por qué no se puede pedir ahora, como lo lee el cliente en la carta. */
describe('disponibilidad de los pedidos', () => {
  const idiomas = {
    t: (clave: string, datos?: Record<string, string | number>) => (datos ? `${clave} ${JSON.stringify(datos)}` : clave),
    fecha: (valor: string | number | Date, opciones: Intl.DateTimeFormatOptions) =>
      new Intl.DateTimeFormat('es-ES', opciones).format(new Date(valor))
  };
  // Lunes 14 de diciembre de 2026, a mediodía
  const ahora = new Date(2026, 11, 14, 12, 0);

  function estado(cambios: Partial<EstadoPedidos> = {}): EstadoPedidos {
    return {
      tipo: 'DOMICILIO', admite: true, abierto: true, cerrado: null, motivoPausa: null, pausaHasta: null,
      abre: null, minutos: 40, minutosBase: 40, minutosExtra: 0, ...cambios
    };
  }

  it('dice cuándo: hoy, mañana o el día de la semana', () => {
    expect(cuando('2026-12-14T21:30:00', idiomas, ahora)).toBe('cierre.hoy {"hora":"21:30"}');
    expect(cuando('2026-12-15T13:00:00', idiomas, ahora)).toBe('cierre.manana {"hora":"13:00"}');
    expect(cuando('2026-12-17T13:00:00', idiomas, ahora)).toBe('cierre.dia {"dia":"jueves","hora":"13:00"}');
  });

  it('en pausa, con su motivo y su hora de vuelta', () => {
    const texto = textoCierre(estado({
      abierto: false, cerrado: 'PAUSA', motivoPausa: 'Sin repartidor', pausaHasta: '2026-12-14T21:30:00', abre: '2026-12-14T21:30:00'
    }), idiomas, ahora);

    expect(texto).toBe('cierre.pausa {"tipo":"cierre.tipo.domicilio"} cierre.motivo {"motivo":"Sin repartidor"} '
      + 'cierre.vuelve {"cuando":"cierre.hoy {\\"hora\\":\\"21:30\\"}"}');
  });

  it('fuera de horario, sin motivo; abierta o desactivada, nada', () => {
    expect(textoCierre(estado({ abierto: false, cerrado: 'HORARIO' }), idiomas, ahora))
      .toBe('cierre.horario {"tipo":"cierre.tipo.domicilio"}');
    expect(textoCierre(estado(), idiomas, ahora)).toBeNull();
    expect(textoCierre(estado({ admite: false, abierto: false, cerrado: 'DESACTIVADO' }), idiomas, ahora)).toBeNull();
    expect(textoCierre(null, idiomas, ahora)).toBeNull();
  });

  it('agrupa los estados por forma de pedir', () => {
    expect(porTipo([estado(), estado({ tipo: 'MESA' })]).MESA?.tipo).toBe('MESA');
  });

  it('el código postal: cinco cifras y de la zona, si el local tiene zona', () => {
    expect(enZonaDeReparto('0600', ['06001'])).toBeNull();
    expect(enZonaDeReparto(' 06001 ', ['06001'])).toBe(true);
    expect(enZonaDeReparto('28001', ['06001'])).toBe(false);
    expect(enZonaDeReparto('28001', [])).toBe(true);
  });
});
