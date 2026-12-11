/**
 * Quién pide en la mesa, para la cuenta por comensal: el nombre que pone y un id aleatorio de este
 * navegador (dos «Juan» en la misma mesa no se mezclan). Se recuerda para el siguiente pedido.
 */
const CLAVE = 'barhub.comensal';
/** Como en el servidor. */
export const NOMBRE_COMENSAL_MAXIMO = 30;

export interface Comensal {
  id: string;
  nombre: string;
}

function idNuevo(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('');
}

/** El comensal de este navegador; si no hay, uno nuevo sin nombre (sin guardarlo todavía). */
export function comensalGuardado(): Comensal {
  try {
    const guardado = JSON.parse(localStorage.getItem(CLAVE) ?? 'null');
    if (guardado && typeof guardado.id === 'string' && /^[A-Za-z0-9-]{8,40}$/.test(guardado.id)) {
      return { id: guardado.id, nombre: typeof guardado.nombre === 'string' ? guardado.nombre : '' };
    }
  } catch {
    // Guardado roto o sin almacenamiento: se empieza de cero
  }
  return { id: idNuevo(), nombre: '' };
}

/** El nombre limpio (una línea, sin espacios de más, hasta el máximo); vacío si no pone nada. */
export function nombreComensal(nombre: string | null | undefined): string {
  return (nombre ?? '').replace(/\s+/g, ' ').trim().slice(0, NOMBRE_COMENSAL_MAXIMO);
}

export function guardarComensal(comensal: Comensal): void {
  try {
    localStorage.setItem(CLAVE, JSON.stringify({ id: comensal.id, nombre: nombreComensal(comensal.nombre) }));
  } catch {
    // Sin almacenamiento se sigue: solo no se recuerda el nombre
  }
}
