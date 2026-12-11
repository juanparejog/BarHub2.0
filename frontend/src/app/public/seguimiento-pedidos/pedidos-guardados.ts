/**
 * Pedidos hechos desde este navegador, con el token de su enlace de seguimiento: así quien pide sin
 * cuenta (casi siempre, con el QR de la mesa) puede seguirlos y cancelarlos. Solo el id y el token,
 * nada personal, y se olvidan pasado un día.
 */
const CLAVE = 'barhub.misPedidos';
const UN_DIA = 24 * 60 * 60 * 1000;
const MAXIMO = 10;

export interface PedidoGuardado {
  id: number;
  token: string;
  /** Cuándo se guardó, en milisegundos. */
  guardado: number;
}

function leer(): PedidoGuardado[] {
  try {
    const datos = JSON.parse(localStorage.getItem(CLAVE) ?? '[]');
    return Array.isArray(datos)
      ? datos.filter((p): p is PedidoGuardado => Number.isInteger(p?.id) && typeof p?.token === 'string'
          && typeof p?.guardado === 'number')
      : [];
  } catch {
    return [];
  }
}

function escribir(pedidos: PedidoGuardado[]): void {
  try {
    localStorage.setItem(CLAVE, JSON.stringify(pedidos));
  } catch {
    // Sin almacenamiento: el pedido se sigue por su enlace
  }
}

/** Los pedidos guardados de las últimas 24 horas, el más reciente primero. */
export function pedidosGuardados(ahora = Date.now()): PedidoGuardado[] {
  return leer().filter(p => ahora - p.guardado < UN_DIA).sort((a, b) => b.guardado - a.guardado);
}

/** Guarda (o renueva) un pedido con su token. Se quedan los 10 más recientes. */
export function guardarPedido(id: number, token: string, ahora = Date.now()): void {
  if (!Number.isInteger(id) || id <= 0 || !token) {
    return;
  }
  const otros = pedidosGuardados(ahora).filter(p => p.id !== id);
  escribir([{ id, token, guardado: ahora }, ...otros].slice(0, MAXIMO));
}

/** Enlace para seguir el pedido desde cualquier dispositivo. */
export function enlaceSeguimiento(id: number, token: string): string {
  return `/seguimiento-pedidos?pedido=${id}&t=${encodeURIComponent(token)}`;
}
