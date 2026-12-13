import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NgClass } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  DisponibilidadService, type EstadoPedidos, type FormaDePedir, MINUTOS_EXTRA_MAXIMOS
} from '../../services/disponibilidad.service';
import { claseTipo } from '../estados';
import { AvisoService } from '../avisos/aviso.service';

const NOMBRES: Readonly<Record<FormaDePedir, string>> = {
  MESA: 'En mesa (QR)',
  RECOGER: 'Para recoger',
  DOMICILIO: 'A domicilio'
};

/** El nombre dentro de una frase («Pausar en mesa (QR)»): con toLowerCase() salía «(qr)». */
const NOMBRES_EN_FRASE: Readonly<Record<FormaDePedir, string>> = {
  MESA: 'en mesa (QR)',
  RECOGER: 'para recoger',
  DOMICILIO: 'a domicilio'
};

const ICONOS: Readonly<Record<FormaDePedir, string>> = {
  MESA: 'bi-shop',
  RECOGER: 'bi-bag-check-fill',
  DOMICILIO: 'bi-truck'
};

/** De cuánto en cuánto se suman o quitan minutos cuando hay jaleo. */
export const PASO_MINUTOS = 10;

/** «21:30», con la hora de Madrid que manda el servidor. */
function hora(valor: string): string {
  return new Date(valor).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' });
}

/** «hoy a las 21:30», «mañana a las 13:00» o «el lunes a las 13:00». */
export function cuandoEs(valor: string, ahora: Date = new Date()): string {
  const momento = new Date(valor);
  const dias = Math.round((new Date(momento).setHours(0, 0, 0, 0) - new Date(ahora).setHours(0, 0, 0, 0)) / 86_400_000);
  if (dias === 0) {
    return `hoy a las ${hora(valor)}`;
  }
  if (dias === 1) {
    return `mañana a las ${hora(valor)}`;
  }
  return `el ${momento.toLocaleDateString('es-ES', { weekday: 'long' })} a las ${hora(valor)}`;
}

/** Cómo está una forma de pedir, en una línea para el personal. */
export function estadoParaElPersonal(estado: EstadoPedidos, ahora: Date = new Date()): string {
  if (estado.abierto) {
    return 'Abierto';
  }
  if (estado.cerrado === 'PAUSA') {
    return estado.pausaHasta ? `En pausa hasta ${cuandoEs(estado.pausaHasta, ahora)}` : 'En pausa hasta que la reanudéis';
  }
  return estado.abre ? `Fuera de horario: abre ${cuandoEs(estado.abre, ahora)}` : 'Fuera de horario';
}

/**
 * Pedidos ahora, para el personal (comandas y ajustes): cada forma de pedir que acepta el local, si se
 * puede pedir, su tiempo estimado con «+10 min» cuando hay jaleo, y pausarla (con motivo y hora de
 * vuelta) o reanudarla. La pausa y el horario son para los clientes: el personal puede seguir anotando
 * pedidos. Cada cambio queda en la auditoría y llega a las demás pantallas con el aviso «ritmo».
 */
@Component({
  selector: 'app-ritmo-pedidos',
  standalone: true,
  imports: [FormsModule, NgClass],
  templateUrl: './ritmo-pedidos.component.html',
  styleUrls: ['./ritmo-pedidos.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class RitmoPedidosComponent {
  private readonly disponibilidad = inject(DisponibilidadService);
  private readonly avisos = inject(AvisoService);

  /** Cambia cada vez que la pantalla recarga (aviso del servidor): se vuelve a leer. */
  readonly refresco = input(0);

  readonly estados = signal<EstadoPedidos[]>([]);
  readonly cargado = signal(false);
  readonly error = signal('');
  /** Forma de pedir que se está cambiando (los botones se bloquean mientras). */
  readonly ocupado = signal<FormaDePedir | null>(null);
  /** El formulario de pausa abierto: su forma de pedir, el motivo y la hora de vuelta. */
  readonly pausa = signal<{ tipo: FormaDePedir; motivo: string; hasta: string } | null>(null);

  readonly nombres = NOMBRES;
  readonly nombresEnFrase = NOMBRES_EN_FRASE;
  readonly iconos = ICONOS;
  readonly claseTipo = claseTipo;
  readonly paso = PASO_MINUTOS;
  readonly maximo = MINUTOS_EXTRA_MAXIMOS;
  readonly estadoTexto = estadoParaElPersonal;

  constructor() {
    // Al entrar y cada vez que la pantalla recarga
    effect(() => {
      this.refresco();
      this.cargar();
    });
  }

  cargar(): void {
    this.disponibilidad.estados().subscribe({
      next: estados => {
        this.estados.set(estados.filter(e => e.admite));
        this.cargado.set(true);
        this.error.set('');
      },
      error: () => this.error.set('No se ha podido leer si se puede pedir ahora.')
    });
  }

  abrirPausa(estado: EstadoPedidos): void {
    this.pausa.set({ tipo: estado.tipo, motivo: '', hasta: '' });
  }

  cerrarPausa(): void {
    this.pausa.set(null);
  }

  confirmarPausa(): void {
    const pausa = this.pausa();
    if (!pausa) {
      return;
    }
    this.cambiar(pausa.tipo, this.disponibilidad.pausar(pausa.tipo, pausa.motivo.trim() || null, pausa.hasta || null),
      `${NOMBRES[pausa.tipo]}: en pausa. Los clientes no pueden pedir así hasta que se reanude.`);
  }

  reanudar(estado: EstadoPedidos): void {
    this.cambiar(estado.tipo, this.disponibilidad.reanudar(estado.tipo), `${NOMBRES[estado.tipo]}: reanudado.`);
  }

  /** Suma (o quita) minutos de más; nunca baja de 0 ni pasa de 120. */
  sumar(estado: EstadoPedidos, minutos: number): void {
    const nuevos = Math.min(MINUTOS_EXTRA_MAXIMOS, Math.max(0, estado.minutosExtra + minutos));
    if (nuevos === estado.minutosExtra) {
      return;
    }
    this.cambiar(estado.tipo, this.disponibilidad.minutosExtra(estado.tipo, nuevos),
      `${NOMBRES[estado.tipo]}: ahora ${estado.minutosBase + nuevos} min.`);
  }

  private cambiar(tipo: FormaDePedir, peticion: ReturnType<DisponibilidadService['reanudar']>, mensaje: string): void {
    this.ocupado.set(tipo);
    peticion.subscribe({
      next: nuevo => {
        this.estados.update(estados => estados.map(e => e.tipo === nuevo.tipo ? nuevo : e));
        this.ocupado.set(null);
        this.pausa.set(null);
        this.avisos.flotante(mensaje);
      },
      error: (err: HttpErrorResponse) => {
        this.ocupado.set(null);
        this.avisos.flotante(err?.error?.message ?? 'No se ha podido guardar el cambio. Inténtalo de nuevo.', 'error');
      }
    });
  }
}
