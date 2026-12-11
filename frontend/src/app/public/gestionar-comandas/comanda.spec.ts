import {
  cobroComanda, etiquetaComanda, telefonoComanda, tipoComanda, totalComanda, ubicacionComanda
} from './comanda';

/** Datos de la comanda (pantalla e impresa) a partir del pedido tal y como llega del servidor. */
describe('comanda', () => {
  const domicilio = {
    id: 9, tipo_pedido: 'DOMICILIO', direccion_envio: 'Calle Mayor 1, 2º B', telefono_contacto: '600111222',
    estado_pago: 'PENDIENTE', metodo_pago: 'EFECTIVO', precio_total: 12.5
  };

  it('la modalidad y la ubicación salen del tipo de pedido, con la dirección real del cliente', () => {
    expect(tipoComanda(domicilio)).toBe('DOMICILIO');
    expect(etiquetaComanda(domicilio)).toBe('A Domicilio');
    expect(ubicacionComanda(domicilio)).toBe('Calle Mayor 1, 2º B');
    expect(ubicacionComanda({ ...domicilio, direccion_envio: '  ' })).toBe('Entrega a domicilio');

    expect(etiquetaComanda({ tipoPedido: 'RECOGER' })).toBe('Recoger en Tienda');
    expect(ubicacionComanda({ tipoPedido: 'RECOGER' })).toBe('Para recoger en tienda');

    expect(etiquetaComanda({ tipoPedido: 'MESA', mesaId: 4 })).toBe('Mesa 4');
    expect(ubicacionComanda({ tipo_pedido: 'MESA', id_mesa: 4 })).toBe('Consumo en Mesa 4');
    expect(ubicacionComanda({ tipo_pedido: 'MESA', id_mesa: 4, comensal: ' Juan ' })).toBe('Consumo en Mesa 4 · Juan');
  });

  it('el teléfono del cliente solo en los pedidos para llevar o recoger', () => {
    expect(telefonoComanda(domicilio)).toBe('600111222');
    expect(telefonoComanda({ tipoPedido: 'RECOGER', telefonoContacto: '600333444' })).toBe('600333444');
    expect(telefonoComanda({ tipoPedido: 'MESA', mesaId: 4, telefono_contacto: '600111222' })).toBeNull();
    expect(telefonoComanda({ tipoPedido: 'RECOGER' })).toBeNull();
  });

  it('dice si está cobrado y cómo, o que falta cobrarlo', () => {
    expect(cobroComanda(domicilio)).toEqual({ cobrado: false, texto: 'Sin cobrar: paga en efectivo' });
    expect(cobroComanda({ ...domicilio, estado_pago: 'COMPLETADO' })).toEqual({ cobrado: true, texto: 'Cobrado en efectivo' });
    expect(cobroComanda({ estadoPago: 'COMPLETADO', metodoPago: 'tarjeta' })).toEqual({ cobrado: true, texto: 'Cobrado con tarjeta' });
    expect(cobroComanda({})).toEqual({ cobrado: false, texto: 'Sin cobrar' });
    // En la mesa se cobra al final, con la cuenta
    expect(cobroComanda({ tipo_pedido: 'MESA', metodo_pago: 'EFECTIVO', estado_pago: 'PENDIENTE' }))
      .toEqual({ cobrado: false, texto: 'A la cuenta de la mesa' });
  });

  it('el total, con el formato del euro en España', () => {
    expect(totalComanda(domicilio).replace(/\s/g, ' ')).toBe('12,50 €');
    expect(totalComanda({ precioTotal: 3 }).replace(/\s/g, ' ')).toBe('3,00 €');
  });
});
