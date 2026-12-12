import { test, expect, ADMIN, iniciarSesion } from './fixtures';

interface Ingrediente { id: number; nombre: string; estado: string; productos: string[] }

/**
 * Ingredientes agotados: con «Ingredientes y proveedores» encendido, el personal marca en su pantalla
 * la cebolla como agotada y el gazpacho se pide sin ella sin que el cliente haga nada; con la patata
 * agotada, la tortilla sale agotada en la carta y no se puede pedir. Usa la tortilla y el gazpacho de
 * los datos de demostración. Los ingredientes y los ajustes se dejan como estaban, aunque algo falle.
 */
test('un ingrediente agotado se quita solo si se puede quitar y, si no, agota el producto', async ({ page, request }) => {
  const productos = (await (await request.get('/api/productos/')).json()) as
    { id: number; nombre: string; ingredientes?: { nombre: string; quitable: boolean }[] }[];
  const tortilla = productos.find(p => p.nombre === 'Tortilla');
  const gazpacho = productos.find(p => p.nombre === 'Gazpacho');
  test.skip(!tortilla?.ingredientes?.some(i => i.nombre === 'Patata' && !i.quitable)
    || !gazpacho?.ingredientes?.some(i => i.nombre === 'Cebolla' && i.quitable),
  'hace falta la tortilla (patata fija) y el gazpacho (cebolla quitable) de demostración');

  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  test.skip(!originales['pedidoRecoger'] || !originales['pagoEfectivo'], 'hace falta que el local acepte recoger en efectivo');
  const pedir = (id: number) => request.post('/api/pedidos', {
    data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO',
      detalles: [{ id_producto: id, cantidad: 1 }] },
  });

  // Apagada, la pantalla no abre; y no se puede encender sin el stock
  const apagada = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, ingredientesProveedores: false },
  });
  expect(apagada.ok()).toBe(true);
  expect((await request.get('/api/ingredientes', { headers: personal })).status()).toBe(409);
  const sinStock = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, stockProductos: false, ingredientesProveedores: true },
  });
  expect(sinStock.status()).toBe(400);
  expect(await sinStock.text()).toContain('necesita «Stock de productos»');

  const encendida = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, stockProductos: true, ingredientesProveedores: true },
  });
  expect(encendida.ok(), 'encender los ingredientes').toBe(true);
  const catalogo = (await (await request.get('/api/ingredientes', { headers: personal })).json()) as Ingrediente[];
  const cebolla = catalogo.find(i => i.nombre === 'Cebolla')!;
  const patata = catalogo.find(i => i.nombre === 'Patata')!;
  expect(cebolla.productos).toEqual(expect.arrayContaining(['Gazpacho', 'Tortilla']));
  try {
    // La pantalla de ingredientes: la cebolla, agotada
    await page.goto('/home');
    await page.locator('nav').getByRole('link', { name: 'Ingredientes', exact: true }).click();
    await expect(page).toHaveURL(/\/empleado\/ingredientes$/);
    await page.getByRole('searchbox', { name: 'Buscar ingrediente' }).fill('cebolla');
    const fila = page.getByTestId(`ingrediente-${cebolla.id}`);
    await fila.getByTestId(`estado-${cebolla.id}-AGOTADO`).click();
    await expect(fila.getByTestId(`estado-${cebolla.id}-AGOTADO`)).toHaveAttribute('aria-pressed', 'true');

    // El gazpacho se pide sin cebolla aunque el cliente no la quite, y la ficha lo dice
    const conCebollaAgotada = await pedir(gazpacho!.id);
    expect(conCebollaAgotada.status()).toBe(201);
    const pedido = (await conCebollaAgotada.json()) as { detalles: { sin: string[] }[] };
    expect(pedido.detalles[0].sin).toContain('Cebolla');

    await page.goto('/carta');
    await page.getByRole('button', { name: 'Para Recoger' }).click();
    await page.locator('#telefonoRecoger').fill('600000000');
    await page.getByRole('searchbox', { name: 'Buscar en la carta' }).fill('Gazpacho');
    await page.locator('.product-card').getByRole('button', { name: 'Gazpacho', exact: true }).click();
    const ficha = page.getByRole('dialog', { name: 'Gazpacho' });
    await expect(ficha.getByTestId('ingrediente-agotado')).toHaveText('Cebolla (agotado)');
    await expect(ficha.getByRole('checkbox', { name: 'Cebolla (agotado)' })).toBeDisabled();
    await ficha.getByRole('button', { name: /^Añadir/ }).click();
    await page.getByRole('button', { name: 'Confirmar Pedido' }).click();
    await expect(page.getByText('Sin cebolla')).toBeVisible();

    // Con la patata agotada, la tortilla no se puede pedir y la carta la enseña agotada
    const patataAgotada = await request.put(`/api/ingredientes/${patata.id}/estado`, {
      headers: personal, data: { estado: 'AGOTADO' },
    });
    expect(patataAgotada.ok()).toBe(true);
    const sinPatata = await pedir(tortilla!.id);
    expect(sinPatata.status()).toBe(400);
    expect(((await sinPatata.json()) as { message: string }).message).toContain('se ha acabado «Patata»');

    await page.goto('/carta');
    await page.getByRole('searchbox', { name: 'Buscar en la carta' }).fill('Tortilla');
    const tarjeta = page.locator('.product-card').filter({ hasText: 'Tortilla' }).first();
    await expect(tarjeta.getByTestId('producto-agotado')).toBeVisible();
    await expect(tarjeta.getByRole('button', { name: 'Añadir' })).toBeDisabled();
  } finally {
    for (const ingrediente of [cebolla, patata]) {
      const vuelta = await request.put(`/api/ingredientes/${ingrediente.id}/estado`, {
        headers: personal, data: { estado: ingrediente.estado },
      });
      expect(vuelta.ok(), `dejar ${ingrediente.nombre} como estaba`).toBe(true);
    }
    const restaurados = await request.put('/api/ajustes', { headers: personal, data: originales });
    expect(restaurados.ok(), 'dejar los ajustes como estaban').toBe(true);
  }
});
