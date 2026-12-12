import { of } from 'rxjs';
import { vi } from 'vitest';

import { CartaComponent } from './carta.component';
import { Producto } from '../../admin/pages/productos/interface/producto';
import { traducir, traducirSiExiste } from '../../shared/i18n/textos';

/** Ficha del producto: quitar ingredientes, la nota y las líneas del pedido, probadas sobre la clase. */
describe('CartaComponent: ingredientes y nota', () => {
  let idioma: 'es' | 'en' = 'es';
  const idiomas = {
    idioma: () => idioma,
    t: (clave: any, parametros?: any) => traducir(idioma, clave, parametros),
    tSiExiste: (clave: string, porDefecto: string) => traducirSiExiste(idioma, clave, porDefecto)
  };

  const tortilla: Producto = {
    id: 9, nombre: 'Tortilla', descripcion: '', precio: 3.5, imagen: '', tipoProducto: 'TAPA', alergenos: null,
    ingredientes: [
      { nombre: 'Patata', quitable: false },
      { nombre: 'Cebolla', quitable: true },
      { nombre: 'Pimiento', quitable: true }
    ]
  };

  /** Como personal y con una mesa elegida: ya se puede añadir. */
  function crear(): CartaComponent {
    const carta = new CartaComponent(
      { isLoggedIn: () => false, hasRole: () => true } as any,
      { get: () => of([]) } as any,
      { get: () => of([]) } as any,
      {} as any,
      { queryParams: of({}) } as any,
      {} as any,
      {} as any,
      idiomas as any,
      { obtener: () => of(null) } as any,
      { estados: () => of([]) } as any
    );
    vi.spyOn(carta, 'showToastMessage').mockImplementation(() => undefined);
    carta.ngOnInit();
    carta.idMesa = 4;
    return carta;
  }

  beforeEach(() => (idioma = 'es'));

  it('desde la ficha se quitan ingredientes y se añade una nota, en una línea aparte de la normal', () => {
    const carta = crear();
    carta.onAdd(tortilla);

    carta.abrirProducto(tortilla);
    carta.alternarIngrediente('Pimiento');
    carta.alternarIngrediente('Cebolla');
    carta.notaProducto = '  poco   hecha ';
    carta.anadirDesdeFicha();

    expect(carta.productoAbierto).toBeNull();
    expect(carta.productosSeleccionados.map(l => ({ cantidad: l.cantidad, sin: l.sin, nota: l.nota }))).toEqual([
      { cantidad: 1, sin: [], nota: '' },
      // En el orden de la carta, no en el que se desmarcan
      { cantidad: 1, sin: ['Cebolla', 'Pimiento'], nota: 'poco hecha' }
    ]);
    expect(carta.getCantidad(tortilla)).toBe(2);
    expect(carta.calcularTotal()).toBe(7);
  });

  it('lo mismo otra vez suma en la misma línea, y marcar de nuevo un ingrediente lo deja como estaba', () => {
    const carta = crear();
    for (let i = 0; i < 2; i++) {
      carta.abrirProducto(tortilla);
      carta.alternarIngrediente('Cebolla');
      carta.anadirDesdeFicha();
    }
    carta.abrirProducto(tortilla);
    carta.alternarIngrediente('Cebolla');
    carta.alternarIngrediente('Cebolla');
    carta.anadirDesdeFicha();

    expect(carta.productosSeleccionados.map(l => [l.cantidad, l.sin.join()])).toEqual([[2, 'Cebolla'], [1, '']]);
  });

  it('el menos de la tarjeta quita primero de la línea normal y después de la última', () => {
    const carta = crear();
    carta.abrirProducto(tortilla);
    carta.alternarIngrediente('Cebolla');
    carta.anadirDesdeFicha();
    carta.onAdd(tortilla);

    carta.onRemove(tortilla);
    expect(carta.productosSeleccionados.map(l => l.sin.join())).toEqual(['Cebolla']);
    carta.onRemove(tortilla);
    expect(carta.productosSeleccionados).toEqual([]);
  });

  it('sin la mesa elegida no añade, y los ingredientes salen en el idioma de la carta', () => {
    const carta = crear();
    carta.idMesa = null;
    carta.abrirProducto(tortilla);
    carta.anadirDesdeFicha();
    expect(carta.productosSeleccionados).toEqual([]);
    expect(carta.productoAbierto).toBe(tortilla);

    expect(carta.tieneQuitables(tortilla)).toBe(true);
    idioma = 'en';
    expect(carta.nombreIngrediente('Cebolla')).toBe('Onion');
  });

  it('un clic dentro de la ficha no la cierra ni cancela la casilla; uno en el fondo la cierra', () => {
    const carta = crear();
    carta.abrirProducto(tortilla);
    const fondo = document.createElement('div');
    const casilla = document.createElement('input');
    fondo.appendChild(casilla);

    const dentro = new MouseEvent('click', { cancelable: true });
    Object.defineProperty(dentro, 'target', { value: casilla });
    Object.defineProperty(dentro, 'currentTarget', { value: fondo });
    expect(carta.cerrarSiEsFuera(dentro)).toBeUndefined();
    expect(carta.productoAbierto).toBe(tortilla);

    const fuera = new MouseEvent('click', { cancelable: true });
    Object.defineProperty(fuera, 'target', { value: fondo });
    Object.defineProperty(fuera, 'currentTarget', { value: fondo });
    carta.cerrarSiEsFuera(fuera);
    expect(carta.productoAbierto).toBeNull();
  });
});
