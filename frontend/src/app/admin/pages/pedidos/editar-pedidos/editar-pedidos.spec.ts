import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { EditarPedidoComponent } from './editar-pedidos.component';
import { Pedido } from '../interface/pedido';

/** Edición de un pedido desde el panel, probada sobre la clase (sin pintar la plantilla). */
describe('EditarPedidoComponent', () => {
  const pedidoService = { getId: vi.fn(), put: vi.fn(), cancelar: vi.fn() };
  const avisos = { error: vi.fn(), flotante: vi.fn() };
  const navigate = vi.fn().mockResolvedValue(true);

  const pedido = (cambios: Partial<Pedido> = {}): Pedido => ({
    id: 7, estado: 'PENDIENTE', estado_pago: 'COMPLETADO', fecha: '2026-12-06T13:00:00',
    tipo_pedido: 'DOMICILIO', direccion_envio: 'Calle Mayor 1', telefono_contacto: '600000000',
    precio_total: 12.5, ...cambios
  });

  function crear(datos: Pedido) {
    pedidoService.getId.mockReturnValue(of(datos));
    const pantalla = new EditarPedidoComponent(
      { params: of({ id: 7 }) } as any,
      new FormBuilder(),
      { navigate } as any,
      pedidoService as any,
      avisos as any
    );
    pantalla.ngOnInit();
    return pantalla;
  }

  beforeEach(() => {
    Object.values(pedidoService).forEach(f => f.mockReset());
    navigate.mockClear();
    avisos.error.mockReset();
    avisos.flotante.mockReset();
    pedidoService.put.mockReturnValue(of({}));
  });

  it('carga el pedido y solo envía lo que el servidor deja cambiar, con los valores de sus enums', () => {
    const pantalla = crear(pedido());
    expect(pantalla.tipo).toBe('DOMICILIO');
    expect(pantalla.total).toBe(12.5);
    expect(pantalla.formulario.value.estado_pago).toBe('COMPLETADO');

    pantalla.formulario.patchValue({ estado: 'DE_CAMINO', direccion_envio: '  Calle Mayor 2 ' });
    pantalla.guardar();

    expect(pedidoService.put).toHaveBeenCalledWith({
      id: 7, estado: 'DE_CAMINO', estado_pago: 'COMPLETADO',
      direccion_envio: 'Calle Mayor 2', telefono_contacto: '600000000'
    });
    expect(navigate).toHaveBeenCalledWith(['/admin/gestionar-pedidos']);
  });

  it('en mesa no envía dirección ni teléfono, y lee en minúsculas lo que llegue así', () => {
    const pantalla = crear(pedido({ tipo_pedido: 'MESA', id_mesa: 4, estado: 'servido' as any }));
    expect(pantalla.formulario.value.estado).toBe('SERVIDO');

    pantalla.guardar();
    const enviado = pedidoService.put.mock.calls[0][0];
    expect(enviado).not.toHaveProperty('direccion_envio');
    expect(enviado).not.toHaveProperty('telefono_contacto');
    expect(enviado).not.toHaveProperty('precio_total');
  });

  it('si el servidor lo rechaza, muestra su mensaje y deja volver a intentarlo', () => {
    pedidoService.put.mockReturnValue(throwError(() => ({ error: { message: 'Pedido no encontrado.' } })));
    const pantalla = crear(pedido({ tipo_pedido: 'RECOGER' }));
    pantalla.guardar();

    expect(pantalla.error).toBe('Pedido no encontrado.');
    expect(pantalla.guardando).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('ofrece solo los pasos de su tipo y el cobro en efectivo; con tarjeta el cobro no se toca', () => {
    const conTarjeta = crear(pedido({ estado: 'DE_CAMINO', metodo_pago: 'TARJETA' }));
    expect(conTarjeta.estados).toEqual(['PREPARADO', 'DE_CAMINO', 'SERVIDO']);
    expect(conTarjeta.estadosPago).toEqual(['COMPLETADO']);

    const enEfectivo = crear(pedido({ tipo_pedido: 'RECOGER', metodo_pago: 'efectivo', estado_pago: 'PENDIENTE' }));
    expect(enEfectivo.estados).toEqual(['PENDIENTE', 'LISTO_PARA_RECOGER', 'SERVIDO']);
    expect(enEfectivo.estadosPago).toEqual(['PENDIENTE', 'COMPLETADO']);
  });

  it('cancela con motivo, avisa del dinero que hay que devolver y un pedido cancelado ya no se edita', () => {
    pedidoService.cancelar.mockReturnValue(of({ pedido: { id: 7 }, aviso: 'Devuelve 12,50 € en efectivo al cliente.' }));
    const pantalla = crear(pedido());
    expect(pantalla.cancelable).toBe(true);

    pantalla.cancelar();
    expect(pedidoService.cancelar).not.toHaveBeenCalled();

    pantalla.motivoCancelacion = 'CLIENTE_SE_HA_IDO';
    pantalla.notaCancelacion = ' no contestaba ';
    pantalla.cancelar();
    expect(pedidoService.cancelar).toHaveBeenCalledWith(7, 'CLIENTE_SE_HA_IDO', 'no contestaba');
    expect(avisos.error).toHaveBeenCalledWith({ titulo: 'Pedido #7 cancelado', mensaje: 'Devuelve 12,50 € en efectivo al cliente.' });
    expect(navigate).toHaveBeenCalledWith(['/admin/gestionar-pedidos']);

    const cancelado = crear(pedido({ estado: 'CANCELADO', motivo_cancelacion: 'AGOTADO' }));
    expect(cancelado.cancelable).toBe(false);
    expect(cancelado.formulario.disabled).toBe(true);
  });
});
