import type { AjustesLocal } from '../../services/ajustes.service';
import { cabeceraTicket, numeroTicket, pieTicket, tituloTicket } from './ticket';

describe('ticket con los datos del local', () => {
  const ajustes = (cambios: Partial<AjustesLocal> = {}) => ({
    nombre: 'Bar Pepe', direccion: 'Calle Mayor 1, 06001 Badajoz', titular: 'Pepe Pérez', nif: '12345678Z',
    telefono: '924 000 000', cajaActiva: true, ...cambios
  }) as AjustesLocal;

  it('la cabecera lleva el nombre, el titular, el NIF y la dirección del local', () => {
    expect(cabeceraTicket(ajustes())).toEqual(['BAR PEPE', 'Pepe Pérez', 'NIF: 12345678Z', 'Calle Mayor 1, 06001 Badajoz']);
    expect(cabeceraTicket(ajustes({ titular: null, nif: null }))).toEqual(['BAR PEPE', 'Calle Mayor 1, 06001 Badajoz']);
  });

  it('sin ajustes no se inventa los datos de ningún local', () => {
    expect(cabeceraTicket(null)).toEqual(['PEDIDO']);
    expect(pieTicket(null)).toEqual([]);
  });

  it('con la caja de BarHub es un ticket simplificado; si cobra con su TPV, solo un resumen', () => {
    expect(tituloTicket(ajustes())).toEqual(['TICKET SIMPLIFICADO']);
    expect(tituloTicket(ajustes({ cajaActiva: false }))).toEqual(['RESUMEN DEL PEDIDO', 'No válido como factura']);
  });

  it('con las facturas VERI*FACTU, el ticket del pedido es un resumen: la factura sale al cobrar', () => {
    expect(tituloTicket(ajustes({ facturas: true }))).toEqual(['RESUMEN DEL PEDIDO', 'La factura se entrega al pagar']);
  });

  it('al pie, el teléfono del local si lo tiene', () => {
    expect(pieTicket(ajustes())).toEqual(['Tel. 924 000 000']);
    expect(pieTicket(ajustes({ telefono: null }))).toEqual([]);
  });

  it('el número del pedido es el mismo en el ticket y en la comanda', () => {
    expect(numeroTicket(123)).toBe('BH-000123');
    expect(numeroTicket('7')).toBe('BH-000007');
  });
});
