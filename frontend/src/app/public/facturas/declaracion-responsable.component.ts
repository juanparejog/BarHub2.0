import { ChangeDetectionStrategy, ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { type DeclaracionResponsable, FacturaService } from './factura.service';

/**
 * Declaración responsable del fabricante de BarHub como sistema informático de facturación (art. 13 del
 * RD 1007/2023 y Orden HAC/1177/2024): qué sistema y versión es, cómo funciona y quién responde de que
 * cumple. Tiene que poder leerse dentro del propio sistema; los datos del fabricante vienen del servidor.
 */
@Component({
  selector: 'app-declaracion-responsable',
  templateUrl: './declaracion-responsable.component.html',
  styleUrls: ['./facturas.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager,
  standalone: false
})
export class DeclaracionResponsableComponent implements OnInit {
  private readonly facturas = inject(FacturaService);
  private readonly cdr = inject(ChangeDetectorRef);

  declaracion: DeclaracionResponsable | null = null;
  error = false;

  ngOnInit(): void {
    this.facturas.sistema().subscribe({
      next: declaracion => {
        this.declaracion = declaracion;
        this.cdr.markForCheck();
      },
      error: () => {
        this.error = true;
        this.cdr.markForCheck();
      }
    });
  }

  /** Un dato que falta en la configuración se ve como tal, sin dejar un hueco. */
  dato(valor: string | null | undefined): string {
    return valor?.trim() ? valor : '(sin configurar)';
  }

  imprimir(): void {
    window.print();
  }
}
