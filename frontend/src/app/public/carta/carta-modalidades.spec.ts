import { of } from 'rxjs';
import { vi } from 'vitest';

import { CartaComponent } from './carta.component';
import { AjustesLocal } from '../../services/ajustes.service';
import { traducir, traducirSiExiste } from '../../shared/i18n/textos';

/** Formas de pedir y dirección de recogida según los ajustes del local, probadas sobre la clase. */
describe('CartaComponent: ajustes del local', () => {
  const idiomas = {
    idioma: () => 'es',
    t: (clave: any, parametros?: any) => traducir('es', clave, parametros),
    tSiExiste: (clave: string, porDefecto: string) => traducirSiExiste('es', clave, porDefecto),
    precio: (valor: number) => `${valor.toFixed(2).replace('.', ',')} €`
  };

  function ajustes(cambios: Partial<AjustesLocal> = {}): AjustesLocal {
    return {
      nombre: 'Bar Pepe', presentacionEs: 'Tapas.', presentacionPt: null, presentacionEn: null,
      horarioEs: 'L-D', horarioPt: null, horarioEn: null, direccion: 'Calle Mayor 1, 06001 Badajoz',
      enlaceMaps: null, telefono: null, correo: null, instagram: null, facebook: null, tiktok: null, x: null,
      carrusel: true, pedidoEnMesa: true, pedidoRecoger: true, pedidoDomicilio: true, pagoEfectivo: true,
      cajaActiva: true, pantallaCocina: true, cuentasCliente: true, colorPrincipal: null, colorAcento: null,
      titular: null, nif: null, ...cambios
    };
  }

  function crear(valor: AjustesLocal | null, parametros: Record<string, string> = {}, personal = false): CartaComponent {
    const carta = new CartaComponent(
      { isLoggedIn: () => false, hasRole: () => personal } as any,
      { get: () => of([]) } as any,
      { get: () => of([]) } as any,
      {} as any,
      { queryParams: of(parametros) } as any,
      {} as any,
      {} as any,
      idiomas as any,
      { obtener: () => of(valor) } as any,
      { estados: () => of([]) } as any
    );
    vi.spyOn(carta, 'showToastMessage').mockImplementation(() => undefined);
    carta.ngOnInit();
    return carta;
  }

  it('solo ofrece las formas de pedir que acepta el local', () => {
    const carta = crear(ajustes({ pedidoDomicilio: false }));
    expect(carta.admite('MESA')).toBe(true);
    expect(carta.admite('RECOGER')).toBe(true);
    expect(carta.admite('DOMICILIO')).toBe(false);

    carta.seleccionarTipoPedido('DOMICILIO');
    expect(carta.tipoPedido).toBe('MESA');
  });

  it('si el local no acepta pedidos en mesa, empieza por la primera que sí, aunque se entre por el QR', () => {
    const carta = crear(ajustes({ pedidoEnMesa: false }), { mesa: '4' });
    expect(carta.tipoPedido).toBe('RECOGER');
    expect(carta.mesaBloqueadaPorQr).toBe(false);
  });

  it('mientras llegan los ajustes se ofrecen todas', () => {
    const carta = crear(null);
    expect(['MESA', 'RECOGER', 'DOMICILIO'].every(t => carta.admite(t as any))).toBe(true);
  });

  it('para recoger, la dirección es la del local', () => {
    const carta = crear(ajustes());
    carta.seleccionarTipoPedido('RECOGER');
    expect(carta.direccionRecogida).toBe('Calle Mayor 1, 06001 Badajoz');
    expect(carta.direccionCompleta).toBe('Calle Mayor 1, 06001 Badajoz');
    expect(carta.googleMapsUrl).toContain(encodeURIComponent('Calle Mayor 1, 06001 Badajoz'));
  });

  it('con el QR de la mesa (id y token) el cliente pide en esa mesa', () => {
    const carta = crear(ajustes(), { mesa: '4', t: 'token-de-la-mesa-4ab' });
    expect(carta.tipoPedido).toBe('MESA');
    expect(carta.idMesa).toBe(4);
    expect(carta.tokenMesa).toBe('token-de-la-mesa-4ab');
    expect(carta.mesaBloqueadaPorQr).toBe(true);
    expect(carta.datosServicioCompletos).toBe(true);
  });

  it('un cliente sin el token del QR no puede pedir en mesa, aunque elija una', () => {
    const carta = crear(ajustes(), { mesa: '4' });
    expect(carta.mesaBloqueadaPorQr).toBe(false);
    expect(carta.showToastMessage).toHaveBeenCalled();

    carta.seleccionarTipoPedido('MESA');
    carta.idMesa = 4;
    expect(carta.datosServicioCompletos).toBe(false);
    expect(carta.getMensajeAdvertencia()).toBe(traducir('es', 'carta.falta.qr'));

    const conTokenRaro = crear(ajustes(), { mesa: '4', t: '<script>' });
    expect(conTokenRaro.tokenMesa).toBeNull();
    expect(conTokenRaro.mesaBloqueadaPorQr).toBe(false);
  });

  it('el personal elige cualquier mesa sin QR', () => {
    const carta = crear(ajustes(), {}, true);
    carta.seleccionarTipoPedido('MESA');
    carta.idMesa = 2;
    expect(carta.datosServicioCompletos).toBe(true);
    expect(carta.tokenMesa).toBeNull();
  });

  it('a domicilio enseña las condiciones del local y no deja seguir hasta cumplirlas', () => {
    const carta = crear(ajustes({ domicilioMinimo: 10, domicilioExigeComida: true }));
    const cerveza = { id: 2, nombre: 'Cerveza', descripcion: '', precio: 2.5, imagen: '', tipoProducto: 'BEBIDA' };
    const tortilla = { id: 1, nombre: 'Tortilla', descripcion: '', precio: 4.5, imagen: '', tipoProducto: 'TAPA' };
    carta.seleccionarTipoPedido('DOMICILIO');
    expect(carta.condicionesDomicilio).toEqual(['Pedido mínimo a domicilio: 10,00 €.', 'Las bebidas, con algo de comer.']);

    carta.productosSeleccionados = [{ producto: tortilla, cantidad: 2, sin: [], nota: '' }];
    expect(carta.avisoDomicilio).toBe('Pedido mínimo a domicilio: 10,00 €. Te faltan 1,00 €.');

    carta.productosSeleccionados = [{ producto: cerveza, cantidad: 6, sin: [], nota: '' }];
    expect(carta.avisoDomicilio).toBe('A domicilio no se pueden pedir solo bebidas: añade algo de comer.');

    carta.productosSeleccionados.push({ producto: tortilla, cantidad: 1, sin: [], nota: '' });
    expect(carta.avisoDomicilio).toBeNull();

    // Para recoger no hay condiciones
    carta.productosSeleccionados = [{ producto: cerveza, cantidad: 1, sin: [], nota: '' }];
    carta.seleccionarTipoPedido('RECOGER');
    expect(carta.avisoDomicilio).toBeNull();
  });
});
