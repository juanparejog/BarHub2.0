import { TestBed } from '@angular/core/testing';

import { Plano } from '../../../shared/plano/plano';
import { SalaPlanoComponent, describirMesa, duracion, duracionCorta, minutosAbierta } from './sala-plano.component';

const PLANO: Plano = {
  version: 'v1',
  zonas: [
    { id: 1, clave: '1', nombre: 'Planta 1', orden: 0, ancho: 12, alto: 8, tipo: 'INTERIOR' },
    { id: 2, clave: '2', nombre: 'Terraza 1', orden: 1, ancho: 10, alto: 6, tipo: 'TERRAZA' }
  ],
  elementos: [{ id: 1, zona: '1', tipo: 'BARRA', x: 0, y: 0, ancho: 6, alto: 1, giro: 0 }],
  mesas: [
    { id: 3, numero: 7, zona: '1', x: 0, y: 2, ancho: 2, alto: 2, forma: 'REDONDA', giro: 0, plazas: 2 },
    { id: 4, numero: 8, zona: '1', x: 4, y: 2, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 },
    { id: 5, numero: 9, zona: '2', x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 },
    { id: 6, numero: 10, zona: null, x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 }
  ]
};

const MESAS = [
  { id: 3, numero: 7, codigoqr: 'QR003', estado: 'ocupada' },
  { id: 4, numero: 8, codigoqr: 'QR004', estado: 'reservada', nota_reserva: 'García, 21:30' },
  { id: 5, numero: 9, codigoqr: 'QR005', estado: 'disponible' },
  { id: 6, numero: 10, codigoqr: 'QR006', estado: 'disponible' }
];

const AHORA = new Date(2026, 11, 12, 22, 20).getTime();
const INFO = { 3: { abiertaEn: '2026-12-12T21:00:00', total: 24.5, preparados: 1 } };

/** La sala en plano: cada mesa en su zona, con su estado, y lo que se lee de ella. */
describe('SalaPlanoComponent', () => {
  function crear() {
    TestBed.configureTestingModule({ imports: [SalaPlanoComponent] });
    const fixture = TestBed.createComponent(SalaPlanoComponent);
    fixture.componentRef.setInput('plano', PLANO);
    fixture.componentRef.setInput('mesas', MESAS);
    fixture.componentRef.setInput('info', INFO);
    fixture.componentRef.setInput('ahora', AHORA);
    fixture.detectChanges();
    return fixture;
  }

  it('cuenta el tiempo de la cuenta en minutos y horas', () => {
    expect(minutosAbierta('2026-12-12T21:00:00', AHORA)).toBe(80);
    expect(duracion(35)).toBe('35 min');
    expect(duracion(80)).toBe('1 h 20 min');
    expect(duracion(120)).toBe('2 h');
    expect(duracionCorta(35)).toBe('35 min');
    expect(duracionCorta(65)).toBe('1h 05');
    expect(duracionCorta(120)).toBe('2h');
  });

  it('describe cada mesa para el lector de pantalla', () => {
    expect(describirMesa(MESAS[0], INFO[3], AHORA))
      .toBe('Mesa 7, Ocupada, abierta hace 1 h 20 min, 24,50 €, 1 pedido preparado sin servir');
    expect(describirMesa(MESAS[1], null, AHORA)).toBe('Mesa 8, Reservada, reserva: García, 21:30');
  });

  it('empieza en el mapa general: todas las zonas con sus mesas, sus sillas, su estado y lo preparado', () => {
    const fixture = crear();
    const html = fixture.nativeElement as HTMLElement;

    expect(html.querySelectorAll('[data-testid="plano-sala"]')).toHaveLength(2);
    expect(html.querySelector('[data-zona="Terraza 1"] .zona-marco')?.getAttribute('data-tipo')).toBe('TERRAZA');
    expect(html.querySelector('[data-zona="Planta 1"] .zona-titulo')?.textContent).toContain('PLANTA 1');

    const siete = html.querySelector('[data-testid="mesa-plano-7"]')!;
    expect(siete.getAttribute('data-estado')).toBe('ocupada');
    expect(siete.querySelector('ellipse')).not.toBeNull();
    expect(siete.querySelectorAll('.silla')).toHaveLength(2);
    expect(siete.querySelector('.mesa-detalle')?.textContent).toBe('1h 20');
    expect(siete.textContent).toContain('1 h 20 min');
    expect(siete.querySelector('.marca-preparado')).not.toBeNull();
    expect(html.querySelector('[data-testid="mesa-plano-8"] .mesa-detalle')?.textContent).toBe('García,…');
    expect(html.querySelector('[data-testid="mesa-plano-8"]')?.querySelectorAll('.silla')).toHaveLength(4);
    expect(html.querySelector('[data-testid="mesa-plano-9"]')?.textContent).toContain('Libre');
    // La pestaña de la planta avisa de que hay una mesa con algo para llevar
    expect(html.querySelector('.pestana-zona .zona-aviso')?.textContent?.trim()).toBe('1');
    // La mesa sin colocar se puede tocar desde abajo
    expect(html.querySelector('.sin-colocar')?.textContent).toContain('Mesa 10');
  });

  it('con la pestaña de una zona solo se ve esa zona, y avisa al tocar una mesa o pulsar Intro', () => {
    const fixture = crear();
    const html = fixture.nativeElement as HTMLElement;
    const elegidas: unknown[] = [];
    fixture.componentInstance.elegir.subscribe(m => elegidas.push(m));

    const pestanas = html.querySelectorAll('.pestana-zona');
    expect(pestanas[0].textContent).toContain('Mapa general');
    (pestanas[2] as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(html.querySelectorAll('[data-testid="plano-sala"]')).toHaveLength(1);
    expect(html.querySelector('[data-testid="mesa-plano-7"]')).toBeNull();
    const nueve = html.querySelector('[data-testid="mesa-plano-9"]')!;
    nueve.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
    nueve.dispatchEvent(new MouseEvent('click'));
    expect(elegidas).toEqual([MESAS[2], MESAS[2]]);
  });

  it('resalta las mesas de un estado y acerca o aleja el plano', () => {
    const fixture = crear();
    const html = fixture.nativeElement as HTMLElement;
    const sala = fixture.componentInstance;

    const ocupadas = [...html.querySelectorAll('.filtro')].find(b => b.textContent?.includes('Ocupadas')) as HTMLButtonElement;
    ocupadas.click();
    fixture.detectChanges();
    expect(html.querySelector('[data-testid="mesa-plano-7"]')?.classList.contains('apagada')).toBe(false);
    expect(html.querySelector('[data-testid="mesa-plano-9"]')?.classList.contains('apagada')).toBe(true);

    sala.ampliar(1);
    fixture.detectChanges();
    expect((html.querySelector('.zonas-escala') as HTMLElement).style.width).toBe('125%');
    for (let i = 0; i < 10; i++) {
      sala.ampliar(-1);
    }
    expect(sala.escala()).toBe(sala.escalaMinima);
  });
});
