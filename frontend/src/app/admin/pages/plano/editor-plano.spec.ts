import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AvisoService } from '../../../shared/avisos/aviso.service';
import { Plano } from '../../../shared/plano/plano';
import { PlanoService } from '../../../shared/plano/plano.service';
import { EditorPlanoComponent, problemasDelPlano } from './editor-plano.component';

function plano(): Plano {
  return {
    version: 'v1',
    zonas: [{ id: 1, clave: '1', nombre: 'Sala', orden: 0, ancho: 10, alto: 6, tipo: 'INTERIOR' }],
    elementos: [{ id: 5, zona: '1', tipo: 'BARRA', x: 0, y: 0, ancho: 6, alto: 1, giro: 0 }],
    mesas: [
      { id: 1, numero: 1, zona: '1', x: 0, y: 2, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 },
      { id: 2, numero: 2, zona: null, x: 0, y: 0, ancho: 2, alto: 2, forma: 'REDONDA', giro: 0, plazas: 2 }
    ]
  };
}

/** Editor del plano: zonas, mesas y elementos, con teclado, y el guardado con su versión. */
describe('EditorPlanoComponent', () => {
  const leer = vi.fn();
  const guardar = vi.fn();
  const flotante = vi.fn();

  function crear() {
    TestBed.configureTestingModule({
      imports: [EditorPlanoComponent],
      providers: [
        provideRouter([]),
        { provide: PlanoService, useValue: { leer, guardar } },
        { provide: AvisoService, useValue: { flotante } }
      ]
    });
    const fixture = TestBed.createComponent(EditorPlanoComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    [leer, guardar, flotante].forEach(f => f.mockReset());
    leer.mockReturnValue(of(plano()));
  });

  it('dibuja la zona con sus mesas y elementos, y lista las mesas sin colocar', () => {
    const fixture = crear();
    const editor = fixture.componentInstance;
    const html = fixture.nativeElement as HTMLElement;

    expect(editor.zona()?.nombre).toBe('Sala');
    expect(html.querySelector('[data-testid="mesa-editor-1"]')).not.toBeNull();
    expect(html.querySelectorAll('.elemento')).toHaveLength(1);
    expect(editor.sinColocar().map(m => m.numero)).toEqual([2]);
    expect(editor.sinGuardar()).toBe(false);
  });

  it('con el teclado: las flechas mueven sin salirse, R gira y Supr la quita del plano', () => {
    const editor = crear().componentInstance;
    const mesa = editor.plano()!.mesas[0];
    const sel = { tipo: 'mesa' as const, cosa: mesa };
    const tecla = (key: string) => editor.teclear(new KeyboardEvent('keydown', { key }), sel);

    tecla('ArrowRight');
    tecla('ArrowDown');
    expect([mesa.x, mesa.y]).toEqual([1, 3]);
    tecla('ArrowLeft');
    tecla('ArrowLeft');
    expect(mesa.x).toBe(0);
    tecla('r');
    expect(mesa.giro).toBe(90);
    expect(editor.sinGuardar()).toBe(true);
    tecla('Delete');
    expect(mesa.zona).toBeNull();
    expect(editor.sinColocar().map(m => m.numero)).toEqual([1, 2]);
  });

  it('añade una mesa nueva con el siguiente número en el primer hueco, y coloca una de las que había', () => {
    const editor = crear().componentInstance;
    editor.anadirMesaNueva();
    const nueva = editor.plano()!.mesas[2];
    expect(nueva).toEqual(expect.objectContaining({ id: null, numero: 3, zona: '1', x: 6, y: 0 }));

    editor.colocar(editor.plano()!.mesas[1]);
    expect(editor.plano()!.mesas[1].zona).toBe('1');
    expect(editor.montadas().size).toBe(0);
  });

  it('cada zona nueva sale con un nombre libre de la lista, y los de exterior se dibujan como terraza', () => {
    const fixture = crear();
    const editor = fixture.componentInstance;
    editor.anadirZona();
    editor.anadirZona();
    expect(editor.zonas().map(z => z.nombre)).toEqual(['Sala', 'Planta 1', 'Planta 2']);
    expect(editor.sugerencias()).not.toContain('Planta 1');

    const zona = editor.zona()!;
    editor.ponerNombre(zona, 'Terraza 1');
    expect(zona.tipo).toBe('TERRAZA');
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelector('.zona-marco')?.getAttribute('data-tipo')).toBe('TERRAZA');
    expect(html.querySelectorAll('.pestana-zona[role="tab"]')).toHaveLength(3);
    editor.ponerTipo(zona, 'INTERIOR');
    expect(zona.tipo).toBe('INTERIOR');
  });

  it('pasa una mesa a otra zona, al primer hueco libre, y enseña esa zona', () => {
    const editor = crear().componentInstance;
    const mesa = editor.plano()!.mesas[0];
    editor.anadirZona();
    const otra = editor.zona()!;
    editor.elegirZona(editor.zonas()[0]);
    editor.moverAZona(mesa, otra.clave);
    expect(mesa.zona).toBe(otra.clave);
    expect([mesa.x, mesa.y]).toEqual([0, 0]);
    expect(editor.zona()).toBe(otra);
    expect(editor.seleccion()?.cosa).toBe(mesa);
  });

  it('dibuja cada mesa con sus sillas', () => {
    const fixture = crear();
    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelectorAll('[data-testid="mesa-editor-1"] .silla')).toHaveLength(4);
  });

  it('borrar una zona deja sus mesas sin colocar y quita sus elementos', () => {
    const editor = crear().componentInstance;
    editor.anadirZona();
    expect(editor.zonas().map(z => z.nombre)).toEqual(['Sala', 'Planta 1']);
    editor.elegirZona(editor.zonas()[0]);
    editor.borrarZona();
    expect(editor.zonas().map(z => z.nombre)).toEqual(['Planta 1']);
    expect(editor.plano()!.elementos).toEqual([]);
    expect(editor.plano()!.mesas.every(m => m.zona === null)).toBe(true);
  });

  it('no deja guardar con mesas montadas, números repetidos o algo fuera de la zona', () => {
    const p = plano();
    p.mesas[1].zona = '1';
    p.mesas[1].x = 1;
    p.mesas[1].y = 3;
    p.mesas.push({ id: 3, numero: 1, zona: null, x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 });
    p.elementos[0].x = 6;
    expect(problemasDelPlano(p)).toEqual([
      'Hay 2 mesas con el número 1.',
      'Barra se sale de «Sala».',
      'Se montan unas mesas sobre otras: 1, 2.'
    ]);
    expect(problemasDelPlano(plano())).toEqual([]);
  });

  it('guarda todo el plano con la versión leída y se queda con lo que devuelve el servidor', () => {
    const editor = crear().componentInstance;
    const guardado = { ...plano(), version: 'v2' };
    guardar.mockReturnValue(of(guardado));
    editor.anadirZona();
    editor.guardar();

    const enviado = guardar.mock.calls[0][0] as Plano;
    expect(enviado.version).toBe('v1');
    expect(enviado.zonas.map(z => [z.clave.startsWith('nueva-') ? 'nueva' : z.clave, z.orden])).toEqual([['1', 0], ['nueva', 1]]);
    expect(editor.plano()?.version).toBe('v2');
    expect(editor.sinGuardar()).toBe(false);
    expect(flotante).toHaveBeenCalled();
  });

  it('si otro administrador lo ha cambiado, lo dice y ofrece recargar', () => {
    const fixture = crear();
    const editor = fixture.componentInstance;
    guardar.mockReturnValue(throwError(() => ({ status: 409, error: { message: 'Otro administrador ha cambiado el plano.' } })));
    editor.anadirZona();
    editor.guardar();
    fixture.detectChanges();

    expect(editor.conflicto()).toBe(true);
    expect((fixture.nativeElement as HTMLElement).querySelector('[data-testid="error-plano"]')?.textContent)
      .toContain('Otro administrador');
    leer.mockReturnValue(of({ ...plano(), version: 'v3' }));
    editor.recargar();
    expect(editor.conflicto()).toBe(false);
    expect(editor.plano()?.version).toBe('v3');
  });
});
