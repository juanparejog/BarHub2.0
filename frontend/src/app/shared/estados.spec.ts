import {
  ESTADOS_MESA, ESTADOS_PAGO, ESTADOS_PEDIDO, TIPOS_PEDIDO,
  ICONO_TIPO, claseColorEstado, claseEstado, claseEstadoPago, claseTipo, colorDeTipo, nombreEstado,
  nombreEstadoPago, tipoDePedido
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

  it('cada tipo de pedido tiene su clase de color y su icono, y lo desconocido es en mesa', () => {
    expect(claseTipo('MESA')).toBe('tipo-mesa');
    expect(claseTipo('recoger')).toBe('tipo-recoger');
    expect(claseTipo('DOMICILIO')).toBe('tipo-domicilio');
    expect(claseTipo(null)).toBe('tipo-mesa');
    expect(new Set(TIPOS_PEDIDO.map(tipo => ICONO_TIPO[tipo])).size).toBe(TIPOS_PEDIDO.length);
  });

  it('los estados del pedido usan su propia paleta, distinta de la del tipo', () => {
    expect(claseEstado('SERVIDO')).toBe('distintivo-estado estado-pedido-servido');
    expect(claseEstado('de_camino')).toContain('estado-pedido-de_camino');
    expect(claseColorEstado('listo_para_recoger')).toBe('estado-pedido-listo_para_recoger');
    expect(claseColorEstado('CANCELADO')).toBe('');
    for (const estado of ESTADOS_PEDIDO) {
      expect(claseEstado(estado)).not.toMatch(/primary|tipo-/);
    }
  });

  it('sin la hoja de estilos, el color de cada tipo es el de reserva, el mismo que en styles.css', () => {
    expect(colorDeTipo('MESA')).toBe('#2563eb');
    expect(colorDeTipo('RECOGER')).toBe('#ea580c');
    expect(colorDeTipo('DOMICILIO')).toBe('#9333ea');
  });
});
