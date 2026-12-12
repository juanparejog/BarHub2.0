import { of } from 'rxjs';
import { vi } from 'vitest';

import { CartaComponent, REVISAR_AGOTADOS_MS } from './carta.component';
import { AjustesLocal } from '../../services/ajustes.service';
import { Producto } from '../../admin/pages/productos/interface/producto';
import { traducir, traducirSiExiste } from '../../shared/i18n/textos';

/** Lo agotado (stock del local) sale en gris, no se puede añadir y la carta abierta lo va marcando sola. */
describe('CartaComponent: agotados', () => {
  const idiomas = {
    idioma: () => 'es',
    t: (clave: any, parametros?: any) => traducir('es', clave, parametros),
    tSiExiste: (clave: string, porDefecto: string) => traducirSiExiste('es', clave, porDefecto),
    precio: (valor: number) => `${valor.toFixed(2).replace('.', ',')} €`
  };
  const cocacola: Producto = { id: 1, nombre: 'Coca-Cola', descripcion: '', precio: 2, imagen: '', tipoProducto: 'BEBIDA' };
  const tortilla: Producto = { id: 2, nombre: 'Tortilla', descripcion: '', precio: 4, imagen: '', tipoProducto: 'TAPA', agotado: true };

  let agotados: ReturnType<typeof vi.fn>;
  let toast: ReturnType<typeof vi.spyOn>;

  function crear(stockProductos: boolean): CartaComponent {
    const ajustes = { pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: true, stockProductos } as AjustesLocal;
    const carta = new CartaComponent(
      { isLoggedIn: () => false, hasRole: () => false } as any,
      { get: () => of([]) } as any,
      { get: () => of([cocacola, tortilla]), agotados } as any,
      {} as any,
      { queryParams: of({}) } as any,
      {} as any,
      {} as any,
      idiomas as any,
      { obtener: () => of(ajustes) } as any,
      { estados: () => of([]) } as any
    );
    toast = vi.spyOn(carta, 'showToastMessage').mockImplementation(() => undefined);
    vi.spyOn(carta, 'datosServicioCompletos', 'get').mockReturnValue(true);
    carta.ngOnInit();
    abierta = carta;
    return carta;
  }

  beforeEach(() => {
    vi.useFakeTimers();
    agotados = vi.fn(() => of([1]));
  });

  let abierta: CartaComponent | null = null;

  afterEach(() => {
    abierta?.ngOnDestroy();
    vi.useRealTimers();
  });

  it('lo que llega agotado no se puede añadir, ni desde la tarjeta ni desde la ficha', () => {
    const carta = crear(true);
    expect(carta.estaAgotado(tortilla)).toBe(true);
    expect(carta.estaAgotado(cocacola)).toBe(false);

    carta.onAdd(tortilla);
    carta.productoAbierto = tortilla;
    carta.anadirDesdeFicha();

    expect(carta.getCantidad(tortilla)).toBe(0);
    expect(toast).toHaveBeenCalledWith('Tortilla está agotado', 'error');
    carta.onAdd(cocacola);
    expect(carta.getCantidad(cocacola)).toBe(1);
  });

  it('con la carta abierta, lo que se agota se marca solo', () => {
    const carta = crear(true);
    vi.advanceTimersByTime(REVISAR_AGOTADOS_MS);
    expect(agotados).toHaveBeenCalledTimes(1);
    expect(carta.estaAgotado(cocacola)).toBe(true);
    expect(carta.estaAgotado(tortilla)).toBe(false);
  });

  it('sin stock en el local no pregunta nada', () => {
    crear(false);
    vi.advanceTimersByTime(REVISAR_AGOTADOS_MS * 3);
    expect(agotados).not.toHaveBeenCalled();
  });
});
