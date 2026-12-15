import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CorreoAjustesComponent } from './correo-ajustes.component';
import { CorreoService, type EstadoCorreo } from './correo.service';

describe('CorreoAjustesComponent', () => {
  const estado = (cambios: Partial<EstadoCorreo> = {}): EstadoCorreo => ({
    servidor: 'mailpit', puerto: 1025, real: false, cifrado: false, remitente: 'BarHub <no-responder@barhub.local>', ...cambios
  });

  function crear(e: EstadoCorreo, prueba: () => unknown) {
    TestBed.configureTestingModule({
      imports: [CorreoAjustesComponent],
      providers: [{ provide: CorreoService, useValue: { estado: () => of(e), prueba: vi.fn(prueba) } }]
    });
    const fixture = TestBed.createComponent(CorreoAjustesComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('avisa de que con Mailpit los correos no salen', () => {
    const fixture = crear(estado(), () => of({ enviadoA: 'a@b.es', real: false }));
    expect(fixture.nativeElement.querySelector('[data-testid="ajustes-correo-mailpit"]').textContent).toContain('se quedan en mailpit');
  });

  it('con un SMTP real dice cuál, y si va sin cifrar', () => {
    const fixture = crear(estado({ servidor: 'smtp.proveedor.es', puerto: 587, real: true }), () => of({}));
    const texto: string = fixture.nativeElement.textContent;
    expect(texto).toContain('smtp.proveedor.es');
    expect(texto).toContain('Van sin cifrar');
  });

  it('manda la prueba y enseña lo que contesta el servidor', () => {
    const fixture = crear(estado({ servidor: 'smtp.proveedor.es', real: true, cifrado: true }),
      () => of({ enviadoA: 'admin@barpepe.es', real: true }));
    fixture.componentInstance.probar();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="ajustes-correo-resultado"]').textContent)
      .toContain('Enviado a admin@barpepe.es: el servidor de correo lo ha aceptado');
  });

  it('si el servidor no la acepta, dice por qué', () => {
    const fixture = crear(estado(), () => throwError(() => new HttpErrorResponse({
      status: 502, error: { message: 'El servidor de correo no lo ha aceptado: 535 Authentication failed' }
    })));
    fixture.componentInstance.probar();
    fixture.detectChanges();
    expect(fixture.componentInstance.resultado()).toEqual({ ok: false, texto: 'El servidor de correo no lo ha aceptado: 535 Authentication failed' });
  });
});
