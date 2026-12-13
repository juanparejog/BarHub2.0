import { NEVER, Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { GestionarMesasEmpleadoComponent, infoDeCuentas } from './gestionar-mesas-empleado.component';

/** Ajustes de un local sin el mapa de mesas. */
const AJUSTES: any = { obtener: () => of({}) };

/** Deja correr las promesas pendientes (el QR se dibuja de forma asincrona). */
const esperar = () => new Promise(resolve => setTimeout(resolve, 0));

/** QR de las mesas: se dibuja en el navegador con la dirección de esta web y el id de la mesa. */
describe('GestionarMesasEmpleadoComponent: QR de la mesa', () => {
  const comoImagen = vi.fn();
  const markForCheck = vi.fn();
  const qr = vi.fn((id: number) => of({ mesa: id, token: `token-${id}` }));
  const renovarQr = vi.fn((id: number) => of({ mesa: id, token: `nuevo-${id}` }));

  function crear() {
    return new GestionarMesasEmpleadoComponent({ get: () => of([]), qr, renovarQr } as any, { comoImagen } as any,
      { markForCheck } as any, { recargas: () => NEVER } as any, { flotante: vi.fn() } as any,
      { hasRole: () => true } as any, {} as any, AJUSTES, {} as any);
  }

  beforeEach(() => {
    comoImagen.mockReset();
    markForCheck.mockReset();
    qr.mockClear();
    renovarQr.mockClear();
  });

  it('lleva a la carta de esta web con el id de la mesa (no su etiqueta) y el token que da el servidor', async () => {
    comoImagen.mockResolvedValue('data:image/png;base64,AAAA');
    const pantalla = crear();
    const mesa = { id: 4, codigoqr: 'QR004', estado: 'disponible' };

    pantalla.verQr(mesa);
    expect(qr).toHaveBeenCalledWith(4);
    expect(comoImagen).toHaveBeenCalledWith(`${location.origin}/carta?mesa=4&t=token-4`, 320);
    await esperar();
    expect(pantalla.qrImagen).toBe('data:image/png;base64,AAAA');
    expect(pantalla.urlQr).toBe(`${location.origin}/carta?mesa=4&t=token-4`);
    expect(pantalla.nombreArchivoQr(mesa)).toBe('barhub-mesa-4-qr.png');
  });

  it('si se cierra antes de dibujarlo no lo pinta, y si falla lo dice', async () => {
    let resolver: (imagen: string) => void = () => undefined;
    comoImagen.mockReturnValueOnce(new Promise<string>(r => (resolver = r)));
    const pantalla = crear();
    pantalla.verQr({ id: 1, codigoqr: 'QR001', estado: 'disponible' });
    pantalla.cerrarModalQr();
    resolver('data:image/png;base64,BBBB');
    await esperar();
    expect(pantalla.qrImagen).toBe('');

    comoImagen.mockRejectedValueOnce(new Error('sin canvas'));
    pantalla.verQr({ id: 2, codigoqr: 'QR002', estado: 'disponible' });
    await esperar();
    expect(pantalla.qrError).toBe(true);
  });
});

describe('GestionarMesasEmpleadoComponent: QR nuevo', () => {
  it('el administrador pide un token nuevo y se vuelve a dibujar con él', async () => {
    let token = 'viejo';
    const qr = vi.fn((id: number) => of({ mesa: id, token }));
    const renovarQr = vi.fn((id: number) => { token = 'nuevo'; return of({ mesa: id, token }); });
    const comoImagen = vi.fn((url: string) => Promise.resolve(`imagen de ${url}`));
    const pantalla = new GestionarMesasEmpleadoComponent({ get: () => of([]), qr, renovarQr } as any, { comoImagen } as any,
      { markForCheck: vi.fn() } as any, { recargas: () => NEVER } as any, { flotante: vi.fn() } as any,
      { hasRole: () => true } as any, {} as any, AJUSTES, {} as any);
    const mesa = { id: 7, codigoqr: 'QR007', estado: 'disponible' };

    pantalla.verQr(mesa);
    await esperar();
    expect(pantalla.urlQr).toContain('t=viejo');

    pantalla.renovarQr();
    await esperar();
    expect(renovarQr).toHaveBeenCalledWith(7);
    expect(pantalla.urlQr).toContain('t=nuevo');
    expect(pantalla.esAdmin).toBe(true);
  });
});

/** Estado de las mesas: el empleado lo cambia con PATCH y la lista se recarga con los avisos. */
describe('GestionarMesasEmpleadoComponent: estado y tiempo real', () => {
  it('quita la reserva con PATCH (no con el PUT del administrador)', () => {
    const cambiarEstado = vi.fn(() => of({ id: 3, estado: 'DISPONIBLE' }));
    const put = vi.fn();
    const pantalla = new GestionarMesasEmpleadoComponent({ get: () => of([]), cambiarEstado, put } as any, {} as any,
      { markForCheck: vi.fn() } as any, { recargas: () => NEVER } as any, { flotante: vi.fn() } as any,
      { hasRole: () => false } as any, {} as any, AJUSTES, {} as any);
    const mesa = { id: 3, codigoqr: 'QR003', estado: 'reservada' };

    pantalla.setEstado(mesa, 'disponible');

    expect(cambiarEstado).toHaveBeenCalledWith(3, 'disponible', null);
    expect(put).not.toHaveBeenCalled();
    expect(mesa.estado).toBe('disponible');
  });

  it('recarga las mesas con cada aviso y deja de escuchar al salir', () => {
    const avisos = new Subject<void>();
    let llamadas = 0;
    const get = vi.fn(() => of([{ id: 1, codigoqr: 'QR001', estado: llamadas++ === 0 ? 'DISPONIBLE' : 'OCUPADA' }]));
    const pantalla = new GestionarMesasEmpleadoComponent({ get } as any, {} as any, { markForCheck: vi.fn() } as any,
      { recargas: () => avisos } as any, { flotante: vi.fn() } as any, { hasRole: () => false } as any,
      { abiertas: () => of([]) } as any, AJUSTES, {} as any);

    pantalla.ngOnInit();
    avisos.next();
    expect(pantalla.mesas[0].estado).toBe('disponible');
    avisos.next();
    expect(pantalla.mesas[0].estado).toBe('ocupada');

    pantalla.ngOnDestroy();
    avisos.next();
    expect(get).toHaveBeenCalledTimes(2);
  });
});

/** Reservas y cuentas de las mesas desde la sala. */
describe('GestionarMesasEmpleadoComponent: reservas y cuenta', () => {
  function crear(mesas: any = {}, cuentas: any = {}, flotante = vi.fn()) {
    return new GestionarMesasEmpleadoComponent({ get: () => of([]), ...mesas } as any, {} as any,
      { markForCheck: vi.fn() } as any, { recargas: () => NEVER } as any, { flotante } as any,
      { hasRole: () => false } as any, cuentas, AJUSTES, {} as any);
  }

  const cuenta: any = {
    id: 9, mesaId: 3, mesa: 'QR003', abiertaEn: '', total: 11, pagado: 0, pendiente: 11, porComensal: true,
    noSePuedeCerrar: 'Queda 11,00 € por cobrar.',
    comensales: [{ clave: 'm:abc:juan', nombre: 'Juan', total: 5, pendiente: 5, pedidos: [1] },
      { clave: '', nombre: null, total: 6, pendiente: 6, pedidos: [2] }],
    pedidos: [{ id: 1, estado: 'SERVIDO', estado_pago: 'PENDIENTE', metodo_pago: 'efectivo', precio_total: 5, detalles: [] },
      { id: 2, estado: 'PENDIENTE', estado_pago: 'COMPLETADO', metodo_pago: 'tarjeta', precio_total: 6, detalles: [] },
      { id: 3, estado: 'CANCELADO', estado_pago: 'PENDIENTE', metodo_pago: 'efectivo', precio_total: 2, detalles: [] }]
  };

  it('reservar pide la nota antes de guardar, y una mesa ocupada no se toca a mano', () => {
    const cambiarEstado = vi.fn(() => of({}));
    const pantalla = crear({ cambiarEstado });
    const mesa: any = { id: 3, codigoqr: 'QR003', estado: 'disponible' };

    pantalla.setEstado(mesa, 'reservada');
    expect(cambiarEstado).not.toHaveBeenCalled();
    expect(pantalla.reservando).toBe(mesa);
    pantalla.notaReserva = '  García, 21:30  ';
    pantalla.confirmarReserva();
    expect(cambiarEstado).toHaveBeenCalledWith(3, 'reservada', 'García, 21:30');
    expect(mesa.nota_reserva).toBe('García, 21:30');

    const ocupada: any = { id: 4, codigoqr: 'QR004', estado: 'ocupada' };
    pantalla.setEstado(ocupada, 'reservada');
    pantalla.setEstado(ocupada, 'disponible');
    expect(cambiarEstado).toHaveBeenCalledTimes(1);
    expect(pantalla.estadosAMano.map(e => e.value)).toEqual(['disponible', 'reservada']);
  });

  it('abre la cuenta de la mesa y cobra lo de un comensal con el datáfono', () => {
    const cobrar = vi.fn(() => of({ ...cuenta, pendiente: 6 }));
    const flotante = vi.fn();
    const pantalla = crear({}, { deMesa: vi.fn(() => of(cuenta)), cobrar }, flotante);
    pantalla.verCuenta({ id: 3, codigoqr: 'QR003', estado: 'ocupada' });

    expect(pantalla.cuenta?.id).toBe(9);
    expect(pantalla.pedidosDe(cuenta.comensales[0]).map(p => p.id)).toEqual([1]);
    expect(pantalla.pedidosCancelados.map(p => p.id)).toEqual([3]);
    expect(pantalla.formaDePago(cuenta.pedidos[0])).toBe('A la cuenta');
    expect(pantalla.formaDePago(cuenta.pedidos[1])).toBe('Tarjeta');

    pantalla.cobrar('DATAFONO', cuenta.comensales[0]);
    expect(cobrar).toHaveBeenCalledWith(9, 'DATAFONO', 'm:abc:juan');
    expect(pantalla.cuenta?.pendiente).toBe(6);
    expect(flotante.mock.calls[0][0]).toContain('de Juan');
  });

  it('si la mesa ya no tiene la cuenta abierta, lo dice y cierra el panel', () => {
    const flotante = vi.fn();
    const pantalla = crear({}, { deMesa: () => throwError(() => ({ status: 404 })) }, flotante);
    pantalla.verCuenta({ id: 3, codigoqr: 'QR003', estado: 'ocupada' });

    expect(pantalla.mesaCuenta).toBeNull();
    expect(flotante).toHaveBeenCalledWith('La mesa QR003 no tiene la cuenta abierta.', 'info');
  });

  it('al cerrar la cuenta la mesa queda libre; si el servidor no deja, enseña su motivo', () => {
    const flotante = vi.fn();
    const cerrar = vi.fn()
      .mockReturnValueOnce(throwError(() => ({ status: 409, error: { message: 'Queda 6,00 € por cobrar.' } })))
      .mockReturnValueOnce(of({ ...cuenta, pendiente: 0 }));
    const mesa: any = { id: 3, codigoqr: 'QR003', estado: 'ocupada' };
    const pantalla = crear({}, { deMesa: () => of(cuenta), cerrar }, flotante);
    pantalla.mesas = [mesa];
    pantalla.verCuenta(mesa);

    pantalla.cerrarCuenta();
    expect(flotante).toHaveBeenCalledWith('Queda 6,00 € por cobrar.', 'error');
    expect(pantalla.mesaCuenta).toBe(mesa);

    pantalla.cerrarCuenta();
    expect(pantalla.mesaCuenta).toBeNull();
    expect(mesa.estado).toBe('disponible');
  });

  it('pasa la cuenta a una mesa libre', () => {
    const libre: any = { id: 5, codigoqr: 'QR005', estado: 'disponible' };
    const origen: any = { id: 3, codigoqr: 'QR003', estado: 'ocupada' };
    const mover = vi.fn(() => of({ ...cuenta, mesaId: 5, mesa: 'QR005' }));
    const pantalla = crear({}, { deMesa: () => of(cuenta), mover });
    pantalla.mesas = [origen, libre, { id: 6, codigoqr: 'QR006', estado: 'reservada' }];
    pantalla.verCuenta(origen);

    expect(pantalla.mesasLibres).toEqual([libre]);
    pantalla.moverA = 5;
    pantalla.moverCuenta();
    expect(mover).toHaveBeenCalledWith(9, 5);
    expect(origen.estado).toBe('disponible');
    expect(libre.estado).toBe('ocupada');
    expect(pantalla.mesaCuenta).toBe(libre);
  });
});

/** La sala en plano: con «Mapa de mesas», el plano, el tiempo, el total y lo preparado de cada mesa. */
describe('GestionarMesasEmpleadoComponent: mapa de mesas', () => {
  const plano: any = {
    version: 'v1',
    zonas: [{ id: 1, clave: '1', nombre: 'Terraza', orden: 0, ancho: 12, alto: 8 }],
    elementos: [],
    mesas: [{ id: 3, numero: 7, zona: '1', x: 0, y: 0, ancho: 2, alto: 2, forma: 'REDONDA', giro: 0, plazas: 2 },
      { id: 4, numero: 8, zona: null, x: 0, y: 0, ancho: 2, alto: 2, forma: 'CUADRADA', giro: 0, plazas: 4 }]
  };
  const abierta: any = {
    id: 9, mesaId: 3, mesa: '7', abiertaEn: '2026-12-12T21:00:00', total: 24.5, pagado: 0, pendiente: 24.5,
    pedidos: [{ id: 1, estado: 'PREPARADO' }, { id: 2, estado: 'SERVIDO' }, { id: 3, estado: 'PREPARADO' }]
  };

  let avisos: Subject<void>;

  function crear(mapaMesas: boolean, leer = vi.fn(() => of(plano)), extra: any = {}) {
    avisos = new Subject<void>();
    const get = () => of([{ id: 3, numero: 7, codigoqr: 'QR003', estado: 'OCUPADA' },
      { id: 4, numero: 8, codigoqr: 'QR004', estado: 'DISPONIBLE' }]);
    const pantalla = new GestionarMesasEmpleadoComponent({ get, cambiarEstado: vi.fn(() => of({})) } as any, {} as any,
      { markForCheck: vi.fn() } as any, { recargas: () => avisos } as any, { flotante: vi.fn() } as any,
      { hasRole: () => false } as any, { abiertas: () => of([abierta]), deMesa: () => of(abierta), ...extra } as any,
      { obtener: () => of({ mapaMesas }) } as any, { leer } as any);
    pantalla.ngOnInit();
    avisos.next();
    return pantalla;
  }

  it('cuenta de cada cuenta abierta desde cuándo está, cuánto lleva y cuántos pedidos están preparados sin servir', () => {
    expect(infoDeCuentas([abierta])).toEqual({ 3: { abiertaEn: '2026-12-12T21:00:00', total: 24.5, preparados: 2 } });
  });

  it('con el mapa encendido carga el plano y dice la zona, el tiempo y el total de cada mesa', () => {
    const pantalla = crear(true);
    pantalla.vista = 'mapa';
    pantalla.ahora = new Date(2026, 11, 12, 21, 35).getTime();

    expect(pantalla.conMapa).toBe(true);
    expect(pantalla.enMapa).toBe(true);
    const mesa = pantalla.mesas[0];
    expect(pantalla.nombre(mesa)).toBe('Mesa 7');
    expect(pantalla.zonaDe(mesa)).toBe('Terraza');
    expect(pantalla.zonaDe(pantalla.mesas[1])).toBe('Código QR004');
    expect(pantalla.resumenCuenta(mesa)).toBe('Abierta hace 35 min · 24,50\u00a0€');
    expect(pantalla.preparados(mesa)).toBe(2);
    pantalla.ngOnDestroy();
  });

  it('con el mapa apagado no pide el plano y las mesas se ven en lista', () => {
    const leer = vi.fn(() => of(plano));
    const pantalla = crear(false, leer);
    expect(leer).not.toHaveBeenCalled();
    expect(pantalla.conMapa).toBe(false);
    expect(pantalla.enMapa).toBe(false);
    pantalla.ngOnDestroy();
  });

  it('si el plano no se puede leer (el administrador ha apagado el mapa), sigue con la lista', () => {
    const pantalla = crear(true, vi.fn(() => throwError(() => ({ status: 409 }))));
    expect(pantalla.mesas).toHaveLength(2);
    expect(pantalla.conMapa).toBe(false);
    pantalla.ngOnDestroy();
  });

  it('al tocar una mesa del plano: cobrar abre su cuenta y reservar pide la nota', () => {
    const pantalla = crear(true);
    const [ocupada, libre] = pantalla.mesas;

    pantalla.elegirMesa(ocupada);
    expect(pantalla.mesaElegida).toBe(ocupada);
    expect(pantalla.describir(ocupada)).toContain('2 pedidos preparados sin servir');
    pantalla.abrirCuenta(ocupada, 'cobro');
    expect(pantalla.mesaElegida).toBeNull();
    expect(pantalla.mesaCuenta).toBe(ocupada);
    expect(pantalla.cuenta?.id).toBe(9);

    pantalla.elegirMesa(libre);
    pantalla.reservarDesdePlano(libre, 'reservada');
    expect(pantalla.reservando).toBe(libre);
    pantalla.ngOnDestroy();
  });

  it('si llega un aviso mientras se escribe la nota de la reserva, el formulario sigue en la mesa recién leída', () => {
    const pantalla = crear(true);
    const libre = pantalla.mesas[1];
    pantalla.elegirMesa(libre);
    pantalla.reservarDesdePlano(libre, 'reservada');

    avisos.next();

    expect(pantalla.mesaElegida).not.toBe(libre);
    expect(pantalla.reservando).toBe(pantalla.mesaElegida);
    expect(pantalla.reservando?.id).toBe(4);
    pantalla.ngOnDestroy();
  });

  it('la vista elegida se recuerda en el navegador', () => {
    const pantalla = crear(true);
    pantalla.cambiarVista('lista');
    expect(localStorage.getItem('barhub.vistaMesas')).toBe('lista');
    expect(pantalla.enMapa).toBe(false);
    pantalla.cambiarVista('mapa');
    expect(localStorage.getItem('barhub.vistaMesas')).toBe('mapa');
    pantalla.ngOnDestroy();
  });
});
