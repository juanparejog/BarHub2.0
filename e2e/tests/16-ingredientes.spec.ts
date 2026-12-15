import { test, expect, ADMIN, iniciarSesion, crearClienteConfirmado } from './fixtures';

/**
 * Ficha del producto: el cliente pide la tortilla sin cebolla y con una nota; la confirmación, el
 * pedido guardado y la comanda lo dicen. Usa la tortilla de los datos de demostración (patata y
 * huevo fijos, cebolla quitable).
 */
test('el cliente quita la cebolla de la tortilla y escribe una nota, y la cocina lo ve en la comanda', async ({ page, request }) => {
  const productos = (await (await request.get('/api/productos/')).json()) as
    { id: number; nombre: string; ingredientes?: { nombre: string; quitable: boolean }[] }[];
  const tortilla = productos.find(p => p.nombre === 'Tortilla');
  test.skip(!tortilla?.ingredientes?.some(i => i.nombre === 'Cebolla' && i.quitable),
    'hace falta la tortilla de demostración con la cebolla quitable');

  const cliente = await crearClienteConfirmado(request, 'ing');
  await iniciarSesion(page, cliente.usuario, cliente.clave);
  await page.getByRole('button', { name: 'Para Recoger' }).click();
  await page.locator('#telefonoRecoger').fill('600000000');
  await page.getByRole('searchbox', { name: 'Buscar en la carta' }).fill('Tortilla');

  // El nombre abre la ficha: los ingredientes fijos sin casilla, los quitables con ella
  await page.locator('.product-card').getByRole('button', { name: 'Tortilla', exact: true }).click();
  const ficha = page.getByRole('dialog', { name: 'Tortilla' });
  await expect(ficha).toBeVisible();
  await expect(ficha).toContainText('Patata');
  await expect(ficha.getByRole('checkbox', { name: 'Patata' })).toHaveCount(0);
  await ficha.getByRole('checkbox', { name: 'Cebolla' }).uncheck();
  await ficha.getByLabel('Nota para la cocina (opcional)').fill('Bien cuajada');
  await ficha.getByRole('button', { name: /^Añadir/ }).click();
  await expect(ficha).toBeHidden();
  await expect(page.locator('.cart-items-count')).toContainText('1');

  await page.getByRole('button', { name: 'Confirmar Pedido' }).click();
  await expect(page).toHaveURL(/\/confirmar-pedido$/);
  await expect(page.getByText('Sin cebolla')).toBeVisible();
  await expect(page.getByText('Nota: Bien cuajada')).toBeVisible();
  await page.getByRole('button', { name: 'Confirmar y Finalizar Pedido' }).click();
  const hecho = page.getByRole('dialog', { name: '¡Pedido realizado con éxito!' });
  await expect(hecho).toBeVisible();
  const idPedido = Number(/BH-(\d+)/.exec(await hecho.innerText())![1]);

  // Así queda guardado: el ingrediente con el nombre que le dio el bar
  const login = await request.post('/api/auth/login', { data: { username: cliente.usuario, password: cliente.clave } });
  const token = (await login.json()).token as string;
  const mios = (await (await request.get('/api/pedidos/mis-pedidos', { headers: { Authorization: `Bearer ${token}` } })).json()) as
    { id: number; detalles: { sin: string[]; nota: string | null }[] }[];
  const linea = mios.find(p => p.id === idPedido)!.detalles[0];
  expect(linea.sin).toEqual(['Cebolla']);
  expect(linea.nota).toBe('Bien cuajada');

  // Y así lo ve la cocina
  await page.context().clearCookies();
  await page.evaluate(() => localStorage.clear());
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  await page.goto('/empleado/gestionar-comandas');
  const comanda = page.locator('.comanda-kds-card').filter({
    has: page.locator('.pedido-num', { hasText: new RegExp(`#${idPedido}(?!\\d)`) }),
  });
  await expect(comanda.locator('.linea-sin')).toContainText('SIN CEBOLLA');
  await expect(comanda.locator('.linea-nota')).toContainText('Bien cuajada');
});

test('no se puede pedir sin un ingrediente que no es quitable, ni con una nota de más de 100 caracteres', async ({ request }) => {
  const productos = (await (await request.get('/api/productos/')).json()) as
    { id: number; nombre: string; ingredientes?: { nombre: string; quitable: boolean }[] }[];
  const tortilla = productos.find(p => p.nombre === 'Tortilla');
  test.skip(!tortilla?.ingredientes?.some(i => i.nombre === 'Patata' && !i.quitable),
    'hace falta la tortilla de demostración con la patata fija');

  const pedir = (detalle: Record<string, unknown>) => request.post('/api/pedidos', {
    data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', detalles: [{ id_producto: tortilla!.id, cantidad: 1, ...detalle }] },
  });
  const sinPatata = await pedir({ sin: ['Patata'] });
  expect(sinPatata.status()).toBe(400);
  expect(await sinPatata.text()).toContain('No se puede quitar');
  expect((await pedir({ nota: 'x'.repeat(101) })).status()).toBe(400);
});
