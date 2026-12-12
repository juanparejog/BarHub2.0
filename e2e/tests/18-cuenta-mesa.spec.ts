import { test, expect, ADMIN, iniciarSesion, mesasEnLista } from './fixtures';

/**
 * Cuenta de una mesa: dos clientes piden desde el QR con su nombre, el camarero ve la cuenta separada
 * por comensal, cobra a uno en efectivo y el resto con el datáfono, y al cerrarla la mesa queda libre.
 * Necesita una mesa libre y que el local acepte pedidos en mesa, efectivo y la cuenta por comensal.
 */
test('el camarero cobra la cuenta de la mesa por comensal y la cierra', async ({ page, request }) => {
  const ajustes = (await (await request.get('/api/ajustes')).json()) as
    { pedidoEnMesa?: boolean; pagoEfectivo?: boolean; cuentaPorComensal?: boolean };
  test.skip(!ajustes.pedidoEnMesa || !ajustes.pagoEfectivo || ajustes.cuentaPorComensal === false,
    'hace falta que el local acepte pedidos en mesa en efectivo y separe la cuenta por comensal');

  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const mesas = (await (await request.get('/api/mesas/')).json()) as { id: number; numero: number | null; estado: string }[];
  const mesa = mesas.find(m => m.estado === 'DISPONIBLE');
  test.skip(!mesa, 'hace falta una mesa libre');
  if (!mesa) return;
  const qr = (await (await request.get(`/api/mesas/${mesa.id}/qr`, { headers: personal })).json()) as { token: string };
  const productos = (await (await request.get('/api/productos/')).json()) as { id: number }[];

  // Dos clientes piden desde el QR, cada uno con su nombre y su móvil
  const pedidos: number[] = [];
  for (const [nombre, movil] of [['Juan', 'movil-e2e-juan-0001'], ['Pepe', 'movil-e2e-pepe-0001']]) {
    const respuesta = await request.post('/api/pedidos', {
      data: { tipo_pedido: 'MESA', id_mesa: mesa.id, token_mesa: qr.token, metodo_pago: 'EFECTIVO',
        comensal: nombre, comensal_id: movil, detalles: [{ id_producto: productos[0].id, cantidad: 1 }] },
    });
    expect(respuesta.status()).toBe(201);
    pedidos.push(((await respuesta.json()) as { id: number }).id);
  }

  await mesasEnLista(page.context());
  await page.goto('/empleado/gestionar-mesas');
  const tarjeta = page.locator('.mesa-card', {
    has: page.locator('.mesa-numero', { hasText: new RegExp(`^Mesa ${mesa.numero ?? mesa.id}$`) }),
  });
  await expect(tarjeta).toHaveClass(/estado-ocupada/);
  await tarjeta.getByRole('button', { name: 'Ver cuenta' }).click();

  const panel = page.getByRole('dialog');
  const juan = panel.getByTestId('comensal-Juan');
  await expect(juan).toBeVisible();
  await expect(panel.getByTestId('comensal-Pepe')).toBeVisible();

  // Juan paga lo suyo en efectivo; lo de Pepe sigue pendiente
  await juan.getByRole('button', { name: /en efectivo/ }).click();
  await expect(juan).toContainText('pagado');

  // Sin servir no se cierra
  await expect(panel.getByTestId('no-se-puede-cerrar')).toContainText('sin servir');
  for (const id of pedidos) {
    const servido = await request.put(`/api/pedidos/${id}`, { headers: personal, data: { estado: 'SERVIDO' } });
    expect(servido.ok()).toBe(true);
  }

  // El resto con el datáfono, y se cierra
  await panel.getByRole('button', { name: /con datáfono$/ }).last().click();
  await expect(panel.getByTestId('cuenta-pendiente')).toHaveText(/0,00/);
  await panel.getByRole('button', { name: 'Cerrar la cuenta' }).click();
  await panel.getByRole('button', { name: 'Sí, cerrar la cuenta' }).click();
  await expect(panel).toBeHidden();
  await expect(tarjeta).toHaveClass(/estado-disponible/);
});
