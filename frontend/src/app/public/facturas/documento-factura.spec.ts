import type { AjustesLocal } from '../../services/ajustes.service';
import { documentoFactura, euros, fechaFactura, fechaHoraFactura, tituloFactura } from './documento-factura';
import type { Factura } from './factura.service';

describe('factura en PDF', () => {
  const factura = (cambios: Partial<Factura> = {}): Factura => ({
    id: 1, tipoFactura: 'F2', numSerie: 'T2026-000001', fechaExpedicion: '2026-12-15',
    fechaHora: '2026-12-15T21:30:05+01:00', nombreEmisor: 'Bar Pepe SL', nifEmisor: 'B12345674',
    lineas: [{ cantidad: 2, descripcion: 'Croquetas', importe: 5 }], baseImponible: 4.55, tipoIva: 10, cuotaIva: 0.45,
    total: 5, pedidoId: 7, rectificada: null, rectificadaFecha: null, anulada: false,
    qr: 'https://prewww2.aeat.es/wlpl/TIKE-CONT/ValidarQR?nif=B12345674', leyenda: 'VERI*FACTU', huella: 'ABC', ...cambios
  });
  const ajustes = { nombre: 'Bar Pepe', direccion: 'Calle Mayor 1' } as AjustesLocal;
  const textos = (documento: any): string[] => JSON.stringify(documento).match(/"text":"[^"]*"/g)!.map(t => t.slice(8, -1));

  it('fechas y euros como en España, con la hora de Madrid del registro', () => {
    expect(fechaHoraFactura('2026-12-15T21:30:05+01:00')).toBe('15/12/2026 21:30');
    expect(fechaFactura('2026-01-02')).toBe('02/01/2026');
    expect(euros(4.5)).toBe('4,50 €');
    expect(euros(-5)).toBe('-5,00 €');
  });

  it('lleva el emisor con su NIF, el número, el desglose del IVA, el QR y la leyenda VERI*FACTU', () => {
    const documento: any = documentoFactura(factura(), '<svg>QR</svg>', ajustes);
    const lineas = textos(documento);
    expect(lineas).toEqual(expect.arrayContaining(['BAR PEPE', 'Bar Pepe SL', 'NIF: B12345674', 'FACTURA SIMPLIFICADA',
      'Nº: T2026-000001', 'Fecha: 15/12/2026 21:30', 'Pedido: BH-000007', '2x Croquetas',
      'Base imponible (IVA 10 %)', '4,55 €', 'IVA 10 %', '0,45 €', '5,00 €', 'QR tributario:', 'VERI*FACTU']));
    const qr = documento.content.find((parte: any) => parte.svg);
    expect(qr).toEqual(expect.objectContaining({ svg: '<svg>QR</svg>', width: 99, height: 99 }));
    expect(documento.content.some((parte: any) => parte.image)).toBe(false);
  });

  it('una rectificativa dice qué factura corrige, y una anulada lo dice', () => {
    expect(tituloFactura(factura({ tipoFactura: 'R5', rectificada: 'T2026-000001', rectificadaFecha: '2026-12-15' })))
      .toEqual(['FACTURA RECTIFICATIVA', 'Rectifica la factura T2026-000001 del 15/12/2026']);
    expect(tituloFactura(factura({ anulada: true }))).toEqual(['FACTURA SIMPLIFICADA', 'ANULADA']);
  });

  it('sin QR (si no se pudo dibujar) no sale la leyenda suelta', () => {
    const lineas = textos(documentoFactura(factura(), null, null));
    expect(lineas).not.toContain('VERI*FACTU');
    expect(lineas).not.toContain('BAR PEPE');
  });
});
