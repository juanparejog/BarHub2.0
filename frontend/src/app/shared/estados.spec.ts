import {
  ESTADOS_MESA, ESTADOS_PAGO, ESTADOS_PEDIDO, TIPOS_PEDIDO,
  claseEstado, claseEstadoPago, nombreEstado, nombreEstadoPago, tipoDePedido
} from './estados';

/** Estados de pedidos y mesas: los mismos valores que los enums del servidor. */
describe('estados', () => {
  it('tiene los valores de los enums del servidor, en mayúsculas', () => {
    expect(ESTADOS_PEDIDO).toEqual(['PENDIENTE', 'PREPARADO', 'DE_CAMINO', 'LISTO_PARA_RECOGER', 'SERVIDO']);
    expect(ESTADOS_PAGO).toEqual(['PENDIENTE', 'COMPLETADO', 'RECHAZADO']);
    expect(TIPOS_PEDIDO).toEqual(['MESA', 'RECOGER', 'DOMICILIO']);
    expect(ESTADOS_MESA).toEqual(['DISPONIBLE', 'OCUPADA', 'RESERVADA']);
  });

  it('cada estado y cada tipo tiene nombre y distintivo propios', () => {
    for (const valor of [...ESTADOS_PEDIDO, ...TIPOS_PEDIDO, ...ESTADOS_MESA]) {
      expect(nombreEstado(valor)).not.toBe(valor);
    }
    for (const valor of [...ESTADOS_PEDIDO, ...ESTADOS_MESA]) {
      expect(claseEstado(valor)).not.toContain('secondary');
    }
    for (const valor of ESTADOS_PAGO) {
      expect(nombreEstadoPago(valor)).not.toBe(valor);
      expect(claseEstadoPago(valor)).not.toContain('secondary');
    }
    expect(nombreEstado('LISTO_PARA_RECOGER')).toBe('Listo para recoger');
    expect(nombreEstadoPago('PENDIENTE')).toBe('Sin cobrar');
  });

  it('acepta minúsculas y deja como llega lo que no conoce, con un distintivo gris', () => {
    expect(nombreEstado('servido')).toBe('Servido');
    expect(nombreEstado('COMPLETADO')).toBe('COMPLETADO');
    expect(nombreEstado(null)).toBe('');
    expect(claseEstado('cancelado')).toContain('secondary');
    expect(claseEstadoPago(undefined)).toContain('secondary');
  });

  it('el tipo de pedido sale en mayúsculas y, si falta o no se conoce, es en mesa', () => {
    expect(tipoDePedido('domicilio')).toBe('DOMICILIO');
    expect(tipoDePedido(' Recoger ')).toBe('RECOGER');
    expect(tipoDePedido(undefined)).toBe('MESA');
    expect(tipoDePedido('Mesa Local')).toBe('MESA');
  });
});
