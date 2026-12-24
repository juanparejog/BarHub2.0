import type { AjustesLocal } from '../../services/ajustes.service';
import { numeroTicket } from '../confirmar-pedido/ticket';
import type { Factura } from './factura.service';

const RAYA = '---------------------------------------------------';
/** El QR de la factura mide entre 30 y 40 mm: 35 mm son unos 99 puntos. */
export const LADO_QR = 99;

/** 12.5 → «12,50 €», como en el resto del ticket. */
export function euros(importe: number): string {
  return `${importe.toFixed(2).replace('.', ',')} €`;
}

/** «2026-12-15T21:30:05+01:00» → «15/12/2026 21:30», la hora de Madrid con la que se registró. */
export function fechaHoraFactura(fechaHora: string): string {
  const [fecha, hora] = fechaHora.split('T');
  const [anio, mes, dia] = fecha.split('-');
  return `${dia}/${mes}/${anio} ${hora.substring(0, 5)}`;
}

/** «2026-12-15» → «15/12/2026». */
export function fechaFactura(fecha: string): string {
  const [anio, mes, dia] = fecha.split('-');
  return `${dia}/${mes}/${anio}`;
}

/** Título de la factura: simplificada o rectificativa, y si se anuló. */
export function tituloFactura(factura: Factura): string[] {
  const titulo = [factura.tipoFactura === 'R5' ? 'FACTURA RECTIFICATIVA' : 'FACTURA SIMPLIFICADA'];
  if (factura.rectificada && factura.rectificadaFecha) {
    titulo.push(`Rectifica la factura ${factura.rectificada} del ${fechaFactura(factura.rectificadaFecha)}`);
  }
  if (factura.anulada) {
    titulo.push('ANULADA');
  }
  return titulo;
}

/**
 * La factura en el formato del ticket (80 mm), para pdfmake: el local, el emisor con su NIF, el número,
 * lo que se vende, el desglose del IVA y el QR de la AEAT con la leyenda VERI*FACTU. Sale en español:
 * es un documento fiscal.
 */
export function documentoFactura(factura: Factura, qrSvg: string | null, ajustes: AjustesLocal | null): unknown {
  const local = ajustes ? [ajustes.nombre.toUpperCase(), ajustes.direccion] : [];
  return {
    pageSize: { width: 226.77, height: 'auto' },
    pageMargins: [12, 12, 12, 12],
    info: { title: `Factura ${factura.numSerie}` },
    content: [
      ...local.map((linea, i) => ({ text: linea, style: i === 0 ? 'header' : 'subtext' })),
      { text: factura.nombreEmisor, style: 'subtext' },
      { text: `NIF: ${factura.nifEmisor}`, style: 'subtext' },
      { text: RAYA, style: 'divider' },
      ...tituloFactura(factura).map((linea, i) => ({ text: linea, style: i === 0 ? 'ticketTitle' : 'aviso' })),
      { text: `Nº: ${factura.numSerie}`, style: 'ticketNum' },
      { text: `Fecha: ${fechaHoraFactura(factura.fechaHora)}`, style: 'subtext' },
      ...(factura.pedidoId ? [{ text: `Pedido: ${numeroTicket(factura.pedidoId)}`, style: 'subtext' }] : []),
      { text: RAYA, style: 'divider' },
      {
        table: {
          widths: ['*', 'auto'],
          body: factura.lineas.map(l => [
            { text: `${l.cantidad}x ${l.descripcion}`, fontSize: 8, bold: true },
            { text: euros(l.importe), alignment: 'right', fontSize: 8 }
          ])
        },
        layout: 'noBorders'
      },
      { text: RAYA, style: 'divider' },
      {
        table: {
          widths: ['*', 'auto'],
          body: [
            [{ text: `Base imponible (IVA ${factura.tipoIva} %)`, fontSize: 8 }, { text: euros(factura.baseImponible), alignment: 'right', fontSize: 8 }],
            [{ text: `IVA ${factura.tipoIva} %`, fontSize: 8 }, { text: euros(factura.cuotaIva), alignment: 'right', fontSize: 8 }]
          ]
        },
        layout: 'noBorders'
      },
      {
        columns: [
          { text: 'TOTAL:', style: 'totalLabel', width: '*' },
          { text: euros(factura.total), style: 'totalValue', width: 'auto' }
        ],
        margin: [0, 2, 0, 0]
      },
      { text: RAYA, style: 'divider' },
      ...(qrSvg ? [
        { text: 'QR tributario:', style: 'subtext', margin: [0, 4, 0, 2] },
        { svg: qrSvg, width: LADO_QR, height: LADO_QR, alignment: 'center' },
        { text: factura.leyenda, style: 'leyenda' }
      ] : []),
      { text: '¡Gracias por su visita!', style: 'footer' }
    ],
    styles: {
      header: { fontSize: 13, bold: true, alignment: 'center', margin: [0, 0, 0, 2] },
      subtext: { fontSize: 7, alignment: 'center', color: '#333333' },
      divider: { fontSize: 8, alignment: 'center', margin: [0, 2, 0, 2], color: '#666666' },
      ticketTitle: { fontSize: 9, bold: true, alignment: 'center' },
      aviso: { fontSize: 7, bold: true, alignment: 'center' },
      ticketNum: { fontSize: 10, bold: true, alignment: 'center' },
      totalLabel: { fontSize: 11, bold: true },
      totalValue: { fontSize: 11, bold: true, alignment: 'right' },
      leyenda: { fontSize: 8, bold: true, alignment: 'center', margin: [0, 2, 0, 0] },
      footer: { fontSize: 8, bold: true, alignment: 'center', margin: [0, 6, 0, 0] }
    }
  };
}

/**
 * pdfmake y sus fuentes pesan cerca de 2 MB: se cargan solo al generar el PDF. Son módulos CommonJS;
 * con el builder de esbuild el contenido llega en `default`.
 */
export async function descargarPdf(documento: unknown, nombreArchivo: string): Promise<void> {
  const [moduloPdf, moduloFuentes] = await Promise.all([
    import('pdfmake/build/pdfmake'),
    import('pdfmake/build/vfs_fonts')
  ]);
  const pdfMake: any = (moduloPdf as any).default ?? moduloPdf;
  const fuentes: any = (moduloFuentes as any).default ?? moduloFuentes;
  pdfMake.addVirtualFileSystem(fuentes);
  pdfMake.createPdf(documento).download(nombreArchivo);
}
