import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DeclaracionResponsableComponent } from './declaracion-responsable.component';
import { type DeclaracionResponsable, FacturaService } from './factura.service';

const DECLARACION: DeclaracionResponsable = {
  nombreSistema: 'BarHub', idSistema: 'BH', version: '2.3.0', fabricanteNombre: 'Ana Pérez', fabricanteNif: '12345678Z',
  fabricanteDireccion: '', lugar: 'Madrid', fecha: '1 de enero de 2027', completa: false
};

describe('DeclaracionResponsableComponent', () => {
  function crear(sistema: () => unknown) {
    TestBed.configureTestingModule({
      declarations: [DeclaracionResponsableComponent],
      providers: [
        provideRouter([]),
        { provide: FacturaService, useValue: { sistema } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: () => undefined } }
      ]
    });
    const fixture = TestBed.createComponent(DeclaracionResponsableComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('enseña el sistema, la versión y quién la firma, y avisa si falta algo', () => {
    const fixture = crear(() => of(DECLARACION));
    const texto: string = fixture.nativeElement.textContent;
    expect(texto).toContain('BarHub');
    expect(texto).toContain('2.3.0');
    expect(texto).toContain('Ana Pérez');
    expect(texto).toContain('(sin configurar)');
    expect(texto).toContain('Real Decreto 1007/2023');
    expect(fixture.nativeElement.querySelector('[data-testid="declaracion-incompleta"]')).not.toBeNull();
  });

  it('si no se puede cargar, lo dice', () => {
    const fixture = crear(() => throwError(() => new Error('500')));
    expect(fixture.nativeElement.textContent).toContain('No se pudo cargar la declaración responsable');
  });
});
