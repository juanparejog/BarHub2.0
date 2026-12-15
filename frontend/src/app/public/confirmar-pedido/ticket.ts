import type { AjustesLocal } from '../../services/ajustes.service';

/**
 * Textos del ticket que dependen del local. El ticket sale siempre en español: es el documento del
 * bar. Sin ajustes (si no llegan), sale sin datos del local en lugar de con los de otro bar.
 */

/** Nombre del local en mayúsculas y, si los ha puesto, titular con su NIF y dirección. */
export function cabeceraTicket(ajustes: AjustesLocal | null): string[] {
  if (!ajustes) {
    return ['PEDIDO'];
  }
  const lineas = [ajustes.nombre.toUpperCase()];
  if (ajustes.titular) {
    lineas.push(ajustes.titular);
  }
  if (ajustes.nif) {
    lineas.push(`NIF: ${ajustes.nif}`);
  }
  lineas.push(ajustes.direccion);
  return lineas;
}

/**
 * Con la caja de BarHub, ticket simplificado. Si el local cobra con su TPV (modo complemento), es
 * solo un resumen: la factura la hace su TPV. Con las facturas VERI*FACTU, también: la factura, con su
 * número y su QR, sale al cobrar el pedido.
 */
export function tituloTicket(ajustes: AjustesLocal | null): string[] {
  if (ajustes && !ajustes.cajaActiva) {
    return ['RESUMEN DEL PEDIDO', 'No válido como factura'];
  }
  if (ajustes?.facturas === true) {
    return ['RESUMEN DEL PEDIDO', 'La factura se entrega al pagar'];
  }
  return ['TICKET SIMPLIFICADO'];
}

/** Número del pedido en el ticket y en la comanda (BH-000123), para que el personal los case. */
export function numeroTicket(id: number | string): string {
  return `BH-${String(id).padStart(6, '0')}`;
}

/** Teléfono del local al pie, si lo tiene. */
export function pieTicket(ajustes: AjustesLocal | null): string[] {
  return ajustes?.telefono ? [`Tel. ${ajustes.telefono}`] : [];
}
