import { test, expect, ADMIN, iniciarSesion } from './fixtures';

/**
 * Funciones del local: con la pantalla de cocina y la caja apagadas, el menú no las enseña, sus
 * pantallas no abren aunque se escriba la dirección y el servidor no deja abrir la caja; los pedidos
 * se avanzan desde la sala. Los ajustes se dejan como estaban al terminar, aunque algo falle.
 */
test('una función apagada no sale en el menú, su pantalla no abre y la sala avanza los pedidos', async ({ page, request }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  test.skip(!originales['pedidoRecoger'] || !originales['pagoEfectivo'], 'hace falta que el local acepte recoger en efectivo');

  const apagados = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, pantallaCocina: false, cajaActiva: false },
  });
  expect(apagados.ok(), 'guardar los ajustes con la cocina y la caja apagadas').toBe(true);
  try {
    // Un pedido para recoger que nadie avanzaría sin la pantalla de cocina
    const productos = (await (await request.get('/api/productos/')).json()) as { id: number }[];
    const respuesta = await request.post('/api/pedidos', {
      data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO',
        detalles: [{ id_producto: productos[0].id, cantidad: 1 }] },
    });
    expect(respuesta.status()).toBe(201);
    const pedido = (await respuesta.json()) as { id: number };

    // Recarga la web para leer los ajustes nuevos
    await page.goto('/home');
    const menu = page.locator('nav');
    await expect(menu.getByRole('link', { name: 'Estado mesas', exact: true })).toBeVisible();
    await expect(menu.getByRole('link', { name: 'Comandas', exact: true })).toHaveCount(0);
    await expect(menu.getByRole('link', { name: 'Caja', exact: true })).toHaveCount(0);

    // Por la dirección tampoco: vuelve al inicio
    await page.goto('/empleado/gestionar-comandas');
    await expect(page).toHaveURL(/\/home$/);
    await page.goto('/empleado/gestionar-caja');
    await expect(page).toHaveURL(/\/home$/);
    const caja = await request.post('/api/caja/abrir', { headers: personal, data: { montoInicial: 100 } });
    expect(caja.status()).toBe(409);

    // La sala avanza el pedido
    await page.goto('/empleado/gestionar-mesas');
    const tarjeta = page.getByTestId(`pedido-sala-${pedido.id}`);
    await expect(tarjeta).toBeVisible();
    await tarjeta.getByRole('button', { name: 'Servido', exact: true }).click();
    await expect(tarjeta).toHaveCount(0);
    const visto = (await (await request.get(`/api/pedidos/${pedido.id}`, { headers: personal })).json()) as { estado: string };
    expect(visto.estado).toBe('SERVIDO');
  } finally {
    const restaurados = await request.put('/api/ajustes', { headers: personal, data: originales });
    expect(restaurados.ok(), 'dejar los ajustes como estaban').toBe(true);
  }
});
