import { condicionesDomicilio, motivoDomicilio, textoMotivoDomicilio } from './reglas-domicilio';

/** Condiciones del local para pedir a domicilio: las mismas cuentas que el servidor, en céntimos. */
describe('reglas de los pedidos a domicilio', () => {
  const tapa = (precio: number, cantidad: number) => ({ cantidad, producto: { precio, tipoProducto: 'TAPA' } });
  const bebida = (precio: number, cantidad: number) => ({ cantidad, producto: { precio, tipoProducto: 'BEBIDA' } });
  const idiomas = {
    t: (clave: string, datos?: Record<string, string | number>) => (datos ? `${clave} ${JSON.stringify(datos)}` : clave),
    precio: (valor: number) => `${valor.toFixed(2)} €`
  };
  const local = { domicilioMinimo: 10, domicilioExigeComida: true };

  it('pide el mínimo, sin errores de redondeo, y dice cuánto falta', () => {
    expect(motivoDomicilio(local, [tapa(3.3, 3)])).toEqual({ motivo: 'minimo', minimo: 10, falta: 0.1 });
    // 0,1 + 0,2 no da 0,3 exacto con decimales: en céntimos, sí
    expect(motivoDomicilio({ domicilioMinimo: 0.3 }, [tapa(0.1, 1), tapa(0.2, 1)])).toBeNull();
    expect(motivoDomicilio(local, [tapa(2.5, 4)])).toBeNull();
  });

  it('a domicilio, si el local lo pide, no solo bebidas; un producto sin tipo cuenta como comida', () => {
    expect(motivoDomicilio(local, [bebida(2.5, 6)])).toEqual({ motivo: 'soloBebidas' });
    expect(motivoDomicilio(local, [bebida(2.5, 6), tapa(1, 1)])).toBeNull();
    expect(motivoDomicilio(local, [{ cantidad: 6, producto: { precio: 2.5 } }])).toBeNull();
    expect(motivoDomicilio({ domicilioMinimo: null, domicilioExigeComida: false }, [bebida(1, 1)])).toBeNull();
  });

  it('sin ajustes o sin productos no avisa de nada (el servidor lo comprueba igual)', () => {
    expect(motivoDomicilio(null, [bebida(1, 1)])).toBeNull();
    expect(motivoDomicilio(local, [])).toBeNull();
  });

  it('lo cuenta en el idioma elegido, con los precios en su formato', () => {
    expect(textoMotivoDomicilio({ motivo: 'minimo', minimo: 10, falta: 1.5 }, idiomas))
      .toBe('domicilio.minimo {"minimo":"10.00 €","falta":"1.50 €"}');
    expect(textoMotivoDomicilio({ motivo: 'soloBebidas' }, idiomas)).toBe('domicilio.soloBebidas');
    expect(textoMotivoDomicilio(null, idiomas)).toBeNull();
    expect(condicionesDomicilio(local, idiomas)).toEqual(['carta.domicilio.minimo {"minimo":"10.00 €"}', 'carta.domicilio.conComida']);
    expect(condicionesDomicilio({ domicilioMinimo: null, domicilioExigeComida: false }, idiomas)).toEqual([]);
  });
});
