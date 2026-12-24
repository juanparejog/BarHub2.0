import { Type, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { AjustesLocal, AjustesService } from '../../services/ajustes.service';
import { TraducirPipe } from '../../shared/i18n/traducir.pipe';
import { PoliticaPrivacidadComponent } from '../politica-privacidad/politica-privacidad.component';
import { TerminosCondicionesComponent } from '../terminos-condiciones/terminos-condiciones.component';
import { ContactoComponent } from './contacto.component';

function ajustesDePrueba(cambios: Partial<AjustesLocal> = {}): AjustesLocal {
  return {
    nombre: 'Bar Pepe',
    presentacionEs: 'Tapas caseras.', presentacionPt: null, presentacionEn: null,
    horarioEs: 'L-D 9:00-23:00', horarioPt: null, horarioEn: null,
    direccion: 'Calle Mayor 1, 06001 Badajoz', enlaceMaps: null,
    telefono: '924 000 000', correo: 'hola@barpepe.es',
    instagram: null, facebook: null, tiktok: null, x: null,
    carrusel: true, pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: false,
    pagoEfectivo: true, cajaActiva: true, pantallaCocina: true, cuentasCliente: true,
    colorPrincipal: null, colorAcento: null, titular: 'Pepe Pérez', nif: '12345678Z',
    ...cambios
  };
}

describe('Contacto y aviso legal con los datos del local', () => {
  const ajustes = signal<AjustesLocal | null>(null);

  function crear<T>(componente: Type<T>, valor: AjustesLocal): HTMLElement {
    ajustes.set(valor);
    TestBed.configureTestingModule({
      declarations: [ContactoComponent, TerminosCondicionesComponent, PoliticaPrivacidadComponent],
      imports: [TraducirPipe],
      providers: [{ provide: AjustesService, useValue: { ajustes, cargar: () => undefined } }]
    });
    const fixture = TestBed.createComponent(componente);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('el contacto muestra el nombre, la dirección, el teléfono y el correo del local', () => {
    const pagina = crear(ContactoComponent, ajustesDePrueba());
    expect(pagina.textContent).toContain('Bar Pepe');
    expect(pagina.textContent).toContain('Calle Mayor 1, 06001 Badajoz');
    expect(pagina.querySelector('a[href="tel:924000000"]')?.textContent).toContain('924 000 000');
    expect(pagina.querySelector('a[href="mailto:hola@barpepe.es"]')).not.toBeNull();
  });

  it('sin teléfono ni correo, el contacto no los enseña', () => {
    const pagina = crear(ContactoComponent, ajustesDePrueba({ telefono: null, correo: null }));
    expect(pagina.querySelector('a[href^="tel:"]')).toBeNull();
    expect(pagina.querySelector('a[href^="mailto:hola"]')).toBeNull();
  });

  it('el aviso legal identifica al local, su titular y su NIF', () => {
    const pagina = crear(TerminosCondicionesComponent, ajustesDePrueba());
    expect(pagina.textContent).toContain('Bar Pepe');
    expect(pagina.textContent).toContain('Pepe Pérez');
    expect(pagina.textContent).toContain('12345678Z');
    expect(pagina.textContent).toContain('Calle Mayor 1, 06001 Badajoz');
    expect(pagina.querySelector('a[href="mailto:hola@barpepe.es"]')).not.toBeNull();
  });

  it('la política de privacidad pone al titular del local como responsable, con su NIF y su correo', () => {
    const pagina = crear(PoliticaPrivacidadComponent, ajustesDePrueba());
    expect(pagina.querySelector('.value.highlight')?.textContent).toBe('Pepe Pérez');
    expect(pagina.textContent).toContain('12345678Z');
    expect(pagina.textContent).toContain('Calle Mayor 1, 06001 Badajoz');
    expect(pagina.querySelectorAll('a[href="mailto:hola@barpepe.es"]')).toHaveLength(2);
  });

  it('sin titular ni correo, el responsable es el local y los derechos se piden en su dirección', () => {
    const pagina = crear(PoliticaPrivacidadComponent, ajustesDePrueba({ titular: null, nif: null, correo: null }));
    expect(pagina.querySelector('.value.highlight')?.textContent).toBe('Bar Pepe');
    expect(pagina.querySelector('a[href^="mailto:"]')).toBeNull();
    expect(pagina.querySelector('.action-box')?.textContent).toContain('Bar Pepe, Calle Mayor 1, 06001 Badajoz');
  });

  it('ninguna página legal lleva correos fijos de BarHub', () => {
    for (const pagina of [ContactoComponent, TerminosCondicionesComponent, PoliticaPrivacidadComponent]) {
      TestBed.resetTestingModule();
      expect(crear(pagina as Type<unknown>, ajustesDePrueba()).innerHTML).not.toContain('@barhub.com');
    }
  });
});
