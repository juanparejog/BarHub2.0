import { test, expect } from './fixtures';

/**
 * Seguir y cancelar sin cuenta: quien pide recibe el enlace de seguimiento de su pedido, lo abre sin
 * registrarse y lo cancela en los primeros minutos. El tiempo lo dan los ajustes del local (2 minutos
 * si no se ha cambiado).
 */
test('sin cuenta, el cliente sigue su pedido por el enlace y lo cancela en los primeros minutos', async ({ page, request }) => {
  const ajustes = (await (await request.get('/api/ajustes')).json()) as
    { pedidoRecoger?: boolean; pagoEfectivo?: boolean; cancelacionClienteMinutos?: number };
  test.skip(!ajustes.pedidoRecoger || !ajustes.pagoEfectivo || !ajustes.cancelacionClienteMinutos,
    'hace falta que el local acepte recoger en efectivo y dé minutos para cancelar');
  const productos = (await (await request.get('/api/productos/')).json()) as { id: number }[];

  const respuesta = await request.post('/api/pedidos', {
    data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO',
      detalles: [{ id_producto: productos[0].id, cantidad: 1 }] },
  });
  expect(respuesta.status()).toBe(201);
  const pedido = (await respuesta.json()) as { id: number; token_seguimiento: string };
  expect(pedido.token_seguimiento).toBeTruthy();

  await page.goto(`/seguimiento-pedidos?pedido=${pedido.id}&t=${pedido.token_seguimiento}`);
  const tarjeta = page.locator('.pedido-card').filter({ hasText: new RegExp(`Pedido #${pedido.id}(?!\\d)`) });
  await expect(tarjeta).toBeVisible();
  await tarjeta.getByRole('button', { name: 'Cancelar pedido' }).click();
  await page.getByRole('button', { name: 'Sí, cancelarlo' }).click();
  await expect(tarjeta.locator('.pedido-cancelado-motivo')).toContainText('lo has cancelado tú');

  // Con otro token no se ve, y ya cancelado no se cancela otra vez
  expect((await request.get(`/api/pedidos/${pedido.id}/seguimiento?t=token-inventado-0123456`)).status()).toBe(404);
  expect((await request.post(`/api/pedidos/${pedido.id}/seguimiento/cancelar`,
    { data: { token: pedido.token_seguimiento } })).status()).toBe(409);
});
