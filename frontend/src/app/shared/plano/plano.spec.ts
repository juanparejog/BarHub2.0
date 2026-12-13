import {
  MesaDelPlano, ZonaPlano, ajustarAZona, cabeEnZona, hueco, mesaConSillas, mesasMontadas, nombreMesa, seTocan, sitioLibre,
  tipoPorNombre, vistaZona
} from './plano';

function mesa(cambios: Partial<MesaDelPlano> = {}): MesaDelPlano {
  return { id: 1, numero: 1, zona: 's', x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4, ...cambios };
}

const SALA: ZonaPlano = { id: 1, clave: 's', nombre: 'Sala', orden: 0, ancho: 10, alto: 6, tipo: 'INTERIOR' };

/** Las cuentas del plano: lo que ocupa cada cosa, si cabe y si se monta sobre otra. */
describe('plano', () => {
  it('girada 90°, una mesa alargada cambia su ancho por su alto', () => {
    expect(hueco(mesa({ x: 1, y: 2, ancho: 4, alto: 2 }))).toEqual({ x1: 1, y1: 2, x2: 5, y2: 4 });
    expect(hueco(mesa({ x: 1, y: 2, ancho: 4, alto: 2, giro: 90 }))).toEqual({ x1: 1, y1: 2, x2: 3, y2: 6 });
  });

  it('dos mesas se tocan si comparten alguna casilla, no si solo se rozan por el borde', () => {
    expect(seTocan(hueco(mesa()), hueco(mesa({ x: 1, y: 1 })))).toBe(true);
    expect(seTocan(hueco(mesa()), hueco(mesa({ x: 2 })))).toBe(false);
  });

  it('lo que se arrastra o se mueve con las flechas no se sale de la zona', () => {
    expect(cabeEnZona(hueco(mesa({ x: 9 })), SALA)).toBe(false);
    expect(ajustarAZona(mesa(), 9.4, -3, SALA)).toEqual({ x: 8, y: 0 });
    expect(ajustarAZona(mesa({ ancho: 4, alto: 2, giro: 90 }), 3.6, 5, SALA)).toEqual({ x: 4, y: 2 });
  });

  it('marca las mesas que se montan sobre otra de su misma zona', () => {
    const a = mesa({ numero: 1 });
    const b = mesa({ id: 2, numero: 2, x: 1 });
    const c = mesa({ id: 3, numero: 3, x: 1, zona: 't' });
    const d = mesa({ id: 4, numero: 4, x: 1, zona: null });
    expect([...mesasMontadas([a, b, c, d])]).toEqual([a, b]);
  });

  it('busca el primer hueco libre de arriba abajo, y null si no cabe', () => {
    const ocupada = mesa({ x: 0, y: 0 });
    expect(sitioLibre(mesa(), SALA, [ocupada])).toEqual({ x: 2, y: 0 });
    expect(sitioLibre(mesa({ ancho: 6, alto: 6 }), { ...SALA, alto: 4 }, [])).toBeNull();
  });

  it('nombra la mesa por su número, o por su código si aún no tiene', () => {
    expect(nombreMesa({ numero: 7, codigoqr: 'QR001', id: 1 })).toBe('Mesa 7');
    expect(nombreMesa({ numero: null, codigoqr: 'QR001', id: 1 })).toBe('Mesa QR001');
  });

  it('las zonas que suenan a exterior se dibujan como terraza', () => {
    expect(tipoPorNombre('Terraza 2')).toBe('TERRAZA');
    expect(tipoPorNombre('Patio')).toBe('TERRAZA');
    expect(tipoPorNombre('Planta 1')).toBe('INTERIOR');
    expect(vistaZona(SALA)).toBe('-0.6 -1.6 11.2 8.2');
  });

  it('reparte las sillas por los lados según lo largo que es cada uno, dentro del hueco de la mesa', () => {
    const sitio = { x: 2, y: 3, ancho: 2, alto: 2 };
    const cuadrada = mesaConSillas(sitio, 'CUADRADA', 4);
    expect(cuadrada.sillas).toHaveLength(4);
    for (const s of cuadrada.sillas) {
      expect(s.x).toBeGreaterThanOrEqual(2);
      expect(s.y).toBeGreaterThanOrEqual(3);
      expect(s.x + s.ancho).toBeLessThanOrEqual(4);
      expect(s.y + s.alto).toBeLessThanOrEqual(5);
    }
    // Alargada de 4x2 con 6 plazas: dos arriba, dos abajo y una en cada punta
    const alargada = mesaConSillas({ x: 0, y: 0, ancho: 4, alto: 2 }, 'ALARGADA', 6);
    expect(alargada.sillas.filter(s => s.ancho > s.alto)).toHaveLength(4);
    expect(alargada.sillas.filter(s => s.alto > s.ancho)).toHaveLength(2);
    // Redonda: en círculo; y si no caben todas las plazas, solo las que caben
    const redonda = mesaConSillas(sitio, 'REDONDA', 3);
    expect(redonda.redonda).toBe(true);
    expect(redonda.sillas.every(s => s.transform?.startsWith('translate('))).toBe(true);
    expect(mesaConSillas({ x: 0, y: 0, ancho: 1, alto: 1 }, 'CUADRADA', 30).sillas.length).toBeLessThanOrEqual(4);
  });
});
