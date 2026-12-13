import type { EstadoPedidos, FormaDePedir } from '../services/disponibilidad.service';
import type { Clave, Parametros } from './i18n/textos';

/** Lo que traduce y da formato a las horas (IdiomaService). */
interface Traductor {
  t(clave: Clave, parametros?: Parametros): string;
  fecha(valor: string | number | Date, opciones: Intl.DateTimeFormatOptions): string;
}

const CLAVES_TIPO: Readonly<Record<FormaDePedir, Clave>> = {
  MESA: 'cierre.tipo.mesa',
  RECOGER: 'cierre.tipo.recoger',
  DOMICILIO: 'cierre.tipo.domicilio'
};

function mismoDia(a: Date, b: Date): boolean {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
}

/** «hoy a las 21:30», «mañana a las 13:00» o «el lunes a las 13:00», en el idioma elegido. */
export function cuando(valor: string, idiomas: Traductor, ahora: Date = new Date()): string {
  const momento = new Date(valor);
  const hora = idiomas.fecha(momento, { hour: '2-digit', minute: '2-digit' });
  if (mismoDia(momento, ahora)) {
    return idiomas.t('cierre.hoy', { hora });
  }
  const manana = new Date(ahora);
  manana.setDate(manana.getDate() + 1);
  if (mismoDia(momento, manana)) {
    return idiomas.t('cierre.manana', { hora });
  }
  return idiomas.t('cierre.dia', { dia: idiomas.fecha(momento, { weekday: 'long' }), hora });
}

/**
 * Por qué ahora no se puede pedir de esta forma y cuándo se podrá, para la carta: «Ahora mismo no
 * aceptamos pedidos a domicilio: Sin repartidor. Se puede volver a pedir hoy a las 21:30.» Null si
 * se puede pedir o el local no la acepta (entonces ni se ofrece).
 */
export function textoCierre(estado: EstadoPedidos | null | undefined, idiomas: Traductor, ahora: Date = new Date()): string | null {
  if (!estado || estado.abierto || !estado.admite || !estado.cerrado) {
    return null;
  }
  const tipo = idiomas.t(CLAVES_TIPO[estado.tipo]);
  let texto: string;
  if (estado.cerrado === 'PAUSA') {
    const motivo = estado.motivoPausa ? ` ${idiomas.t('cierre.motivo', { motivo: estado.motivoPausa })}` : '';
    texto = idiomas.t('cierre.pausa', { tipo }) + motivo;
  } else {
    texto = idiomas.t('cierre.horario', { tipo });
  }
  if (estado.abre) {
    texto += ` ${idiomas.t('cierre.vuelve', { cuando: cuando(estado.abre, idiomas, ahora) })}`;
  }
  return texto;
}

/** El estado de cada forma de pedir, por su tipo. */
export function porTipo(estados: readonly EstadoPedidos[]): Partial<Record<FormaDePedir, EstadoPedidos>> {
  return Object.fromEntries(estados.map(e => [e.tipo, e]));
}

/** Si un código postal está en la zona de reparto (sin zona, cualquiera). Null si aún no tiene cinco cifras. */
export function enZonaDeReparto(codigo: string, zona: readonly string[] | null | undefined): boolean | null {
  const limpio = codigo.replace(/\s+/g, '');
  if (!/^\d{5}$/.test(limpio)) {
    return null;
  }
  return !zona?.length || zona.includes(limpio);
}
