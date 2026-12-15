import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AjustesService } from '../../services/ajustes.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { numeroTicket } from '../confirmar-pedido/ticket';
import { descargarPdf, documentoFactura, euros, fechaFactura } from './documento-factura';
import { type ComprobacionCadena, type EstadoEnvio, type EstadoEnvioAeat, FacturaService, type RegistroFactura } from './factura.service';

/** Lo que es cada registro, para la columna «Tipo». */
export function tipoDeRegistro(registro: RegistroFactura): string {
  if (registro.tipoRegistro === 'ANULACION') {
    return 'Anulación';
  }
  return registro.tipoFactura === 'R5' ? 'Rectificativa' : 'Factura';
}

/** El envío a Hacienda de cada registro, en palabras y con su color. */
export const ESTADOS_ENVIO: Record<EstadoEnvio, { texto: string; clase: string }> = {
  PENDIENTE: { texto: 'Pendiente', clase: 'text-bg-secondary' },
  ACEPTADO: { texto: 'Enviada', clase: 'text-bg-success' },
  ACEPTADO_CON_ERRORES: { texto: 'Con errores', clase: 'text-bg-warning' },
  RECHAZADO: { texto: 'Rechazada', clase: 'text-bg-danger' }
};

/** Días hasta que caduca el certificado (negativo si ya ha caducado). */
export function diasHasta(fecha: string | null, ahora = Date.now()): number | null {
  return fecha ? Math.floor((new Date(fecha).getTime() - ahora) / 86_400_000) : null;
}

/**
 * Libro de facturas del personal: cada factura, rectificativa y anulación por orden, del más nuevo al más
 * antiguo, para reimprimir una factura con su QR. El administrador comprueba además que la cadena de
 * huellas está entera. Se ve aunque la función esté apagada: las facturas hechas siguen ahí.
 */
@Component({
  selector: 'app-facturas',
  templateUrl: './facturas.component.html',
  styleUrls: ['./facturas.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class FacturasComponent implements OnInit {
  private readonly facturas = inject(FacturaService);
  private readonly codigoQr = inject(CodigoQrService);
  private readonly ajustes = inject(AjustesService).ajustes;
  private readonly avisos = inject(AvisoService);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly esAdmin = inject(AuthService).hasRole(['ROLE_ADMIN']);
  readonly tipoDeRegistro = tipoDeRegistro;
  readonly fecha = fechaFactura;
  readonly euros = euros;
  readonly numeroPedido = numeroTicket;
  readonly estadosEnvio = ESTADOS_ENVIO;
  readonly diasHasta = diasHasta;

  registros: RegistroFactura[] = [];
  cargando = true;
  hayMas = false;
  private pagina = 0;
  /** Factura que se está descargando: su botón no se pulsa dos veces. */
  descargando: number | null = null;
  comprobando = false;
  comprobacion: ComprobacionCadena | null = null;
  /** El envío a la AEAT y lo que hay que subsanar (solo el administrador). */
  envio: EstadoEnvioAeat | null = null;
  subsanando: number | null = null;

  ngOnInit(): void {
    this.cargar(0);
    if (this.esAdmin) {
      this.cargarEnvio();
    }
  }

  cargarEnvio(): void {
    this.facturas.envio().subscribe({
      next: envio => {
        this.envio = envio;
        this.cdr.markForCheck();
      },
      error: () => this.avisos.flotante('No se pudo consultar el envío a Hacienda.', 'error')
    });
  }

  /** Hora local de un instante del servidor (último envío, siguiente intento). */
  hora(instante: string | null): string {
    return instante ? new Date(instante).toLocaleString('es-ES', { dateStyle: 'short', timeStyle: 'short' }) : '';
  }

  subsanar(registro: RegistroFactura): void {
    this.subsanando = registro.id;
    this.facturas.subsanar(registro.id).subscribe({
      next: () => {
        this.subsanando = null;
        this.avisos.flotante(`Corregido: el nuevo registro de ${registro.numSerie} se enviará a Hacienda en el próximo envío.`, 'exito');
        this.cargar(0);
        this.cargarEnvio();
      },
      error: (error: HttpErrorResponse) => {
        this.subsanando = null;
        this.avisos.flotante(error.error?.message || 'No se pudo subsanar el registro.', 'error');
        this.cdr.markForCheck();
      }
    });
  }

  cargar(pagina: number): void {
    this.cargando = true;
    this.facturas.libro(pagina).subscribe({
      next: libro => {
        this.registros = pagina === 0 ? libro.registros : [...this.registros, ...libro.registros];
        this.hayMas = libro.hayMas;
        this.pagina = pagina;
        this.cargando = false;
        this.cdr.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.cargando = false;
        this.avisos.flotante(error.error?.message || 'No se pudieron cargar las facturas.', 'error');
        this.cdr.markForCheck();
      }
    });
  }

  verMas(): void {
    this.cargar(this.pagina + 1);
  }

  async descargar(registro: RegistroFactura): Promise<void> {
    this.descargando = registro.id;
    try {
      const factura = await firstValueFrom(this.facturas.factura(registro.id));
      const qr = await this.codigoQr.comoImagen(factura.qr, 280);
      await this.guardarPdf(documentoFactura(factura, qr, this.ajustes()), `factura_${factura.numSerie}.pdf`);
    } catch {
      this.avisos.flotante('No se pudo generar la factura en PDF.', 'error');
    } finally {
      this.descargando = null;
      this.cdr.markForCheck();
    }
  }

  /** Descarga el PDF (aparte, para que las pruebas no carguen pdfmake). */
  guardarPdf(documento: unknown, nombreArchivo: string): Promise<void> {
    return descargarPdf(documento, nombreArchivo);
  }

  comprobarCadena(): void {
    this.comprobando = true;
    this.facturas.cadena().subscribe({
      next: resultado => {
        this.comprobacion = resultado;
        this.comprobando = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.comprobando = false;
        this.avisos.flotante('No se pudo comprobar la cadena.', 'error');
        this.cdr.markForCheck();
      }
    });
  }
}
