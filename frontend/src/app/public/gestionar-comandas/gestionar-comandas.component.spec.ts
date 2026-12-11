import { Subject, of } from 'rxjs';
import { vi } from 'vitest';

import { GestionarComandasComponent } from './gestionar-comandas.component';

/** Pantalla de comandas: recarga con los avisos, pitido con las nuevas e impresión del ticket. */
describe('GestionarComandasComponent', () => {
  const sonar = vi.fn();
  const detectChanges = vi.fn();
  const cancelar = vi.fn();
  const flotante = vi.fn();
  const errorAviso = vi.fn();
  let avisos: Subject<void>;
  let respuestas: any[][];

  const productos = [
    { id: 1, nombre: 'Croquetas', alergenos: ['GLUTEN', 'LACTEOS'] },
    { id: 2, nombre: 'Agua', alergenos: [] },
    { id: 3, nombre: 'Especial', alergenos: null }
  ];

  function crear() {
    return new GestionarComandasComponent(
      { getByPedidoId: () => of([]) } as any,
      { get: () => of(respuestas.shift() ?? []), cancelar } as any,
      { get: () => of(productos) } as any,
      { recargas: () => avisos } as any,
      { sonar, activado: true } as any,
      { detectChanges, markForCheck: vi.fn() } as any,
      { flotante, error: errorAviso } as any,
      { cargar: vi.fn(), ajustes: () => null } as any
    );
  }

  const pedido = (id: number, estado = 'pendiente') => ({
    id, estado, tipoPedido: 'MESA', mesaId: 4, fecha: '2026-11-24T12:30:00',
    detalles: [{ id_producto: 1, cantidad: 2, producto: { nombre: 'Croquetas' }, notas: 'sin sal' }]
  });

  beforeEach(() => {
    sonar.mockReset();
    detectChanges.mockReset();
    cancelar.mockReset();
    flotante.mockReset();
    errorAviso.mockReset();
    avisos = new Subject<void>();
    respuestas = [];
  });

  afterEach(() => {
    vi.restoreAllMocks();
    document.body.classList.remove('imprimiendo-comanda');
  });

  it('recarga con cada aviso, quita las servidas y solo pita con las comandas nuevas', () => {
    respuestas = [[pedido(1)], [pedido(1), pedido(2)], [pedido(1, 'servido'), pedido(2)]];
    const pantalla = crear();
    pantalla.ngOnInit();

    avisos.next();
    expect(pantalla.pedidos.map(p => p.id)).toEqual([1]);
    expect(sonar).not.toHaveBeenCalled();

    avisos.next();
    expect(pantalla.pedidos.map(p => p.id)).toEqual([1, 2]);
    expect(sonar).toHaveBeenCalledTimes(1);
    expect(pantalla.anuncioComandas).toBe('Nueva comanda: pedido 2');

    avisos.next();
    expect(pantalla.pedidos.map(p => p.id)).toEqual([2]);
    expect(sonar).toHaveBeenCalledTimes(1);

    pantalla.ngOnDestroy();
    avisos.next();
    expect(pantalla.pedidos.map(p => p.id)).toEqual([2]);
  });

  it('da los alérgenos de cada línea por nombre, y null si el producto no los tiene indicados', () => {
    const pantalla = crear();
    pantalla.ngOnInit();
    expect(pantalla.alergenosDe({ id_producto: 1 })).toEqual(['Gluten', 'Lácteos']);
    expect(pantalla.alergenosDe({ id_producto: 2 })).toEqual([]);
    expect(pantalla.alergenosDe({ id_producto: 3 })).toBeNull();
    expect(pantalla.alergenosDe({ id_producto: 99 })).toBeNull();
  });

  it('colorea cada tarjeta por su tipo y da a cada tipo sus propios pasos', () => {
    const pantalla = crear();
    const recoger = { ...pedido(5), tipoPedido: 'RECOGER' };
    const domicilio = { ...pedido(6), tipo_pedido: 'DOMICILIO', tipoPedido: undefined };

    expect(pantalla.getTipoPedidoClass(pedido(4))).toBe('tipo-mesa');
    expect(pantalla.getTipoPedidoClass(recoger)).toBe('tipo-recoger');
    expect(pantalla.getTipoPedidoClass(domicilio)).toBe('tipo-domicilio');

    expect(pantalla.getEstadosParaPedido(pedido(4)).map(e => e.value)).toEqual(['pendiente', 'preparado', 'servido']);
    expect(pantalla.getEstadosParaPedido(recoger).map(e => e.value)).toEqual(['pendiente', 'listo_para_recoger', 'servido']);
    expect(pantalla.getEstadosParaPedido(domicilio).map(e => e.value))
      .toEqual(['pendiente', 'preparado', 'de_camino', 'servido']);
    expect(pantalla.claseColorEstado('de_camino')).toBe('estado-pedido-de_camino');
  });

  it('imprime solo la comanda elegida y lo deja todo como estaba al terminar', () => {
    const imprimir = vi.spyOn(window, 'print').mockImplementation(() => {
      expect(document.body.classList.contains('imprimiendo-comanda')).toBe(true);
    });
    const pantalla = crear();
    const comanda = pedido(5);

    pantalla.imprimir(comanda);
    expect(pantalla.comandaImpresa).toBe(comanda);
    expect(detectChanges).toHaveBeenCalled();
    expect(imprimir).toHaveBeenCalledTimes(1);

    window.dispatchEvent(new Event('afterprint'));
    expect(document.body.classList.contains('imprimiendo-comanda')).toBe(false);
    expect(pantalla.comandaImpresa).toBeNull();
  });

  it('cancela con motivo y, si hay efectivo que devolver, lo deja a la vista', () => {
    respuestas = [[pedido(4)]];
    const pantalla = crear();
    pantalla.ngOnInit();
    avisos.next();
    const comanda = pantalla.pedidos[0];

    pantalla.abrirCancelacion(comanda);
    expect(pantalla.cancelacionDe(comanda)).not.toBeNull();
    pantalla.confirmarCancelacion(comanda);
    expect(cancelar).not.toHaveBeenCalled();

    cancelar.mockReturnValue(of({ pedido: { id: 4, estado: 'CANCELADO' }, aviso: 'Devuelve 5,00 € en efectivo al cliente.' }));
    pantalla.cancelacion!.motivo = 'AGOTADO';
    pantalla.cancelacion!.nota = '  sin croquetas ';
    pantalla.confirmarCancelacion(comanda);

    expect(cancelar).toHaveBeenCalledWith(4, 'AGOTADO', 'sin croquetas');
    expect(pantalla.pedidos).toEqual([]);
    expect(pantalla.cancelacion).toBeNull();
    expect(errorAviso).toHaveBeenCalledWith({ titulo: 'Pedido #4 cancelado', mensaje: 'Devuelve 5,00 € en efectivo al cliente.' });
  });

  it('avisa cuando una comanda en pantalla llega cancelada por el cliente', () => {
    respuestas = [[pedido(1)], [{ ...pedido(1), estado: 'cancelado', motivo_cancelacion: 'CANCELADO_POR_EL_CLIENTE' }]];
    const pantalla = crear();
    pantalla.ngOnInit();
    avisos.next();
    avisos.next();

    expect(flotante).toHaveBeenCalledWith('Pedido #1 cancelado: Cancelado por el cliente', 'error', 8000);
    expect(pantalla.pedidos).toEqual([]);
    expect(sonar).toHaveBeenCalledTimes(1);
  });
});
