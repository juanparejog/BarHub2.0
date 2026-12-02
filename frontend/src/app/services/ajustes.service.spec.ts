import { vi } from 'vitest';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { AjustesLocal, AjustesService, contraste, enlaceMapa, fotosCarrusel, redesSociales, textoEnIdioma } from './ajustes.service';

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

describe('ajustes del local', () => {
  it('cada texto sale en su idioma y, si falta, en español', () => {
    const a = ajustesDePrueba();
    expect(textoEnIdioma(a, 'presentacion', 'pt')).toBe('Tapas caseiras.');
    expect(textoEnIdioma(a, 'presentacion', 'en')).toBe('Tapas caseras.');
    expect(textoEnIdioma(a, 'horario', 'pt')).toBe('L-D 9:00-23:00');
    expect(textoEnIdioma(a, 'horario', 'en')).toBe('Mon-Sun 9:00-23:00');
  });

  it('solo salen las redes que tiene, en orden fijo', () => {
    expect(redesSociales(ajustesDePrueba()).map(r => r.nombre)).toEqual(['Instagram', 'X']);
    expect(redesSociales(ajustesDePrueba({ instagram: null, x: null }))).toEqual([]);
  });

  it('el mapa usa su enlace o, si no hay, busca la dirección', () => {
    expect(enlaceMapa(ajustesDePrueba({ enlaceMaps: 'https://maps.app.goo.gl/abc' }))).toBe('https://maps.app.goo.gl/abc');
    expect(enlaceMapa(ajustesDePrueba())).toBe(
      'https://www.google.com/maps/search/?api=1&query=Calle%20Mayor%201%2C%2006001%20Badajoz');
  });
});

describe('imágenes del local', () => {
  it('el carrusel usa las fotos subidas, en orden y saltando los huecos vacíos', () => {
    expect(fotosCarrusel(ajustesDePrueba())).toEqual([]);
    expect(fotosCarrusel(ajustesDePrueba({ fotoCarrusel1: 'a.jpg', fotoCarrusel3: 'c.webp' })))
      .toEqual(['assets/images/local/a.jpg', 'assets/images/local/c.webp']);
  });
});

describe('contraste entre colores', () => {
  it('calcula el contraste como WCAG', () => {
    expect(contraste('#ffffff', '#000000')).toBeCloseTo(21, 1);
    expect(contraste('#0a2342', '#ffffff')).toBeGreaterThan(14);
    expect(contraste('#ffff00', '#ffffff')).toBeLessThan(1.1);
    expect(contraste('#ffffff', '#0a2342')).toBeCloseTo(contraste('#0a2342', '#ffffff'), 5);
  });
});

describe('AjustesService', () => {
  let servicio: AjustesService;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(AjustesService);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('los pide una sola vez y los comparte', () => {
    servicio.cargar();
    servicio.cargar();
    backend.expectOne(r => r.method === 'GET' && r.url.endsWith('/ajustes')).flush(ajustesDePrueba());
    expect(servicio.ajustes()?.nombre).toBe('Bar Pepe');
  });

  it('si fallan, se pueden volver a pedir', () => {
    servicio.cargar();
    backend.expectOne(r => r.url.endsWith('/ajustes')).flush(null, { status: 500, statusText: 'Error' });
    expect(servicio.ajustes()).toBeNull();
    servicio.cargar();
    backend.expectOne(r => r.url.endsWith('/ajustes')).flush(ajustesDePrueba());
    expect(servicio.ajustes()?.nombre).toBe('Bar Pepe');
  });

  it('obtener espera a la misma petición y, una vez leídos, los da sin volver a pedirlos', () => {
    const recibidos: string[] = [];
    servicio.obtener().subscribe(a => recibidos.push(a.nombre));
    servicio.obtener().subscribe(a => recibidos.push(a.nombre));
    backend.expectOne(r => r.url.endsWith('/ajustes')).flush(ajustesDePrueba());
    servicio.obtener().subscribe(a => recibidos.push(a.nombre));
    expect(recibidos).toEqual(['Bar Pepe', 'Bar Pepe', 'Bar Pepe']);
  });

  it('pone los colores del local en toda la web y, sin colores, deja los de serie', () => {
    const raiz = document.documentElement.style;
    const poner = vi.spyOn(raiz, 'setProperty');
    const quitar = vi.spyOn(raiz, 'removeProperty');
    servicio.cargar();
    backend.expectOne(r => r.url.endsWith('/ajustes')).flush(ajustesDePrueba({ colorPrincipal: '#7a1f2b', colorAcento: '#f0c040' }));
    expect(poner).toHaveBeenCalledWith('--brand-blue', '#7a1f2b');
    expect(poner).toHaveBeenCalledWith('--brand-accent', '#f0c040');

    servicio.guardar(ajustesDePrueba()).subscribe();
    backend.expectOne(r => r.method === 'PUT').flush(ajustesDePrueba());
    expect(quitar).toHaveBeenCalledWith('--brand-blue');
    expect(quitar).toHaveBeenCalledWith('--brand-accent');
    vi.restoreAllMocks();
  });

  it('al guardar, la copia compartida pasa a ser la guardada', () => {
    servicio.guardar(ajustesDePrueba({ nombre: 'Bar Nuevo' })).subscribe();
    const peticion = backend.expectOne(r => r.method === 'PUT' && r.url.endsWith('/ajustes'));
    expect(peticion.request.body.nombre).toBe('Bar Nuevo');
    peticion.flush(ajustesDePrueba({ nombre: 'Bar Nuevo' }));
    expect(servicio.ajustes()?.nombre).toBe('Bar Nuevo');
  });

  it('sube y quita imágenes del local, y la copia compartida queda al día', () => {
    servicio.subirImagen('logo', new File([new Uint8Array([1])], 'logo.png', { type: 'image/png' })).subscribe();
    const subida = backend.expectOne(r => r.method === 'POST' && r.url.endsWith('/ajustes/imagenes/logo'));
    expect(subida.request.body instanceof FormData).toBe(true);
    expect((subida.request.body as FormData).get('file')).toBeTruthy();
    subida.flush(ajustesDePrueba({ logo: 'logo-1234abcd.png' }));
    expect(servicio.ajustes()?.logo).toBe('logo-1234abcd.png');

    servicio.quitarImagen('logo').subscribe();
    backend.expectOne(r => r.method === 'DELETE' && r.url.endsWith('/ajustes/imagenes/logo')).flush(ajustesDePrueba());
    expect(servicio.ajustes()?.logo).toBeUndefined();
  });
});
