import { test, expect, ADMIN, iniciarSesion } from './fixtures';

/**
 * Facturas VERI*FACTU: con la función encendida, un pedido en efectivo que se cobra tiene su factura
 * simplificada; sale en el libro de facturas, se descarga en PDF y la cadena de huellas está entera. Al
 * terminar, el pedido se cancela (su factura queda rectificada) y los ajustes se dejan como estaban.
 */
test('un pedido cobrado tiene su factura en el libro, se descarga y la cadena está entera', async ({ page, request }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };

  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  test.skip(originales['cajaActiva'] === false, 'las facturas necesitan la caja de BarHub');
  const encendido = await request.put('/api/ajustes', {
    headers: personal,
    data: { ...originales, facturas: true, titular: originales['titular'] || 'Bar de pruebas SL', nif: 'B12345674' }
  });
  expect(encendido.ok(), `encender las facturas: ${await encendido.text()}`).toBe(true);
  let pedido: number | null = null;

  try {
    const productos = (await (await request.get('/api/productos/')).json()) as { id: number }[];
    expect(productos.length, 'hace falta al menos un producto en la carta').toBeGreaterThan(0);
    const alta = await request.post('/api/pedidos', {
      data: { tipo_pedido: 'RECOGER', telefono_contacto: '600000000', metodo_pago: 'EFECTIVO',
        detalles: [{ id_producto: productos[0].id, cantidad: 1 }] }
    });
    expect(alta.status(), await alta.text()).toBe(201);
    pedido = (await alta.json()).id as number;

    const cobro = await request.put(`/api/pedidos/${pedido}`, { headers: personal, data: { estado_pago: 'COMPLETADO' } });
    expect(cobro.ok(), await cobro.text()).toBe(true);
    const facturas = (await (await request.get(`/api/facturas/pedido/${pedido}`, { headers: personal })).json()) as
      { numSerie: string; tipoFactura: string; qr: string }[];
    expect(facturas).toHaveLength(1);
    expect(facturas[0].tipoFactura).toBe('F2');
    expect(facturas[0].qr).toContain('/wlpl/TIKE-CONT/ValidarQR?nif=B12345674');
    const numero = facturas[0].numSerie;

    await page.goto('/empleado/facturas');
    const fila = page.getByRole('row').filter({ hasText: numero });
    await expect(fila).toContainText(`BH-${String(pedido).padStart(6, '0')}`);
    await expect(fila).toContainText('Factura');
    // En el entorno de E2E no hay certificado ni fabricante: el registro espera y la página lo dice
    await expect(fila).toContainText('Pendiente');
    await expect(page.getByTestId('facturas-envio-problema')).toContainText('No se están enviando las facturas');

    const [descarga] = await Promise.all([
      page.waitForEvent('download'),
      fila.getByRole('button', { name: `Descargar la factura ${numero}` }).click()
    ]);
    expect(descarga.suggestedFilename()).toBe(`factura_${numero}.pdf`);

    await page.getByTestId('facturas-comprobar').click();
    await expect(page.getByTestId('facturas-cadena')).toContainText('La cadena está entera');

    await page.getByTestId('facturas-declaracion').click();
    await expect(page.getByTestId('declaracion-responsable')).toContainText('BarHub');
  } finally {
    if (pedido !== null) {
      await request.post(`/api/pedidos/${pedido}/cancelar`, { headers: personal, data: { motivo: 'OTRO', nota: 'E2E facturas' } });
    }
    await request.put('/api/ajustes', { headers: personal, data: originales });
  }
});
