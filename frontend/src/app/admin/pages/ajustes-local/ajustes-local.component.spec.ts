import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { DialogService } from '../../../main/services/shared/services/dialog.service';
import { AjustesLocal, AjustesService } from '../../../services/ajustes.service';
import { AjustesLocalComponent } from './ajustes-local.component';

function ajustesDePrueba(cambios: Partial<AjustesLocal> = {}): AjustesLocal {
  return {
    nombre: 'Bar Pepe',
    presentacionEs: 'Tapas caseras.', presentacionPt: null, presentacionEn: null,
    horarioEs: 'L-D 9:00-23:00', horarioPt: null, horarioEn: null,
    direccion: 'Calle Mayor 1, 06001 Badajoz', enlaceMaps: null,
    telefono: '924 000 000', correo: null,
    instagram: null, facebook: null, tiktok: null, x: null,
    carrusel: true, pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: false,
    pagoEfectivo: true, cajaActiva: true, pantallaCocina: true, cuentasCliente: true,
    colorPrincipal: null, colorAcento: null, titular: null, nif: null,
    ...cambios
  };
}

describe('AjustesLocalComponent', () => {
  const leer = vi.fn();
  const guardar = vi.fn();
  const mostrarToast = vi.fn();

  function crear() {
    TestBed.configureTestingModule({
      imports: [AjustesLocalComponent],
      providers: [
        { provide: AjustesService, useValue: { leer, guardar } },
        { provide: DialogService, useValue: { mostrarToast } }
      ]
    });
    const fixture = TestBed.createComponent(AjustesLocalComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => [leer, guardar, mostrarToast].forEach(f => f.mockReset()));

  it('carga los ajustes en el formulario, con los vacíos como cadenas vacías', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    const fixture = crear();
    const valores = fixture.componentInstance.formulario.getRawValue();

    expect(valores.nombre).toBe('Bar Pepe');
    expect(valores.presentacionPt).toBe('');
    expect(valores.pedidoDomicilio).toBe(false);
    expect((fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('#aj-nombre')?.value).toBe('Bar Pepe');
  });

  it('al guardar envía los vacíos como null y avisa', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    fixture.componentInstance.formulario.patchValue({ nombre: 'Bar Nuevo', telefono: '' });

    fixture.componentInstance.guardar();

    const enviado: AjustesLocal = guardar.mock.calls[0][0];
    expect(enviado.nombre).toBe('Bar Nuevo');
    expect(enviado.telefono).toBeNull();
    expect(enviado.presentacionPt).toBeNull();
    expect(enviado.cajaActiva).toBe(true);
    expect(mostrarToast).toHaveBeenCalledWith('Ajustes del local guardados.');
  });

  it('no envía nada si falta algo obligatorio, un color no vale o no hay forma de pedir', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    const fixture = crear();
    const componente = fixture.componentInstance;

    componente.formulario.patchValue({ nombre: '' });
    componente.guardar();
    componente.formulario.patchValue({ nombre: 'Bar Pepe', colorPrincipal: 'rojo' });
    componente.guardar();
    componente.formulario.patchValue({ colorPrincipal: '', pedidoEnMesa: false, pedidoRecoger: false });
    componente.guardar();

    expect(guardar).not.toHaveBeenCalled();
    expect(componente.sinFormaDePedir).toBe(true);
    expect(componente.errores.length).toBe(1);
  });

  it('enseña los motivos que da el servidor', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    guardar.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 400, error: { errores: ['El enlace de Instagram tiene que ser un enlace https de instagram.com.'] }
    })));
    const fixture = crear();

    fixture.componentInstance.guardar();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('El enlace de Instagram tiene que ser');
    expect(fixture.componentInstance.guardando).toBe(false);
  });

  it('si no se pueden cargar, lo dice', () => {
    leer.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
    const fixture = crear();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No se pudieron cargar los ajustes');
  });
});
