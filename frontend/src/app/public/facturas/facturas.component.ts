import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../auth/auth.service';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AjustesService } from '../../services/ajustes.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { numeroTicket } from '../confirmar-pedido/ticket';
import { descargarPdf, documentoFactura, euros, fechaFactura } from './documento-factura';
import { type ComprobacionCadena, FacturaService, type RegistroFactura } from './factura.service';

/** Lo que es cada registro, para la columna «Tipo». */
export function tipoDeRegistro(registro: RegistroFactura): string {
  if (registro.tipoRegistro === 'ANULACION') {
    return 'Anulación';
  }
  return registro.tipoFactura === 'R5' ? 'Rectificativa' : 'Factura';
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

  registros: RegistroFactura[] = [];
  cargando = true;
  hayMas = false;
  private pagina = 0;
  /** Factura que se está descargando: su botón no se pulsa dos veces. */
  descargando: number | null = null;
  comprobando = false;
  comprobacion: ComprobacionCadena | null = null;

  ngOnInit(): void {
    this.cargar(0);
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
