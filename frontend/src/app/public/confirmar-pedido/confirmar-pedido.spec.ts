import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ConfirmarPedidoComponent } from './confirmar-pedido.component';
import type { ConfiguracionPago } from './pago.service';

/**
 * Confirmación del pedido y pago con tarjeta: sin claves no se ofrece, el importe lo pone el servidor,
 * el pedido lleva el id del pago y un pago cobrado no se vuelve a cobrar si el pedido no llega a crearse.
 */
describe('ConfirmarPedidoComponent', () => {
  const PAGO_PENDIENTE = 'barhub.pagoPendiente';
  const pedidoTemporal = {
    tipoPedido: 'RECOGER',
    telefonoContacto: '600000000',
    productos: [{ producto: { id: 1, nombre: 'Croquetas', precio: 2.5 }, cantidad: 2 }],
    precioTotal: 5
  };
  const conTarjeta: ConfiguracionPago = { tarjeta: true, clavePublica: 'pk_test_publica', pruebas: true };

  let postCrearSeguro: ReturnType<typeof vi.fn>;
  let crearIntento: ReturnType<typeof vi.fn>;
  let confirmCardPayment: ReturnType<typeof vi.fn>;
  let exito: ReturnType<typeof vi.fn>;
  /** Ajustes del local que devuelve el servicio: null salvo en las pruebas que los necesitan. */
  let ajustes: Record<string, unknown> | null;
  /** Cómo están las formas de pedir (GET /pedidos/disponibilidad): vacío salvo en las pruebas que lo necesitan. */
  let estados: Record<string, unknown>[];
  let facturas: { delPedido: ReturnType<typeof vi.fn> };

  function crear(configuracion: ConfiguracionPago): ConfirmarPedidoComponent {
    const componente = new ConfirmarPedidoComponent(
      { postCrearSeguro } as any,
      { navigate: vi.fn().mockResolvedValue(true) } as any,
      {
        t: (clave: string) => clave, idioma: () => 'es', precio: (valor: number) => `${valor} €`,
        delServidor: (mensaje: string, clave: string) => mensaje || clave,
        fecha: (valor: number, opciones: Intl.DateTimeFormatOptions) =>
          new Intl.DateTimeFormat('es-ES', { ...opciones, timeZone: 'UTC' }).format(new Date(valor))
      } as any,
      { configuracion: () => of(configuracion), crearIntento, cargarStripe: vi.fn() } as any,
      { exito, error: vi.fn() } as any,
      { obtener: () => of(ajustes) } as any,
      { estados: () => of(estados) } as any,
      facturas as any,
      { comoImagen: vi.fn().mockResolvedValue('data:image/png;base64,') } as any
    );
    vi.spyOn(componente, 'generarTicketPDF').mockImplementation(() => undefined);
    // pdfmake no se carga en las pruebas: basta con ver qué se descargaría
    vi.spyOn(componente, 'guardarPdf').mockResolvedValue(undefined);
    vi.spyOn(componente, 'showToastMessage').mockImplementation(() => undefined);
    componente.ngOnInit();
    return componente;
  }

  /** Con la tarjeta ya montada: Stripe.js sustituido por un doble. */
  function conTarjetaMontada(componente: ConfirmarPedidoComponent): void {
    componente.metodoPago = 'tarjeta';
    componente.aceptaCondiciones = true;
    componente.stripe = { confirmCardPayment } as any;
    componente.card = { id: 'tarjeta' } as any;
  }

  const enviado = (llamada = 0) => postCrearSeguro.mock.calls[llamada][0];

  beforeEach(() => {
    localStorage.clear();
    localStorage.setItem('pedidoTemporal', JSON.stringify(pedidoTemporal));
    postCrearSeguro = vi.fn().mockReturnValue(of({ id: 7 }));
    crearIntento = vi.fn().mockReturnValue(of({ id: 'pi_123', clientSecret: 'pi_123_secret', importe: 5 }));
    confirmCardPayment = vi.fn().mockResolvedValue({ paymentIntent: { id: 'pi_123', status: 'succeeded' } });
    exito = vi.fn();
    ajustes = null;
    estados = [];
    facturas = { delPedido: vi.fn().mockReturnValue(of([])) };
  });

  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
  });

  it('sin tarjeta en el servidor no se puede elegir y el pedido en efectivo va sin pago', async () => {
    const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });
    expect(componente.tarjetaDisponible).toBe(false);

    await componente.finalizarPedido();

    expect(crearIntento).not.toHaveBeenCalled();
    expect(enviado().metodo_pago).toBe('EFECTIVO');
    expect(enviado().pago_id).toBeNull();
    expect(componente.procesando).toBe(false);
  });

  it('cada línea lleva lo que se le quita y la nota; en la tabla salen en el idioma del cliente', async () => {
    localStorage.setItem('pedidoTemporal', JSON.stringify({
      ...pedidoTemporal,
      productos: [
        { producto: { id: 1, nombre: 'Croquetas', precio: 2.5 }, cantidad: 2 },
        { producto: { id: 9, nombre: 'Tortilla', precio: 3.5 }, cantidad: 1, sin: ['Cebolla', 'Pimiento'], nota: 'poco hecha' }
      ],
      precioTotal: 8.5
    }));
    const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });
    const lineas = componente.pedidoTemporal!.productos;
    expect(componente.sinTexto(lineas[0])).toBe('');
    expect(componente.sinTexto(lineas[1])).toBe('linea.sin');

    await componente.finalizarPedido();

    expect(enviado().detalles.map((d: any) => ({ id: d.id_producto, sin: d.sin, nota: d.nota }))).toEqual([
      { id: 1, sin: [], nota: null },
      { id: 9, sin: ['Cebolla', 'Pimiento'], nota: 'poco hecha' }
    ]);
  });

  it('con tarjeta, el servidor crea el intento, Stripe lo cobra y el pedido lleva el id del pago', async () => {
    const componente = crear(conTarjeta);
    expect(componente.tarjetaDisponible).toBe(true);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    // Solo producto y cantidad: el precio lo calcula el servidor
    expect(crearIntento).toHaveBeenCalledWith([{ id_producto: 1, cantidad: 2 }], 'RECOGER', null);
    expect(confirmCardPayment).toHaveBeenCalledWith('pi_123_secret', { payment_method: { card: componente.card } });
    expect(enviado().metodo_pago).toBe('TARJETA');
    expect(enviado().pago_id).toBe('pi_123');
    expect(localStorage.getItem(PAGO_PENDIENTE)).toBeNull();
  });

  it('con el pedido hecho se ve el aviso con su número y su total, y el acceso al seguimiento', async () => {
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    const aviso = exito.mock.calls[0][0];
    expect(aviso.titulo).toBe('confirmar.toast.exito');
    expect(aviso.mensaje).toBe('confirmar.exito.tarjeta');
    expect(aviso.detalles).toEqual([
      { etiqueta: 'confirmar.exito.numero', valor: 'BH-000007' },
      { etiqueta: 'confirmar.exito.total', valor: '5 €' }
    ]);
    expect(aviso.acciones.map((a: any) => a.texto)).toEqual(['confirmar.exito.seguir', 'confirmar.exito.ticket', 'confirmar.volver']);
    expect(localStorage.getItem('pedidoTemporal')).toBeNull();
  });

  it('el ticket no se descarga solo: sale con su botón, que no cierra el aviso', async () => {
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    expect(componente.generarTicketPDF).not.toHaveBeenCalled();
    const ticket = exito.mock.calls[0][0].acciones.find((a: any) => a.texto === 'confirmar.exito.ticket');
    expect(ticket.sinCerrar).toBe(true);
    ticket.alPulsar();
    expect(componente.generarTicketPDF).toHaveBeenCalledWith(7);
  });

  it('con las facturas encendidas, el ticket de un pago con tarjeta es su factura con el QR', async () => {
    ajustes = { nombre: 'Bar Pepe', direccion: 'Calle Mayor 1', cajaActiva: true, facturas: true };
    postCrearSeguro.mockReturnValue(of({ id: 7, token_seguimiento: 'token-7' }));
    facturas.delPedido.mockReturnValue(of([{
      id: 1, tipoFactura: 'F2', numSerie: 'T2026-000001', fechaExpedicion: '2026-12-15', fechaHora: '2026-12-15T21:30:05+01:00',
      nombreEmisor: 'Bar Pepe SL', nifEmisor: 'B12345674', lineas: [{ cantidad: 2, descripcion: 'Croquetas', importe: 5 }],
      baseImponible: 4.55, tipoIva: 10, cuotaIva: 0.45, total: 5, pedidoId: 7, rectificada: null, rectificadaFecha: null,
      anulada: false, qr: 'https://prewww2.aeat.es/wlpl/TIKE-CONT/ValidarQR?nif=B12345674', leyenda: 'VERI*FACTU', huella: 'A'
    }]));
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);
    await componente.finalizarPedido();

    const ticket = exito.mock.calls[0][0].acciones.find((a: any) => a.texto === 'confirmar.exito.ticket');
    await componente.descargarTicket(7, true, 'token-7');

    expect(ticket).toBeDefined();
    expect(facturas.delPedido).toHaveBeenCalledWith(7, 'token-7');
    expect(componente.generarTicketPDF).not.toHaveBeenCalled();
    expect(componente.guardarPdf).toHaveBeenCalledWith(expect.anything(), 'factura_T2026-000001.pdf');
  });

  it('si la factura no llega, sale el ticket de siempre', async () => {
    ajustes = { nombre: 'Bar Pepe', direccion: 'Calle Mayor 1', cajaActiva: true, facturas: true };
    facturas.delPedido.mockReturnValue(throwError(() => ({ status: 404 })));
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
    const componente = crear(conTarjeta);

    await componente.descargarTicket(7, true, null);

    expect(componente.generarTicketPDF).toHaveBeenCalledWith(7);
  });

  it('guarda en el navegador el enlace de seguimiento que devuelve el servidor', async () => {
    postCrearSeguro.mockReturnValue(of({ id: 7, token_seguimiento: 'token-del-pedido-7' }));
    const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });

    await componente.finalizarPedido();

    expect(JSON.parse(localStorage.getItem('barhub.misPedidos') ?? '[]').map((p: any) => [p.id, p.token]))
      .toEqual([[7, 'token-del-pedido-7']]);
  });

  it('si Stripe rechaza la tarjeta no se crea el pedido y se ve su mensaje', async () => {
    confirmCardPayment.mockResolvedValue({ error: { message: 'Tu tarjeta ha sido rechazada.' } });
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    expect(postCrearSeguro).not.toHaveBeenCalled();
    expect(componente.cardErrors).toBe('Tu tarjeta ha sido rechazada.');
    expect(componente.procesando).toBe(false);
  });

  it('si el pedido no llega a crearse, el reintento usa el mismo pago sin cobrar otra vez', async () => {
    postCrearSeguro
      .mockReturnValueOnce(throwError(() => ({ status: 0 })))
      .mockReturnValueOnce(of({ id: 8 }));
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();
    expect(JSON.parse(localStorage.getItem(PAGO_PENDIENTE)!).pagoId).toBe('pi_123');
    await componente.finalizarPedido();

    expect(crearIntento).toHaveBeenCalledTimes(1);
    expect(confirmCardPayment).toHaveBeenCalledTimes(1);
    expect(enviado(1).pago_id).toBe('pi_123');
    expect(localStorage.getItem(PAGO_PENDIENTE)).toBeNull();
  });

  it('un pago guardado para otro carrito no se reutiliza', async () => {
    localStorage.setItem(PAGO_PENDIENTE, JSON.stringify({ pagoId: 'pi_viejo', carrito: '1x5' }));
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    expect(confirmCardPayment).toHaveBeenCalledTimes(1);
    expect(enviado().pago_id).toBe('pi_123');
  });

  it('si el servidor rechaza el pago, se olvida: el siguiente intento cobra de nuevo', async () => {
    postCrearSeguro.mockReturnValue(throwError(() => ({ status: 409, error: { message: 'El pago no coincide con el pedido y se ha devuelto.' } })));
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);

    await componente.finalizarPedido();

    expect(localStorage.getItem(PAGO_PENDIENTE)).toBeNull();
    expect(componente.showToastMessage).toHaveBeenCalledWith('El pago no coincide con el pedido y se ha devuelto.', 'error');
  });

  it('con tarjeta, sin aceptar las condiciones de venta no se cobra', async () => {
    const componente = crear(conTarjeta);
    conTarjetaMontada(componente);
    componente.aceptaCondiciones = false;

    await componente.finalizarPedido();

    expect(crearIntento).not.toHaveBeenCalled();
    expect(postCrearSeguro).not.toHaveBeenCalled();
    expect(componente.showToastMessage).toHaveBeenCalledWith('confirmar.condiciones.falta', 'error');
  });

  it('sin la tarjeta escrita no se intenta cobrar', async () => {
    const componente = crear(conTarjeta);
    componente.metodoPago = 'tarjeta';
    componente.aceptaCondiciones = true;

    await componente.finalizarPedido();

    expect(crearIntento).not.toHaveBeenCalled();
    expect(postCrearSeguro).not.toHaveBeenCalled();
    expect(componente.showToastMessage).toHaveBeenCalledWith('confirmar.toast.tarjeta', 'error');
  });

  it('si el local solo acepta tarjeta, no se ofrece el efectivo y la tarjeta queda elegida', () => {
    ajustes = { pagoEfectivo: false, cajaActiva: true };
    const componente = crear(conTarjeta);

    expect(componente.efectivoPermitido).toBe(false);
    expect(componente.metodoPago).toBe('tarjeta');
    expect(componente.sinFormaDePago).toBe(false);
  });

  it('solo tarjeta y sin tarjeta en el servidor: no se puede pedir desde la app', async () => {
    ajustes = { pagoEfectivo: false, cajaActiva: true };
    const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });

    expect(componente.sinFormaDePago).toBe(true);
    await componente.finalizarPedido();
    expect(postCrearSeguro).not.toHaveBeenCalled();
  });

  it('a domicilio comprueba el mínimo y las bebidas del local antes de cobrar o de crear el pedido', async () => {
    ajustes = { pagoEfectivo: true, cajaActiva: true, domicilioMinimo: 10, domicilioExigeComida: true };
    const aDomicilio = (productos: unknown[]) => localStorage.setItem('pedidoTemporal', JSON.stringify({
      tipoPedido: 'DOMICILIO', direccionEnvio: 'Calle Mayor 1', telefonoContacto: '600000000', productos, precioTotal: 0
    }));

    aDomicilio([{ producto: { id: 1, nombre: 'Croquetas', precio: 2.5, tipoProducto: 'TAPA' }, cantidad: 2 }]);
    let componente = crear(conTarjeta);
    conTarjetaMontada(componente);
    await componente.finalizarPedido();
    expect(componente.showToastMessage).toHaveBeenCalledWith('domicilio.minimo', 'error');

    aDomicilio([{ producto: { id: 2, nombre: 'Cerveza', precio: 2.5, tipoProducto: 'BEBIDA' }, cantidad: 5 }]);
    componente = crear(conTarjeta);
    await componente.finalizarPedido();
    expect(componente.showToastMessage).toHaveBeenCalledWith('domicilio.soloBebidas', 'error');

    expect(crearIntento).not.toHaveBeenCalled();
    expect(postCrearSeguro).not.toHaveBeenCalled();

    // Justo el mínimo y con algo de comer: se pide
    aDomicilio([{ producto: { id: 1, nombre: 'Croquetas', precio: 2.5, tipoProducto: 'TAPA' }, cantidad: 4 }]);
    componente = crear(conTarjeta);
    componente.metodoPago = 'efectivo';
    await componente.finalizarPedido();
    expect(enviado().tipo_pedido).toBe('DOMICILIO');
  });

  it('enseña la hora a la que estará el pedido, no los minutos, y la pone al día mientras se espera', () => {
    vi.useFakeTimers();
    try {
      vi.setSystemTime(new Date('2026-12-12T15:00:10Z'));
      estados = [{ tipo: 'RECOGER', admite: true, abierto: true, minutos: 20 }];
      const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });
      expect(componente.horaEstimada).toBe('15:20');

      vi.advanceTimersByTime(60_000);
      expect(componente.horaEstimada).toBe('15:21');

      componente.ngOnDestroy();
      vi.advanceTimersByTime(60_000);
      expect(componente.horaEstimada).toBe('15:21');
    } finally {
      vi.useRealTimers();
    }
  });

  it('sin estimación del local, o si ahora no se puede pedir, no se enseña hora', () => {
    estados = [{ tipo: 'RECOGER', admite: true, abierto: true, minutos: null }];
    expect(crear({ tarjeta: false, clavePublica: null, pruebas: true }).horaEstimada).toBeNull();

    estados = [{ tipo: 'RECOGER', admite: true, abierto: false, minutos: 20 }];
    expect(crear({ tarjeta: false, clavePublica: null, pruebas: true }).horaEstimada).toBeNull();
  });

  describe('en la mesa', () => {
    const enMesa = { ...pedidoTemporal, tipoPedido: 'MESA', idMesa: 3, tokenMesa: 'token-mesa-3', telefonoContacto: null };

    it('envía el nombre del comensal y el id de este navegador, y lo recuerda para el siguiente pedido', async () => {
      localStorage.setItem('pedidoTemporal', JSON.stringify(enMesa));
      const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });
      expect(componente.esMesa).toBe(true);
      expect(componente.pideNombre).toBe(true);
      componente.comensal.nombre = '  Juan  ';

      await componente.finalizarPedido();

      expect(enviado().comensal).toBe('Juan');
      expect(enviado().comensal_id).toBe(componente.comensal.id);
      expect(JSON.parse(localStorage.getItem('barhub.comensal')!)).toEqual({ id: componente.comensal.id, nombre: 'Juan' });
    });

    it('sin nombre, o si el local no separa la cuenta, no envía comensal', async () => {
      localStorage.setItem('pedidoTemporal', JSON.stringify(enMesa));
      await crear({ tarjeta: false, clavePublica: null, pruebas: true }).finalizarPedido();
      expect(enviado(0).comensal).toBeNull();
      expect(enviado(0).comensal_id).toBeNull();

      ajustes = { cuentaPorComensal: false, pagoEfectivo: true };
      localStorage.setItem('pedidoTemporal', JSON.stringify(enMesa));
      const sinComensales = crear({ tarjeta: false, clavePublica: null, pruebas: true });
      sinComensales.comensal.nombre = 'Juan';
      expect(sinComensales.pideNombre).toBe(false);
      await sinComensales.finalizarPedido();
      expect(enviado(1).comensal).toBeNull();
    });

    it('fuera de la mesa no se pide el nombre', () => {
      const componente = crear({ tarjeta: false, clavePublica: null, pruebas: true });
      componente.comensal.nombre = 'Juan';
      expect(componente.pideNombre).toBe(false);
    });
  });
});
