/**
 * Estados y tipos de los pedidos y de las mesas, con los mismos valores que los enums del servidor
 * (backend/src/main/java/com/daw2/barhub/model/enums). Llegan y se envían siempre en mayúsculas:
 * el servidor rechaza cualquier otro valor, así que los formularios solo ofrecen estos.
 */
export const ESTADOS_PEDIDO = ['PENDIENTE', 'PREPARADO', 'DE_CAMINO', 'LISTO_PARA_RECOGER', 'SERVIDO', 'CANCELADO'] as const;
export type EstadoPedido = (typeof ESTADOS_PEDIDO)[number];

export const ESTADOS_PAGO = ['PENDIENTE', 'COMPLETADO', 'RECHAZADO', 'DEVUELTO'] as const;
export type EstadoPago = (typeof ESTADOS_PAGO)[number];

export const TIPOS_PEDIDO = ['MESA', 'RECOGER', 'DOMICILIO'] as const;
export type TipoPedido = (typeof TIPOS_PEDIDO)[number];

export const ESTADOS_MESA = ['DISPONIBLE', 'OCUPADA', 'RESERVADA'] as const;
export type EstadoMesa = (typeof ESTADOS_MESA)[number];

/**
 * Los que se ponen a mano. Ocupada no: la mesa está ocupada mientras tiene la cuenta abierta (la abre
 * su primer pedido y la cierra el personal).
 */
export const ESTADOS_MESA_A_MANO = ['DISPONIBLE', 'RESERVADA'] as const;

/* Nombres para el panel de administración, que está solo en español. */
const NOMBRES: Record<string, string> = {
  PENDIENTE: 'Pendiente',
  PREPARADO: 'Preparado',
  DE_CAMINO: 'De camino',
  LISTO_PARA_RECOGER: 'Listo para recoger',
  SERVIDO: 'Servido',
  CANCELADO: 'Cancelado',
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
  RECHAZADO: 'Rechazado',
  DEVUELTO: 'Devuelto'
};

/*
 * Clases del distintivo de cada estado. Los del pedido usan la paleta propia de styles.css («Colores de
 * los pedidos»), que no se confunde con la del tipo; los de la mesa, las de Bootstrap (las variantes
 * «emphasis» cumplen el contraste).
 */
const CLASES: Record<string, string> = {
  PENDIENTE: 'distintivo-estado estado-pedido-pendiente',
  PREPARADO: 'distintivo-estado estado-pedido-preparado',
  DE_CAMINO: 'distintivo-estado estado-pedido-de_camino',
  LISTO_PARA_RECOGER: 'distintivo-estado estado-pedido-listo_para_recoger',
  SERVIDO: 'distintivo-estado estado-pedido-servido',
  CANCELADO: 'distintivo-estado estado-pedido-cancelado',
  DISPONIBLE: 'bg-success-subtle text-success-emphasis',
  OCUPADA: 'bg-danger-subtle text-danger-emphasis',
  RESERVADA: 'bg-warning-subtle text-warning-emphasis'
};

const CLASES_PAGO: Record<EstadoPago, string> = {
  PENDIENTE: 'bg-warning-subtle text-warning-emphasis',
  COMPLETADO: 'bg-success-subtle text-success-emphasis',
  RECHAZADO: 'bg-danger-subtle text-danger-emphasis',
  DEVUELTO: 'bg-info-subtle text-info-emphasis'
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

/** Iconos de Bootstrap de cada tipo de pedido, los mismos en toda la web. */
export const ICONO_TIPO: Readonly<Record<TipoPedido, string>> = {
  MESA: 'bi-shop',
  RECOGER: 'bi-bag-check-fill',
  DOMICILIO: 'bi-truck'
};

/**
 * Clase que da a un elemento (y a lo que tiene dentro) el color de su tipo de pedido: tipo-mesa,
 * tipo-recoger o tipo-domicilio. Ver «Colores de los pedidos» en styles.css.
 */
export function claseTipo(valor: string | null | undefined): string {
  return `tipo-${tipoDePedido(valor).toLowerCase()}`;
}

/** Clase con las variables de color de un estado de pedido (estado-pedido-servido...); vacía si no lo conoce. */
export function claseColorEstado(valor: string | null | undefined): string {
  const estado = clave(valor);
  return (ESTADOS_PEDIDO as readonly string[]).includes(estado) ? `estado-pedido-${estado.toLowerCase()}` : '';
}

/* Los mismos colores que --tipo-* en styles.css, por si la hoja aún no está (pruebas, impresión). */
const COLOR_TIPO: Readonly<Record<TipoPedido, string>> = {
  MESA: '#2563eb',
  RECOGER: '#ea580c',
  DOMICILIO: '#9333ea'
};

/** Color fuerte de un tipo de pedido en el tema actual, para lo que no se pinta con CSS (las gráficas). */
export function colorDeTipo(tipo: TipoPedido): string {
  const variable = `--tipo-${tipo.toLowerCase()}`;
  const valor = typeof document === 'undefined'
    ? ''
    : getComputedStyle(document.body).getPropertyValue(variable).trim();
  return valor || COLOR_TIPO[tipo];
}

/** Motivos para cancelar un pedido, con los mismos valores que el enum MotivoCancelacion del servidor. */
export const MOTIVOS_CANCELACION = ['AGOTADO', 'CLIENTE_SE_HA_IDO', 'ERROR_AL_PEDIR', 'CANCELADO_POR_EL_CLIENTE', 'OTRO'] as const;
export type MotivoCancelacion = (typeof MOTIVOS_CANCELACION)[number];

/** Los que elige el personal: el del cliente solo lo pone el servidor cuando cancela el propio cliente. */
export const MOTIVOS_DEL_PERSONAL: readonly MotivoCancelacion[] = ['AGOTADO', 'CLIENTE_SE_HA_IDO', 'ERROR_AL_PEDIR', 'OTRO'];

const NOMBRES_MOTIVO: Record<MotivoCancelacion, string> = {
  AGOTADO: 'Se ha agotado',
  CLIENTE_SE_HA_IDO: 'El cliente se ha ido',
  ERROR_AL_PEDIR: 'Error al pedir',
  CANCELADO_POR_EL_CLIENTE: 'Cancelado por el cliente',
  OTRO: 'Otro motivo'
};

/** Nombre del motivo de una cancelación (panel y comandas, en español). */
export function nombreMotivo(valor: string | null | undefined): string {
  return NOMBRES_MOTIVO[clave(valor) as MotivoCancelacion] ?? String(valor ?? '');
}

/**
 * Pasos de un pedido según su tipo, como en el servidor (PasosPedido): se avanza a cualquiera de los
 * siguientes y se vuelve uno atrás. Cancelado no es un paso.
 */
export const PASOS_PEDIDO: Readonly<Record<TipoPedido, readonly EstadoPedido[]>> = {
  MESA: ['PENDIENTE', 'PREPARADO', 'SERVIDO'],
  RECOGER: ['PENDIENTE', 'LISTO_PARA_RECOGER', 'SERVIDO'],
  DOMICILIO: ['PENDIENTE', 'PREPARADO', 'DE_CAMINO', 'SERVIDO']
};

/** Los estados a los que puede pasar el pedido desde el panel: el suyo, uno atrás y los siguientes. */
export function estadosPosibles(tipo: string | null | undefined, actual: string | null | undefined): EstadoPedido[] {
  const pasos = PASOS_PEDIDO[tipoDePedido(tipo)];
  const estado = clave(actual) as EstadoPedido;
  if (estado === 'CANCELADO') {
    return ['CANCELADO'];
  }
  const i = pasos.indexOf(estado);
  return i < 0 ? [...pasos] : pasos.slice(Math.max(0, i - 1));
}
