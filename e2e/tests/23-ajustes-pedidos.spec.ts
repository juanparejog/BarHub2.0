import { test, expect, ADMIN, iniciarSesion } from './fixtures';

/**
 * Ajustes de pedidos: el personal pausa los pedidos a domicilio con un motivo y la carta de un
 * visitante lo dice y no deja elegirlos (el servidor da 409, pero el personal sí puede anotarlos);
 * los minutos de más suben el tiempo estimado; reanudado, la carta avisa de un código postal fuera de
 * la zona de reparto y el servidor lo rechaza. Los ajustes, la pausa y los minutos se dejan como
 * estaban al terminar, aunque algo falle, y los pedidos de prueba se cancelan.
 */
test('pausar a domicilio, sumar minutos y la zona de reparto por código postal', async ({ page, request, browser, baseURL }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  test.skip(!originales['pedidoDomicilio'] || !originales['pedidoRecoger'] || !originales['pagoEfectivo'],
    'hace falta que el local acepte recoger y a domicilio en efectivo');

  const productos = (await (await request.get('/api/productos/')).json()) as { id: number; precio: number }[];
  // Lo bastante para pasar el pedido mínimo a domicilio de los datos de demostración
  const detalles = [{ id_producto: productos[0].id, cantidad: 10 }];
  const domicilio = (codigoPostal: string) => ({
    tipo_pedido: 'DOMICILIO', telefono_contacto: '600000000', direccion_envio: 'Calle Mayor 1', codigo_postal: codigoPostal,
    metodo_pago: 'EFECTIVO', detalles,
  });
  const creados: number[] = [];

  const guardados = await request.put('/api/ajustes', {
    headers: personal,
    data: { ...originales, horarioPedidos: null, codigosPostales: ['06001'], minutosRecoger: 25, minutosDomicilio: 40,
      domicilioExigeComida: false },
  });
  expect(guardados.ok(), 'guardar la zona de reparto y los tiempos').toBe(true);
  const visitante = await browser.newContext({ baseURL });
  try {
    // El administrador pausa los pedidos a domicilio desde «Pedidos ahora»
    await page.goto('/admin/ajustes');
    const ritmo = page.locator('app-ritmo-pedidos');
    const tarjetaDomicilio = ritmo.locator('[data-tipo="DOMICILIO"]');
    await tarjetaDomicilio.getByRole('button', { name: 'Pausar a domicilio' }).click();
    await tarjetaDomicilio.getByLabel('Motivo (lo ven los clientes, opcional)').fill('Sin repartidor');
    await tarjetaDomicilio.getByRole('button', { name: 'Pausar', exact: true }).click();
    await expect(tarjetaDomicilio).toContainText('Lo ven los clientes: «Sin repartidor»');
    await expect(tarjetaDomicilio.getByRole('button', { name: 'Reanudar a domicilio' })).toBeVisible();

    // Un visitante lo ve en la carta y no puede elegirlo
    const carta = await visitante.newPage();
    await carta.goto('/carta');
    await expect(carta.getByText('Ahora mismo no aceptamos pedidos a domicilio.')).toBeVisible();
    await expect(carta.getByText('Motivo: Sin repartidor.')).toBeVisible();
    await expect(carta.locator('button.tipo-domicilio')).toBeDisabled();

    // El servidor tampoco: 409 al cliente, pero el personal sí lo anota
    const rechazado = await visitante.request.post('/api/pedidos', { data: domicilio('06001') });
    expect(rechazado.status()).toBe(409);
    expect(((await rechazado.json()) as { message: string }).message).toContain('Sin repartidor');
    const delPersonal = await request.post('/api/pedidos', { headers: personal, data: domicilio('06001') });
    expect(delPersonal.status()).toBe(201);
    creados.push(((await delPersonal.json()) as { id: number }).id);

    // +10 min a recoger: 25 + 10, y el pedido nuevo guarda su hora estimada
    const tarjetaRecoger = ritmo.locator('[data-tipo="RECOGER"]');
    await tarjetaRecoger.getByRole('button', { name: 'Sumar 10 minutos a Para recoger' }).click();
    await expect(tarjetaRecoger).toContainText('Tiempo estimado: 35 min');
    const recoger = await visitante.request.post('/api/pedidos', {
      data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO', detalles },
    });
    expect(recoger.status()).toBe(201);
    const pedidoRecoger = (await recoger.json()) as { id: number; hora_estimada: string | null };
    creados.push(pedidoRecoger.id);
    expect(pedidoRecoger.hora_estimada).toBeTruthy();

    // Reanudado, a domicilio vuelve; con la zona de reparto, la carta avisa del código postal
    await tarjetaDomicilio.getByRole('button', { name: 'Reanudar a domicilio' }).click();
    await expect(tarjetaDomicilio.getByRole('button', { name: 'Pausar a domicilio' })).toBeVisible();
    await carta.reload();
    await expect(carta.locator('button.tipo-domicilio')).toBeEnabled();
    await carta.locator('button.tipo-domicilio').click();
    await carta.locator('#cpInput').fill('28001');
    await expect(carta.getByText('No repartimos en el código postal 28001.')).toBeVisible();
    await carta.locator('#cpInput').fill('06001');
    await expect(carta.getByText('Repartimos en tu código postal.')).toBeVisible();

    const fueraDeZona = await visitante.request.post('/api/pedidos', { data: domicilio('28001') });
    expect(fueraDeZona.status()).toBe(400);
    const enZona = await visitante.request.post('/api/pedidos', { data: domicilio('06001') });
    expect(enZona.status()).toBe(201);
    const pedidoDomicilio = (await enZona.json()) as { id: number; codigo_postal: string };
    creados.push(pedidoDomicilio.id);
    expect(pedidoDomicilio.codigo_postal).toBe('06001');
  } finally {
    await visitante.close();
    for (const id of creados) {
      await request.post(`/api/pedidos/${id}/cancelar`, { headers: personal, data: { motivo: 'ERROR_AL_PEDIR' } });
    }
    await request.delete('/api/pedidos/disponibilidad/DOMICILIO/pausa', { headers: personal });
    await request.put('/api/pedidos/disponibilidad/RECOGER/minutos-extra', { headers: personal, data: { minutos: 0 } });
    const restaurados = await request.put('/api/ajustes', { headers: personal, data: originales });
    expect(restaurados.ok(), 'dejar los ajustes como estaban').toBe(true);
  }
});
