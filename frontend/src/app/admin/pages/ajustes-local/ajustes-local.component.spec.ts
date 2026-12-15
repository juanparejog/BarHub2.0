import { CorreoService } from './correo.service';
import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { DialogService } from '../../../main/services/shared/services/dialog.service';
import { AjustesLocal, AjustesService } from '../../../services/ajustes.service';
import { DisponibilidadService } from '../../../services/disponibilidad.service';
import { AjustesLocalComponent, franjasDelDia, leerCodigosPostales, leerImporte } from './ajustes-local.component';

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
  const subirImagen = vi.fn();
  const quitarImagen = vi.fn();

  function crear() {
    TestBed.configureTestingModule({
      imports: [AjustesLocalComponent],
      providers: [
        { provide: AjustesService, useValue: { leer, guardar, subirImagen, quitarImagen } },
        { provide: DialogService, useValue: { mostrarToast } },
        { provide: DisponibilidadService, useValue: { estados: () => of([]) } },
        { provide: CorreoService, useValue: { estado: () => of(null), prueba: () => of(null) } }
      ]
    });
    const fixture = TestBed.createComponent(AjustesLocalComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => [leer, guardar, mostrarToast, subirImagen, quitarImagen].forEach(f => f.mockReset()));

  it('carga los ajustes en el formulario, con los vacíos como cadenas vacías', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    const fixture = crear();
    const valores = fixture.componentInstance.formulario.getRawValue();

    expect(valores.nombre).toBe('Bar Pepe');
    expect(valores.presentacionPt).toBe('');
    expect(valores.pedidoDomicilio).toBe(false);
    expect((fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('#aj-nombre')?.value).toBe('Bar Pepe');
  });

  it('carga y guarda el horario de pedidos, los tiempos y la zona de reparto', () => {
    const horario = [[{ desde: '13:00', hasta: '16:00' }, { desde: '20:00', hasta: '23:30' }], [], [], [], [], [], []];
    leer.mockReturnValue(of(ajustesDePrueba({
      pedidoDomicilio: true, horarioPedidos: horario, cierreAntesMinutos: 30, minutosRecoger: 25,
      codigosPostales: ['06001', '06002']
    })));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const componente = fixture.componentInstance;

    expect(componente.formulario.controls.horarioActivo.value).toBe(true);
    expect(componente.formulario.controls.horario.at(0).getRawValue())
      .toEqual({ desde1: '13:00', hasta1: '16:00', desde2: '20:00', hasta2: '23:30' });
    expect(componente.formulario.controls.codigosPostales.value).toBe('06001, 06002');

    componente.copiarLunes();
    componente.formulario.patchValue({ codigosPostales: '06011 06001,06001' });
    componente.guardar();

    const enviado: AjustesLocal = guardar.mock.calls[0][0];
    expect(enviado.horarioPedidos).toHaveLength(7);
    expect(enviado.horarioPedidos?.[6]).toEqual(horario[0]);
    expect(enviado.cierreAntesMinutos).toBe(30);
    expect(enviado.minutosRecoger).toBe(25);
    expect(enviado.codigosPostales).toEqual(['06001', '06011']);
    expect(Object.keys(enviado)).not.toContain('horarioActivo');
  });

  it('sin horario de pedidos envía null, y un código postal que no son cinco cifras no se envía', () => {
    leer.mockReturnValue(of(ajustesDePrueba({ pedidoDomicilio: true })));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const componente = fixture.componentInstance;

    componente.formulario.patchValue({ codigosPostales: '06001, Badajoz' });
    componente.guardar();
    expect(guardar).not.toHaveBeenCalled();

    componente.formulario.patchValue({ codigosPostales: '' });
    componente.guardar();
    expect(guardar.mock.calls[0][0].horarioPedidos).toBeNull();
    expect(guardar.mock.calls[0][0].codigosPostales).toEqual([]);
  });

  it('lee los códigos postales y las franjas de un día', () => {
    expect(leerCodigosPostales(' 06002;06001\n06002 ')).toEqual(['06001', '06002']);
    expect(leerCodigosPostales('')).toEqual([]);
    expect(franjasDelDia({ desde1: '13:00', hasta1: '16:00', desde2: '', hasta2: '' })).toEqual([{ desde: '13:00', hasta: '16:00' }]);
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
    expect(componente.errores).toHaveLength(1);
  });

  it('el pedido mínimo a domicilio se escribe con coma y se envía como número; vacío o 0 es sin mínimo', () => {
    leer.mockReturnValue(of(ajustesDePrueba({ pedidoDomicilio: true, domicilioMinimo: 10, domicilioExigeComida: true })));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const componente = fixture.componentInstance;

    expect(componente.formulario.controls.domicilioMinimo.value).toBe('10,00');
    expect(componente.formulario.controls.domicilioExigeComida.value).toBe(true);
    expect((fixture.nativeElement as HTMLElement).querySelector('#aj-domicilioMinimo')).not.toBeNull();

    componente.formulario.patchValue({ domicilioMinimo: '12,5' });
    componente.guardar();
    expect(guardar.mock.calls[0][0].domicilioMinimo).toBe(12.5);
    expect(guardar.mock.calls[0][0].domicilioExigeComida).toBe(true);

    componente.formulario.patchValue({ domicilioMinimo: '' });
    componente.guardar();
    expect(guardar.mock.calls[1][0].domicilioMinimo).toBeNull();

    for (const malo of ['600', '10,555', 'diez', '-5']) {
      componente.formulario.patchValue({ domicilioMinimo: malo });
      componente.guardar();
    }
    expect(guardar).toHaveBeenCalledTimes(2);

    expect(leerImporte('0')).toBeNull();
    expect(leerImporte(' 9.90 ')).toBe(9.9);
  });

  it('sin pedidos a domicilio no enseña sus condiciones', () => {
    leer.mockReturnValue(of(ajustesDePrueba({ pedidoDomicilio: false })));
    const fixture = crear();

    expect((fixture.nativeElement as HTMLElement).querySelector('#aj-domicilioMinimo')).toBeNull();
    expect(fixture.componentInstance.formulario.controls.domicilioMinimo.value).toBe('');
    expect(fixture.componentInstance.formulario.controls.domicilioExigeComida.value).toBe(false);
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

  it('avisa si los colores se van a leer mal, sin impedir guardar', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    const fixture = crear();
    const componente = fixture.componentInstance;

    componente.formulario.patchValue({ colorPrincipal: '#0a2342', colorAcento: '#7da7d9' });
    expect(componente.avisosColor).toEqual([]);

    componente.formulario.patchValue({ colorPrincipal: '#ffe066', colorAcento: '#ffd700' });
    expect(componente.avisosColor).toHaveLength(2);
    expect(componente.avisosColor[0]).toContain('4,5:1');

    componente.formulario.patchValue({ colorPrincipal: 'rojo', colorAcento: '' });
    expect(componente.avisosColor).toEqual([]);
  });

  it('sube una imagen, la enseña como del local y se puede quitar', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    subirImagen.mockReturnValue(of(ajustesDePrueba({ logo: 'logo-1234abcd.png' })));
    quitarImagen.mockReturnValue(of(ajustesDePrueba()));
    const fixture = crear();
    const componente = fixture.componentInstance;
    const fichero = new File([new Uint8Array([1])], 'logo.png', { type: 'image/png' });

    componente.subirImagen('logo', { target: { files: [fichero], value: 'logo.png' } } as unknown as Event);
    expect(subirImagen).toHaveBeenCalledWith('logo', fichero);
    expect(componente.imagen('logo', 'assets/images/logo.png')).toBe('assets/images/local/logo-1234abcd.png');
    expect(componente.tieneImagen('logo')).toBe(true);

    componente.quitarImagen('logo');
    expect(componente.imagen('logo', 'assets/images/logo.png')).toBe('assets/images/logo.png');
  });

  it('no sube ficheros que no son imágenes y enseña el motivo del servidor', () => {
    leer.mockReturnValue(of(ajustesDePrueba()));
    subirImagen.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 400, error: { message: 'El archivo no es una imagen valida' }
    })));
    const fixture = crear();
    const componente = fixture.componentInstance;

    componente.subirImagen('logo', { target: { files: [new File(['x'], 'a.svg', { type: 'image/svg+xml' })], value: '' } } as unknown as Event);
    expect(subirImagen).not.toHaveBeenCalled();
    expect(componente.errorImagen).toContain('jpg, png o webp');

    componente.subirImagen('logo', { target: { files: [new File(['x'], 'a.png', { type: 'image/png' })], value: '' } } as unknown as Event);
    expect(componente.errorImagen).toBe('El archivo no es una imagen valida');
  });

  it('la cuenta por comensal se apaga y se bloquea sin pedidos en mesa, y se envía apagada', () => {
    leer.mockReturnValue(of(ajustesDePrueba({ pedidoEnMesa: false, cuentaPorComensal: true })));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const formulario = fixture.componentInstance.formulario;

    expect(formulario.controls.cuentaPorComensal.disabled).toBe(true);
    expect(formulario.controls.cuentaPorComensal.value).toBe(false);
    fixture.componentInstance.guardar();
    expect(guardar.mock.calls[0][0].cuentaPorComensal).toBe(false);

    formulario.controls.pedidoEnMesa.setValue(true);
    expect(formulario.controls.cuentaPorComensal.enabled).toBe(true);
  });

  it('el stock de productos empieza apagado si no llega y se envía como está', () => {
    leer.mockReturnValue(of(ajustesDePrueba({})));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const formulario = fixture.componentInstance.formulario;

    expect(formulario.controls.stockProductos.value).toBe(false);
    formulario.controls.stockProductos.setValue(true);
    fixture.componentInstance.guardar();
    expect(guardar.mock.calls[0][0].stockProductos).toBe(true);
  });

  it('los ingredientes necesitan el stock: sin él se apagan y no se pueden encender', () => {
    leer.mockReturnValue(of(ajustesDePrueba({ stockProductos: true, ingredientesProveedores: true })));
    guardar.mockImplementation((a: AjustesLocal) => of(a));
    const fixture = crear();
    const formulario = fixture.componentInstance.formulario;

    expect(formulario.controls.ingredientesProveedores.value).toBe(true);
    expect(formulario.controls.ingredientesProveedores.enabled).toBe(true);
    formulario.controls.stockProductos.setValue(false);
    expect(formulario.controls.ingredientesProveedores.value).toBe(false);
    expect(formulario.controls.ingredientesProveedores.disabled).toBe(true);
    fixture.componentInstance.guardar();
    expect(guardar.mock.calls[0][0].ingredientesProveedores).toBe(false);
    formulario.controls.stockProductos.setValue(true);
    expect(formulario.controls.ingredientesProveedores.enabled).toBe(true);
  });
});
