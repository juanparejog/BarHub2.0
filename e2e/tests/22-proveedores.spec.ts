import { test, expect, ADMIN, iniciarSesion } from './fixtures';

interface Proveedor { id: number; nombre: string }
interface Stock { id: number; nombre: string; unidades: number | null; minimo: number | null; agotado: boolean; proveedorId: number | null }
interface Ingrediente { id: number; nombre: string; estado: string; proveedorId: number | null }

const NOMBRE = 'Bebidas E2E';

/**
 * Proveedores y lista de la compra: el administrador da de alta un proveedor en la pantalla
 * **Proveedores** y se lo asigna a un producto en **Stock**; con el producto bajo mínimo y la cebolla
 * quedando poco, la lista de la compra los junta en el pedido a ese proveedor, con el enlace de
 * WhatsApp y el de correo ya escritos, y «Recibido» suma las unidades y deja la cebolla disponible.
 * Usa un producto con unidades y la cebolla de los datos de demostración. El producto, la cebolla (con
 * su proveedor de demostración) y los ajustes se dejan como estaban y el proveedor se borra, aunque
 * algo falle.
 */
test('la lista de la compra junta lo que falta por proveedor y «Recibido» lo repone', async ({ page, request }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;

  // Apagada, no abre
  const apagada = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, ingredientesProveedores: false },
  });
  expect(apagada.ok()).toBe(true);
  expect((await request.get('/api/proveedores/lista-compra', { headers: personal })).status()).toBe(409);

  const encendida = await request.put('/api/ajustes', {
    headers: personal, data: { ...originales, stockProductos: true, ingredientesProveedores: true },
  });
  expect(encendida.ok(), 'encender los proveedores').toBe(true);

  // Lo que quede de una ejecución cortada
  for (const viejo of ((await (await request.get('/api/proveedores', { headers: personal })).json()) as Proveedor[])
    .filter(p => p.nombre === NOMBRE)) {
    await request.delete(`/api/proveedores/${viejo.id}`, { headers: personal });
  }

  const stock = (await (await request.get('/api/stock', { headers: personal })).json()) as Stock[];
  const producto = stock.find(p => /coca|agua|cerveza/i.test(p.nombre)) ?? stock[0];
  const cebolla = ((await (await request.get('/api/ingredientes', { headers: personal })).json()) as Ingrediente[])
    .find(i => i.nombre === 'Cebolla');
  test.skip(!producto || !cebolla, 'hace falta un producto y la cebolla de los datos de demostración');

  let proveedorId: number | undefined;
  try {
    // 1 unidad con mínimo 3: bajo mínimo, se sugieren 5 para llegar a 6
    expect((await request.put(`/api/stock/${producto.id}`, {
      headers: personal, data: { unidades: 1, minimo: 3, agotado: false },
    })).ok()).toBe(true);
    expect((await request.put(`/api/ingredientes/${cebolla!.id}/estado`, {
      headers: personal, data: { estado: 'QUEDA_POCO' },
    })).ok()).toBe(true);

    // El administrador da de alta el proveedor en la pantalla
    await page.goto('/home');
    await page.locator('nav').getByRole('link', { name: 'Proveedores', exact: true }).click();
    await expect(page).toHaveURL(/\/empleado\/proveedores$/);
    const formulario = page.getByTestId('proveedor-formulario');
    await formulario.getByLabel('Nombre').fill(NOMBRE);
    await formulario.getByLabel('WhatsApp').fill('600 11 22 33');
    await formulario.getByLabel('Correo').fill('pedidos@bebidas-e2e.test');
    await formulario.getByLabel('Notas').fill('Reparte martes y viernes');
    await formulario.getByRole('button', { name: 'Añadir' }).click();
    await expect(page.getByText(`«${NOMBRE}» añadido.`)).toBeVisible();
    const alta = ((await (await request.get('/api/proveedores', { headers: personal })).json()) as
      (Proveedor & { telefono: string })[]).find(p => p.nombre === NOMBRE);
    expect(alta?.telefono, 'el teléfono se guarda solo con cifras').toBe('600112233');
    proveedorId = alta!.id;
    await expect(page.getByTestId(`proveedor-${proveedorId}`)).toContainText('Reparte martes y viernes');

    // Se lo asigna al producto en Stock y a la cebolla
    await page.locator('nav').getByRole('link', { name: 'Stock', exact: true }).click();
    await page.getByRole('searchbox', { name: 'Buscar producto' }).fill(producto.nombre);
    await page.getByLabel(`Proveedor de ${producto.nombre}`).selectOption({ label: NOMBRE });
    await expect.poll(async () => ((await (await request.get('/api/stock', { headers: personal })).json()) as
      Stock[]).find(p => p.id === producto.id)?.proveedorId).toBe(proveedorId);
    expect((await request.put(`/api/ingredientes/${cebolla!.id}/proveedor`, {
      headers: personal, data: { proveedorId },
    })).ok()).toBe(true);

    // La lista de la compra los junta en el pedido a ese proveedor
    await page.locator('nav').getByRole('link', { name: 'Proveedores', exact: true }).click();
    const pedido = page.getByTestId(`compra-${proveedorId}`);
    await expect(pedido.getByTestId(`linea-PRODUCTO-${producto.id}`)).toContainText('Bajo mínimo');
    await expect(pedido.getByTestId(`linea-INGREDIENTE-${cebolla!.id}`)).toContainText('Queda poco');
    await expect(pedido.getByLabel(`Cuánto pedir de ${producto.nombre}`)).toHaveValue('5');
    await pedido.getByLabel('Cuánto pedir de Cebolla').fill('2 kg');

    const whatsapp = await pedido.getByTestId(`whatsapp-${proveedorId}`).getAttribute('href');
    expect(whatsapp).toMatch(/^https:\/\/wa\.me\/34600112233\?text=/);
    const mensaje = decodeURIComponent(new URL(whatsapp!).searchParams.get('text') ?? '');
    expect(mensaje).toContain(`Hola, ${NOMBRE}.`);
    expect(mensaje).toContain(`- ${producto.nombre}: 5 uds.`);
    expect(mensaje).toContain('- Cebolla: 2 kg');
    const correo = await pedido.getByTestId(`correo-${proveedorId}`).getAttribute('href');
    expect(correo).toMatch(/^mailto:pedidos@bebidas-e2e\.test\?subject=Pedido/);

    // Llega con 6 unidades: se suman y la cebolla vuelve a estar disponible
    await pedido.getByLabel(`Cuánto pedir de ${producto.nombre}`).fill('6');
    await pedido.getByTestId(`recibir-${proveedorId}`).click();
    await expect(page.getByText(/^Recibido: /)).toBeVisible();
    await expect(page.getByTestId(`compra-${proveedorId}`)).toHaveCount(0);
    const despues = ((await (await request.get('/api/stock', { headers: personal })).json()) as Stock[])
      .find(p => p.id === producto.id);
    expect(despues?.unidades).toBe(7);
    const cebollaDespues = ((await (await request.get('/api/ingredientes', { headers: personal })).json()) as Ingrediente[])
      .find(i => i.id === cebolla!.id);
    expect(cebollaDespues?.estado).toBe('DISPONIBLE');

    // Un cliente no llega a nada de esto
    expect((await request.get('/api/proveedores/lista-compra')).status()).toBe(401);
  } finally {
    if (cebolla) {
      await request.put(`/api/ingredientes/${cebolla.id}/proveedor`, { headers: personal, data: { proveedorId: cebolla.proveedorId } });
      const vuelta = await request.put(`/api/ingredientes/${cebolla.id}/estado`, {
        headers: personal, data: { estado: cebolla.estado },
      });
      expect(vuelta.ok(), 'dejar la cebolla como estaba').toBe(true);
    }
    if (producto) {
      const vuelta = await request.put(`/api/stock/${producto.id}`, {
        headers: personal, data: { unidades: producto.unidades, minimo: producto.minimo, agotado: producto.agotado },
      });
      expect(vuelta.ok(), 'dejar el producto como estaba').toBe(true);
      await request.put(`/api/stock/${producto.id}/proveedor`, { headers: personal, data: { proveedorId: producto.proveedorId } });
    }
    if (proveedorId !== undefined) {
      expect((await request.delete(`/api/proveedores/${proveedorId}`, { headers: personal })).ok(), 'borrar el proveedor').toBe(true);
    }
    const restaurados = await request.put('/api/ajustes', { headers: personal, data: originales });
    expect(restaurados.ok(), 'dejar los ajustes como estaban').toBe(true);
  }
});
