import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError, type Observable } from 'rxjs';
import { AccesoAjustesComponent } from './acceso-ajustes.component';
import { AccesoService, type AccesoPersonal } from './acceso.service';

describe('AccesoAjustesComponent', () => {
  function crear(obligatoria: boolean, guardar: (a: AccesoPersonal) => Observable<AccesoPersonal>) {
    const servicio = { leer: () => of({ dosPasosObligatoria: obligatoria }), guardar: vi.fn(guardar) };
    TestBed.configureTestingModule({
      imports: [AccesoAjustesComponent],
      providers: [{ provide: AccesoService, useValue: servicio }]
    });
    const fixture = TestBed.createComponent(AccesoAjustesComponent);
    fixture.detectChanges();
    const casilla: HTMLInputElement = fixture.nativeElement.querySelector('#aj-dosPasos');
    return { fixture, servicio, casilla };
  }

  it('al desmarcarla la guarda como opcional y lo explica', () => {
    const { fixture, servicio, casilla } = crear(true, a => of(a));
    expect(casilla.checked).toBe(true);
    casilla.click();
    fixture.detectChanges();
    expect(servicio.guardar).toHaveBeenCalledWith({ dosPasosObligatoria: false });
    expect(casilla.checked).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('es opcional para el personal');
    expect(fixture.nativeElement.textContent).toContain('entra solo con su contraseña');
  });

  it('si el servidor falla, la casilla vuelve a como estaba y lo dice', () => {
    const { fixture, casilla } = crear(true, () => throwError(() => new HttpErrorResponse({ status: 500 })));
    casilla.click();
    fixture.detectChanges();
    expect(casilla.checked).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('No se pudo guardar');
  });

  it('si cancela confirmar su identidad, vuelve a como estaba sin mensaje de error', () => {
    const { fixture, casilla } = crear(false, () => throwError(() => new HttpErrorResponse({
      status: 403, error: { code: 'REAUTENTICACION_REQUERIDA' }
    })));
    casilla.click();
    fixture.detectChanges();
    expect(casilla.checked).toBe(false);
    expect(fixture.componentInstance.mensaje()).toBeNull();
  });

  it('si no se puede leer, no enseña la casilla', () => {
    TestBed.configureTestingModule({
      imports: [AccesoAjustesComponent],
      providers: [{ provide: AccesoService, useValue: { leer: () => throwError(() => new Error('sin red')) } }]
    });
    const fixture = TestBed.createComponent(AccesoAjustesComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#aj-dosPasos')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('No se pudo leer');
  });
});
