import { of } from 'rxjs';
import { vi } from 'vitest';

import { CartaComponent, REVISAR_AGOTADOS_MS } from './carta.component';
import { AjustesLocal } from '../../services/ajustes.service';
import { Producto } from '../../admin/pages/productos/interface/producto';
import { traducir, traducirSiExiste } from '../../shared/i18n/textos';

/**
 * Ingredientes agotados (con «Ingredientes y proveedores»): uno quitable agotado va quitado en toda
 * línea del producto y no se puede volver a poner; la carta abierta lo va marcando sola.
 */
describe('CartaComponent: ingredientes agotados', () => {
  const idiomas = {
    idioma: () => 'es',
    t: (clave: any, parametros?: any) => traducir('es', clave, parametros),
    tSiExiste: (clave: string, porDefecto: string) => traducirSiExiste('es', clave, porDefecto),
    precio: (valor: number) => `${valor.toFixed(2).replace('.', ',')} €`
  };
  const tortilla: Producto = {
    id: 2, nombre: 'Tortilla', descripcion: '', precio: 4, imagen: '', tipoProducto: 'TAPA',
    ingredientes: [
      { nombre: 'Patata', quitable: false },
      { nombre: 'Cebolla', quitable: true, agotado: true },
      { nombre: 'Pimiento', quitable: true }
    ]
  };

  let agotados: ReturnType<typeof vi.fn>;
  let ingredientesAgotados: ReturnType<typeof vi.fn>;
  let abierta: CartaComponent | null = null;

  function crear(ingredientesProveedores: boolean): CartaComponent {
    const ajustes = {
      pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: true, stockProductos: true, ingredientesProveedores
    } as AjustesLocal;
    const carta = new CartaComponent(
      { isLoggedIn: () => false, hasRole: () => false } as any,
      { get: () => of([]) } as any,
      { get: () => of([structuredClone(tortilla)]), agotados, ingredientesAgotados } as any,
      {} as any,
      { queryParams: of({}) } as any,
      {} as any,
      {} as any,
      idiomas as any,
      { obtener: () => of(ajustes) } as any,
      { estados: () => of([]) } as any
    );
    vi.spyOn(carta, 'showToastMessage').mockImplementation(() => undefined);
    vi.spyOn(carta, 'datosServicioCompletos', 'get').mockReturnValue(true);
    carta.ngOnInit();
    abierta = carta;
    return carta;
  }

  beforeEach(() => {
    vi.useFakeTimers();
    agotados = vi.fn(() => of([]));
    ingredientesAgotados = vi.fn(() => of(['Pimiento']));
  });

  afterEach(() => {
    abierta?.ngOnDestroy();
    vi.useRealTimers();
  });

  it('lo quitable agotado va quitado desde la tarjeta y desde la ficha, y no se puede volver a poner', () => {
    const carta = crear(true);
    const producto = carta.productos[0];
    expect(carta.ingredienteAgotado('Cebolla')).toBe(true);
    expect(carta.sinForzado(producto)).toEqual(['Cebolla']);

    carta.onAdd(producto);
    expect(carta.productosSeleccionados[0].sin).toEqual(['Cebolla']);

    carta.abrirProducto(producto);
    carta.alternarIngrediente('Cebolla');
    expect(carta.quitados.has('Cebolla')).toBe(false);
    carta.alternarIngrediente('Pimiento');
    carta.anadirDesdeFicha();
    expect(carta.productosSeleccionados.map(l => l.sin)).toEqual([['Cebolla'], ['Cebolla', 'Pimiento']]);

    // El - quita primero la línea sin cambios (la que solo va sin lo agotado)
    carta.onRemove(producto);
    expect(carta.productosSeleccionados.map(l => l.sin)).toEqual([['Cebolla', 'Pimiento']]);
  });

  it('con la carta abierta, los ingredientes que se agotan se marcan solos', () => {
    const carta = crear(true);
    vi.advanceTimersByTime(REVISAR_AGOTADOS_MS);
    expect(ingredientesAgotados).toHaveBeenCalledTimes(1);
    expect(carta.ingredienteAgotado('Pimiento')).toBe(true);
    expect(carta.ingredienteAgotado('Cebolla')).toBe(false);
    expect(carta.sinForzado(carta.productos[0])).toEqual(['Pimiento']);
  });

  it('sin la función solo mira los productos agotados', () => {
    crear(false);
    vi.advanceTimersByTime(REVISAR_AGOTADOS_MS);
    expect(agotados).toHaveBeenCalledTimes(1);
    expect(ingredientesAgotados).not.toHaveBeenCalled();
  });
});
