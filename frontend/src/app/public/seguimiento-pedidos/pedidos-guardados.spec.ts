import { enlaceSeguimiento, guardarPedido, pedidosGuardados } from './pedidos-guardados';

/** Pedidos hechos sin cuenta desde este navegador: id y token, un día como mucho. */
describe('pedidos guardados en el navegador', () => {
  afterEach(() => localStorage.clear());

  it('guarda el id y el token, el más reciente primero y sin repetir', () => {
    guardarPedido(5, 'token-5', 1000);
    guardarPedido(7, 'token-7', 2000);
    guardarPedido(5, 'token-5', 3000);

    expect(pedidosGuardados(4000).map(p => p.id)).toEqual([5, 7]);
  });

  it('olvida los de hace más de un día y se queda con los 10 últimos', () => {
    guardarPedido(1, 'viejo', 0);
    expect(pedidosGuardados(24 * 60 * 60 * 1000)).toEqual([]);

    for (let id = 1; id <= 12; id++) {
      guardarPedido(id, `token-${id}`, id);
    }
    expect(pedidosGuardados(20)).toHaveLength(10);
    expect(pedidosGuardados(20)[0].id).toBe(12);
  });

  it('ignora lo que no es un pedido y datos rotos', () => {
    guardarPedido(0, 'token', 1);
    guardarPedido(3, '', 1);
    expect(pedidosGuardados(2)).toEqual([]);

    localStorage.setItem('barhub.misPedidos', '{roto');
    expect(pedidosGuardados()).toEqual([]);
  });

  it('el enlace lleva el id y el token', () => {
    expect(enlaceSeguimiento(12, 'a-b_c')).toBe('/seguimiento-pedidos?pedido=12&t=a-b_c');
  });
});
