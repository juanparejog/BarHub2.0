import { comensalGuardado, guardarComensal, nombreComensal } from './comensal';

describe('comensal de la mesa', () => {
  beforeEach(() => localStorage.clear());

  it('sin nada guardado da un id nuevo con la forma que acepta el servidor', () => {
    const comensal = comensalGuardado();
    expect(comensal.nombre).toBe('');
    expect(comensal.id).toMatch(/^[A-Za-z0-9-]{8,40}$/);
  });

  it('recuerda el id y el nombre limpio para el siguiente pedido', () => {
    const comensal = comensalGuardado();
    guardarComensal({ ...comensal, nombre: '  Juan \n Pérez  ' });
    expect(comensalGuardado()).toEqual({ id: comensal.id, nombre: 'Juan Pérez' });
  });

  it('un guardado roto o con un id raro no vale', () => {
    localStorage.setItem('barhub.comensal', '{roto');
    expect(comensalGuardado().nombre).toBe('');
    localStorage.setItem('barhub.comensal', JSON.stringify({ id: '<script>', nombre: 'X' }));
    expect(comensalGuardado().id).not.toBe('<script>');
  });

  it('el nombre es una línea de hasta 30 caracteres', () => {
    expect(nombreComensal('a'.repeat(40))).toHaveLength(30);
    expect(nombreComensal(null)).toBe('');
  });
});
