import type { AjustesLocal } from '../services/ajustes.service';
import type { Clave, Parametros } from './i18n/textos';

/**
 * Condiciones del local para los pedidos a domicilio (ajustes «Pedido mínimo a domicilio» y «A
 * domicilio, no solo bebidas»), para avisar en la carta y en la confirmación antes de pedir o de
 * cobrar. El servidor las vuelve a comprobar con los precios de la carta (ReglasDelLocal).
 */

/** Lo que hace falta de cada línea del carrito: su cantidad, el precio y el tipo del producto. */
export interface LineaDomicilio {
  cantidad: number;
  producto: { precio: number; tipoProducto?: string | null };
}

/** Por qué el pedido aún no se puede hacer a domicilio. */
export type MotivoDomicilio =
  | { motivo: 'minimo'; minimo: number; falta: number }
  | { motivo: 'soloBebidas' };

type Condiciones = Pick<AjustesLocal, 'domicilioMinimo' | 'domicilioExigeComida'>;

/** Lo que traduce y da formato a los precios (IdiomaService). */
interface Traductor {
  t(clave: Clave, parametros?: Parametros): string;
  precio(valor: number): string;
}

const centimos = (euros: number) => Math.round(euros * 100);

function esBebida(producto: LineaDomicilio['producto']): boolean {
  return String(producto.tipoProducto ?? '').trim().toUpperCase() === 'BEBIDA';
}

/**
 * Lo que impide hacer este pedido a domicilio, o null si cumple las condiciones (o aún no hay ajustes
 * o productos). Primero el mínimo, como en el servidor. Las cuentas van en céntimos.
 */
export function motivoDomicilio(ajustes: Condiciones | null, lineas: readonly LineaDomicilio[]): MotivoDomicilio | null {
  if (!ajustes || lineas.length === 0) {
    return null;
  }
  const total = lineas.reduce((suma, linea) => suma + centimos(Number(linea.producto.precio) || 0) * linea.cantidad, 0);
  const minimo = centimos(Number(ajustes.domicilioMinimo) || 0);
  if (minimo > 0 && total < minimo) {
    return { motivo: 'minimo', minimo: minimo / 100, falta: (minimo - total) / 100 };
  }
  if (ajustes.domicilioExigeComida && lineas.every(linea => esBebida(linea.producto))) {
    return { motivo: 'soloBebidas' };
  }
  return null;
}

/** El motivo en el idioma elegido: «Pedido mínimo a domicilio: 10,00 €. Te faltan 1,50 €.» */
export function textoMotivoDomicilio(motivo: MotivoDomicilio | null, idiomas: Traductor): string | null {
  if (!motivo) {
    return null;
  }
  if (motivo.motivo === 'minimo') {
    return idiomas.t('domicilio.minimo', { minimo: idiomas.precio(motivo.minimo), falta: idiomas.precio(motivo.falta) });
  }
  return idiomas.t('domicilio.soloBebidas');
}

/** Las condiciones que tiene el local, para enseñarlas al elegir «A domicilio» (vacía si no tiene). */
export function condicionesDomicilio(ajustes: Condiciones | null, idiomas: Traductor): string[] {
  const condiciones: string[] = [];
  if (ajustes?.domicilioMinimo && ajustes.domicilioMinimo > 0) {
    condiciones.push(idiomas.t('carta.domicilio.minimo', { minimo: idiomas.precio(ajustes.domicilioMinimo) }));
  }
  if (ajustes?.domicilioExigeComida) {
    condiciones.push(idiomas.t('carta.domicilio.conComida'));
  }
  return condiciones;
}
