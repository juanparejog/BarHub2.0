import { TipoPedido, tipoDePedido } from '../../shared/estados';

/**
 * Datos de una comanda que salen igual en la pantalla y en la comanda impresa. Reciben el pedido tal
 * y como llega del servidor (PedidoDto, con los nombres en snake_case y en camelCase).
 */

const EUROS = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });

function texto(valor: unknown): string {
  return typeof valor === 'string' ? valor.trim() : '';
}

export function tipoComanda(pedido: any): TipoPedido {
  return tipoDePedido(pedido?.tipoPedido ?? pedido?.tipo_pedido);
}

/** El número que se ve de la mesa («Mesa 7»); si el pedido no lo trae, su id, como antes. */
function mesaDe(pedido: any): number | null {
  const mesa = Number(pedido?.numero_mesa ?? pedido?.mesaId ?? pedido?.id_mesa ?? pedido?.idMesa);
  return Number.isInteger(mesa) && mesa > 0 ? mesa : null;
}

/** Modalidad, en grande en la tarjeta y en la comanda impresa. */
export function etiquetaComanda(pedido: any): string {
  switch (tipoComanda(pedido)) {
    case 'DOMICILIO': return 'A Domicilio';
    case 'RECOGER': return 'Recoger en Tienda';
    default: return `Mesa ${mesaDe(pedido) ?? ''}`.trim();
  }
}

/** Dónde se sirve o se entrega: la mesa, la dirección del cliente o el propio local. */
export function ubicacionComanda(pedido: any): string {
  switch (tipoComanda(pedido)) {
    case 'DOMICILIO': return texto(pedido?.direccionEnvio ?? pedido?.direccion_envio) || 'Entrega a domicilio';
    case 'RECOGER': return 'Para recoger en tienda';
    default: {
      // En la mesa, quién lo ha pedido (cuenta por comensal), para servirlo a quien toca
      const comensal = texto(pedido?.comensal);
      const quien = comensal ? ` · ${comensal}` : '';
      return `Consumo en Mesa ${mesaDe(pedido) ?? '-'}${quien}`;
    }
  }
}

/** Teléfono del cliente en los pedidos para llevar o recoger; en mesa no hace falta. */
export function telefonoComanda(pedido: any): string | null {
  if (tipoComanda(pedido) === 'MESA') {
    return null;
  }
  return texto(pedido?.telefonoContacto ?? pedido?.telefono_contacto) || null;
}

export interface CobroComanda {
  cobrado: boolean;
  /** «Cobrado con tarjeta», «Sin cobrar: paga en efectivo»... */
  texto: string;
}

/** Si el pedido está cobrado y cómo, para no entregarlo sin cobrar. */
export function cobroComanda(pedido: any): CobroComanda {
  const cobrado = texto(pedido?.estadoPago ?? pedido?.estado_pago).toUpperCase() === 'COMPLETADO';
  const metodo = texto(pedido?.metodoPago ?? pedido?.metodo_pago).toUpperCase();
  if (cobrado) {
    if (metodo === 'TARJETA') return { cobrado, texto: 'Cobrado con tarjeta' };
    if (metodo === 'EFECTIVO') return { cobrado, texto: 'Cobrado en efectivo' };
    return { cobrado, texto: 'Cobrado' };
  }
  if (metodo === 'EFECTIVO' && tipoComanda(pedido) === 'MESA') {
    // Se cobra al final con el resto de la cuenta de la mesa
    return { cobrado, texto: 'A la cuenta de la mesa' };
  }
  return { cobrado, texto: metodo === 'EFECTIVO' ? 'Sin cobrar: paga en efectivo' : 'Sin cobrar' };
}

export function totalComanda(pedido: any): string {
  return EUROS.format(Number(pedido?.precioTotal ?? pedido?.precio_total ?? pedido?.total ?? 0));
}
