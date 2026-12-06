/**
 * Estados y tipos de los pedidos y de las mesas, con los mismos valores que los enums del servidor
 * (backend/src/main/java/com/daw2/barhub/model/enums). Llegan y se envían siempre en mayúsculas:
 * el servidor rechaza cualquier otro valor, así que los formularios solo ofrecen estos.
 */
export const ESTADOS_PEDIDO = ['PENDIENTE', 'PREPARADO', 'DE_CAMINO', 'LISTO_PARA_RECOGER', 'SERVIDO'] as const;
export type EstadoPedido = (typeof ESTADOS_PEDIDO)[number];

export const ESTADOS_PAGO = ['PENDIENTE', 'COMPLETADO', 'RECHAZADO'] as const;
export type EstadoPago = (typeof ESTADOS_PAGO)[number];

export const TIPOS_PEDIDO = ['MESA', 'RECOGER', 'DOMICILIO'] as const;
export type TipoPedido = (typeof TIPOS_PEDIDO)[number];

export const ESTADOS_MESA = ['DISPONIBLE', 'OCUPADA', 'RESERVADA'] as const;
export type EstadoMesa = (typeof ESTADOS_MESA)[number];

/* Nombres para el panel de administración, que está solo en español. */
const NOMBRES: Record<string, string> = {
  PENDIENTE: 'Pendiente',
  PREPARADO: 'Preparado',
  DE_CAMINO: 'De camino',
  LISTO_PARA_RECOGER: 'Listo para recoger',
  SERVIDO: 'Servido',
  MESA: 'En mesa',
  RECOGER: 'Para recoger',
  DOMICILIO: 'A domicilio',
  DISPONIBLE: 'Disponible',
  OCUPADA: 'Ocupada',
  RESERVADA: 'Reservada'
};

/* El estado del pago comparte PENDIENTE con el del pedido, así que tiene sus propios nombres. */
const NOMBRES_PAGO: Record<EstadoPago, string> = {
  PENDIENTE: 'Sin cobrar',
  COMPLETADO: 'Cobrado',
  RECHAZADO: 'Rechazado'
};

/* Clases de Bootstrap del distintivo de cada estado (las variantes «emphasis» cumplen el contraste). */
const CLASES: Record<string, string> = {
  PENDIENTE: 'bg-warning-subtle text-warning-emphasis',
  PREPARADO: 'bg-info-subtle text-info-emphasis',
  DE_CAMINO: 'bg-primary-subtle text-primary-emphasis',
  LISTO_PARA_RECOGER: 'bg-primary-subtle text-primary-emphasis',
  SERVIDO: 'bg-success-subtle text-success-emphasis',
  DISPONIBLE: 'bg-success-subtle text-success-emphasis',
  OCUPADA: 'bg-danger-subtle text-danger-emphasis',
  RESERVADA: 'bg-warning-subtle text-warning-emphasis'
};

const CLASES_PAGO: Record<EstadoPago, string> = {
  PENDIENTE: 'bg-warning-subtle text-warning-emphasis',
  COMPLETADO: 'bg-success-subtle text-success-emphasis',
  RECHAZADO: 'bg-danger-subtle text-danger-emphasis'
};

const SIN_ESTADO = 'bg-secondary-subtle text-secondary-emphasis';

function clave(valor: string | null | undefined): string {
  return String(valor ?? '').trim().toUpperCase();
}

/** Nombre de un estado de pedido o de mesa, o de un tipo de pedido. Lo que no conoce lo deja como llega. */
export function nombreEstado(valor: string | null | undefined): string {
  return NOMBRES[clave(valor)] ?? String(valor ?? '');
}

/** Nombre del estado del pago de un pedido. */
export function nombreEstadoPago(valor: string | null | undefined): string {
  return NOMBRES_PAGO[clave(valor) as EstadoPago] ?? String(valor ?? '');
}

/** Clases del distintivo de un estado de pedido o de mesa; gris si no lo conoce. */
export function claseEstado(valor: string | null | undefined): string {
  return CLASES[clave(valor)] ?? SIN_ESTADO;
}

/** Clases del distintivo del estado del pago. */
export function claseEstadoPago(valor: string | null | undefined): string {
  return CLASES_PAGO[clave(valor) as EstadoPago] ?? SIN_ESTADO;
}

/** El tipo de pedido en mayúsculas; los pedidos antiguos sin tipo eran en mesa. */
export function tipoDePedido(valor: string | null | undefined): TipoPedido {
  const tipo = clave(valor);
  return (TIPOS_PEDIDO as readonly string[]).includes(tipo) ? (tipo as TipoPedido) : 'MESA';
}
