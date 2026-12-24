import { test, expect, ADMIN, iniciarSesion, darDeAltaEmpleado, cuentaTotp } from './fixtures';

/**
 * Verificación en dos pasos opcional: el administrador la quita como obligación en los ajustes del
 * local y un empleado nuevo entra solo con su contraseña; al volver a exigirla, tiene que configurarla.
 * El ajuste se deja como estaba al terminar, aunque algo falle.
 */
test('con la verificación en dos pasos opcional, el empleado entra solo con su contraseña', async ({ page, browser, request }) => {
  const sufijo = Date.now().toString(36);
  const empleado = { usuario: `acceso_${sufijo}`, clave: `Acceso${sufijo}A1` };

  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  await darDeAltaEmpleado(page, empleado);

  await page.goto('/admin/ajustes');
  const casilla = page.getByLabel('Exigir la verificación en dos pasos');
  await expect(casilla).toBeChecked();
  const contexto = await browser.newContext();
  try {
    await casilla.uncheck();
    await expect(page.getByTestId('ajustes-acceso-resultado')).toContainText('es opcional para el personal');

    // Sin sesión no se puede saber: los ajustes públicos no lo dicen
    expect((await request.get('/api/ajustes/acceso')).status()).toBe(401);
    expect(await (await request.get('/api/ajustes')).json()).not.toHaveProperty('dosPasosObligatoria');

    const suya = await contexto.newPage();
    await suya.goto('/auth/login');
    await suya.locator('input[formcontrolname="username"]').fill(empleado.usuario);
    await suya.locator('input[formcontrolname="password"]').fill(empleado.clave);
    await suya.getByRole('button', { name: 'Entrar', exact: true }).click();
    await expect(suya).toHaveURL(/\/carta$/);
    expect(cuentaTotp(empleado.usuario)).toBeUndefined();

    await casilla.check();
    await expect(page.getByTestId('ajustes-acceso-resultado')).toContainText('tiene que usar la verificación');
    const otra = await contexto.request.post('/api/auth/login', { data: { username: empleado.usuario, password: empleado.clave } });
    expect(await otra.json()).toMatchObject({ requiere2fa: true, configurar: true });
  } finally {
    await contexto.close();
    const token = await page.evaluate(() => localStorage.getItem('token'));
    const restaurado = await request.put('/api/ajustes/acceso', {
      headers: { Authorization: `Bearer ${token}` }, data: { dosPasosObligatoria: true },
    });
    expect(restaurado.ok(), 'volver a exigir la verificación en dos pasos').toBe(true);
  }
});
