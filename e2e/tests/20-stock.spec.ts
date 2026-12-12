import { test, expect, ADMIN, iniciarSesion } from './fixtures';

interface Stock { id: number; nombre: string; unidades: number | null; minimo: number | null; agotado: boolean }

/**
 * Stock de productos: con la función encendida, el personal pone las unidades en su pantalla, cada
 * pedido las descuenta, sin unidades el producto sale agotado en la carta y no se puede pedir, y al
 * cancelar vuelven. El producto y los ajustes se dejan como estaban, aunque algo falle.
 */
test('las unidades bajan con los pedidos, lo agotado no se puede pedir y vuelven al cancelar', async ({ page, request }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  test.skip(!originales['pedidoRecoger'] || !originales['pagoEfectivo'], 'hace falta que el local acepte recoger en efectivo');

  // Apagado, la pantalla no abre y el servidor la rechaza
  const apagado = await request.put('/api/ajustes', { headers: personal, data: { ...originales, stockProductos: false } });
  expect(apagado.ok()).toBe(true);
  expect((await request.get('/api/stock', { headers: personal })).status()).toBe(409);

  const encendido = await request.put('/api/ajustes', { headers: personal, data: { ...originales, stockProductos: true } });
  expect(encendido.ok(), 'encender el stock de productos').toBe(true);
  const lista = (await (await request.get('/api/stock', { headers: personal })).json()) as Stock[];
  const producto = lista[0];
  const pedirUnidades = (cantidad: number) => request.post('/api/pedidos', {
    data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO',
      detalles: [{ id_producto: producto.id, cantidad }] },
  });
  try {
    const puesto = await request.put(`/api/stock/${producto.id}`, {
      headers: personal, data: { unidades: 2, minimo: 1, agotado: false },
    });
    expect(puesto.ok()).toBe(true);

    // La pantalla de stock: +1
    await page.goto('/home');
    await page.locator('nav').getByRole('link', { name: 'Stock', exact: true }).click();
    await expect(page).toHaveURL(/\/empleado\/stock$/);
    const fila = page.getByTestId(`stock-${producto.id}`);
    await expect(fila.getByTestId(`stock-unidades-${producto.id}`)).toHaveText('2');
    await fila.getByRole('button', { name: `Sumar una unidad a ${producto.nombre}` }).click();
    await expect(fila.getByTestId(`stock-unidades-${producto.id}`)).toHaveText('3');

    // Un pedido se lleva las tres: la pantalla lo ve sola y la carta lo enseña agotado
    const pedido = await pedirUnidades(3);
    expect(pedido.status()).toBe(201);
    const { id } = (await pedido.json()) as { id: number };
    await expect(fila.getByTestId(`stock-unidades-${producto.id}`)).toHaveText('0');
    await expect(fila).toContainText('Agotado');

    const otro = await pedirUnidades(1);
    expect(otro.status()).toBe(400);
    expect(((await otro.json()) as { message: string }).message).toContain('está agotado');

    await page.goto('/carta');
    await page.getByRole('searchbox', { name: 'Buscar en la carta' }).fill(producto.nombre);
    const tarjeta = page.locator('.product-card').filter({ hasText: producto.nombre }).first();
    await expect(tarjeta.getByTestId('producto-agotado')).toBeVisible();
    await expect(tarjeta.getByRole('button', { name: 'Añadir' })).toBeDisabled();

    // Al cancelar, las unidades vuelven
    const cancelado = await request.post(`/api/pedidos/${id}/cancelar`, {
      headers: personal, data: { motivo: 'ERROR_AL_PEDIR' },
    });
    expect(cancelado.ok()).toBe(true);
    const despues = (await (await request.get('/api/stock', { headers: personal })).json()) as Stock[];
    expect(despues.find(p => p.id === producto.id)?.unidades).toBe(3);
  } finally {
    const producto0 = await request.put(`/api/stock/${producto.id}`, {
      headers: personal, data: { unidades: producto.unidades, minimo: producto.minimo, agotado: producto.agotado },
    });
    expect(producto0.ok(), 'dejar el producto como estaba').toBe(true);
    const restaurados = await request.put('/api/ajustes', { headers: personal, data: originales });
    expect(restaurados.ok(), 'dejar los ajustes como estaban').toBe(true);
  }
});
