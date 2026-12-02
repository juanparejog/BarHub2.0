import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AuthService } from '../../auth/auth.service';
import { AjustesLocal, AjustesService } from '../../services/ajustes.service';
import { IdiomaService } from '../../shared/i18n/idioma.service';
import { TraducirPipe } from '../../shared/i18n/traducir.pipe';
import { HomeComponent } from './home.component';

function ajustesDePrueba(cambios: Partial<AjustesLocal> = {}): AjustesLocal {
  return {
    nombre: 'Bar Pepe',
    presentacionEs: 'Tapas caseras.', presentacionPt: 'Tapas caseiras.', presentacionEn: null,
    horarioEs: 'L-D 9:00-23:00', horarioPt: null, horarioEn: 'Mon-Sun 9:00-23:00',
    direccion: 'Calle Mayor 1, 06001 Badajoz', enlaceMaps: null,
    telefono: '924 000 000', correo: null,
    instagram: 'https://www.instagram.com/barpepe', facebook: null, tiktok: null, x: 'https://x.com/barpepe',
    carrusel: true, pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: false,
    pagoEfectivo: true, cajaActiva: true, pantallaCocina: true, cuentasCliente: true,
    colorPrincipal: null, colorAcento: null, titular: null, nif: null,
    ...cambios
  };
}

describe('HomeComponent', () => {
  const ajustes = signal<AjustesLocal | null>(null);

  function crear(valor: AjustesLocal | null): ComponentFixture<HomeComponent> {
    ajustes.set(valor);
    TestBed.configureTestingModule({
      declarations: [HomeComponent],
      imports: [TraducirPipe],
      providers: [
        { provide: AjustesService, useValue: { ajustes, cargar: () => undefined } },
        { provide: AuthService, useValue: { isAuthenticated$: of(false) } }
      ]
    });
    const fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    return fixture;
  }

  const texto = (fixture: ComponentFixture<HomeComponent>) => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const buscar = (fixture: ComponentFixture<HomeComponent>, selector: string) =>
    (fixture.nativeElement as HTMLElement).querySelector(selector);

  it('muestra los datos del local: nombre, presentación, horario, teléfono, redes y mapa', () => {
    const fixture = crear(ajustesDePrueba());

    expect(buscar(fixture, 'h1')?.textContent).toContain('Bar Pepe');
    expect(texto(fixture)).toContain('Tapas caseras.');
    expect(texto(fixture)).toContain('L-D 9:00-23:00');
    expect(texto(fixture)).toContain('Calle Mayor 1, 06001 Badajoz');
    expect(buscar(fixture, 'a[href="tel:924000000"]')).not.toBeNull();
    expect(buscar(fixture, 'a[aria-label="Instagram"]')?.getAttribute('href')).toBe('https://www.instagram.com/barpepe');
    expect(buscar(fixture, 'a[aria-label="X"]')?.getAttribute('rel')).toContain('noopener');
    expect(buscar(fixture, '.map-enlace a')?.getAttribute('href')).toContain('https://www.google.com/maps/search/');
    expect(buscar(fixture, '#barCarousel')).not.toBeNull();
    expect(buscar(fixture, 'a[routerLink="/auth/register"]')).not.toBeNull();
  });

  it('sin carrusel, sin teléfono, sin redes y sin cuentas de cliente, no salen', () => {
    const fixture = crear(ajustesDePrueba({
      carrusel: false, telefono: null, instagram: null, x: null, cuentasCliente: false
    }));

    expect(buscar(fixture, '#barCarousel')).toBeNull();
    expect(buscar(fixture, 'a[href^="tel:"]')).toBeNull();
    expect(buscar(fixture, '.home-bar-redes')).toBeNull();
    expect(buscar(fixture, 'a[routerLink="/auth/register"]')).toBeNull();
  });

  it('mientras llegan los ajustes no enseña datos de ningún bar', () => {
    const fixture = crear(null);
    expect(buscar(fixture, 'h1')?.textContent?.trim()).toBe('');
    expect(buscar(fixture, '#barCarousel')).toBeNull();
  });

  it('en portugués usa sus textos y, si faltan, los españoles', () => {
    const fixture = crear(ajustesDePrueba());
    TestBed.inject(IdiomaService).cambiar('pt');
    fixture.detectChanges();

    expect(texto(fixture)).toContain('Tapas caseiras.');
    expect(texto(fixture)).toContain('L-D 9:00-23:00');
  });

  it('con imágenes del local usa su logo, sus fotos del carrusel y la de su interior', () => {
    const fixture = crear(ajustesDePrueba({ logo: 'logo-1.png', fotoCarrusel2: 'carrusel2-1.jpg', fotoInterior: 'interior-1.webp' }));

    expect(buscar(fixture, '.home-bar-logo')?.getAttribute('src')).toBe('assets/images/local/logo-1.png');
    const fotos = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.carousel-img'));
    expect(fotos.map(f => f.getAttribute('src'))).toEqual(['assets/images/local/carrusel2-1.jpg']);
    expect(buscar(fixture, 'img[src="assets/images/local/interior-1.webp"]')).not.toBeNull();
    expect(buscar(fixture, '.img-overlay-tag')).toBeNull();
  });
});
