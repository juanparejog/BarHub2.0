import { test, expect, ADMIN, iniciarSesion } from './fixtures';

interface Zona { id: number | null; clave: string; nombre: string; orden: number; ancho: number; alto: number }
interface MesaPlano { id: number | null; numero: number | null; zona: string | null; x: number | null; y: number | null }
interface Plano { version: string; zonas: Zona[]; elementos: unknown[]; mesas: MesaPlano[] }

/**
 * Mapa de mesas: con la función encendida, el administrador añade una zona con una mesa nueva en el
 * editor, la mueve con el teclado y guarda; el camarero ve la sala en plano, toca una mesa libre, la
 * reserva con una nota y le quita la reserva, y la vista en lista sigue ahí. Al terminar, aunque algo
 * falle, el plano, la mesa nueva y los ajustes se dejan como estaban.
 */
test('el administrador dibuja el plano y el camarero reserva una mesa desde él', async ({ page, request }) => {
  await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
  const token = await page.evaluate(() => localStorage.getItem('token'));
  const personal = { Authorization: `Bearer ${token}` };
  const leerPlano = async () => (await (await request.get('/api/plano', { headers: personal })).json()) as Plano;

  const originales = (await (await request.get('/api/ajustes')).json()) as Record<string, unknown>;
  const encendido = await request.put('/api/ajustes', { headers: personal, data: { ...originales, mapaMesas: true } });
  expect(encendido.ok(), 'encender el mapa de mesas').toBe(true);
  const inicial = await leerPlano();
  test.skip(inicial.zonas.length === 0, 'hace falta un plano con alguna zona (los datos de demostración traen uno)');
  const numerosAntes = new Set((await (await request.get('/api/mesas/')).json() as { numero: number }[]).map(m => m.numero));
  // Un nombre distinto en cada ejecución, por si una anterior se cortó antes de recoger
  const nombreZona = `Patio E2E ${Date.now() % 100000}`;
  let mesaNueva: number | null = null;
  let reservada: number | null = null;

  try {
    // El administrador añade una zona con una mesa nueva y la mueve con las flechas
    await page.goto('/admin/plano');
    await expect(page.getByTestId('lienzo-plano')).toBeVisible();
    await page.getByTestId('anadir-zona').click();
    await page.getByTestId('zona-nombre').fill(nombreZona);
    await page.getByTestId('anadir-mesa').click();
    const nueva = page.locator('[data-testid^="mesa-editor-"][aria-pressed="true"]');
    await expect(nueva).toHaveCount(1);
    const numero = Number(await page.getByTestId('mesa-numero').inputValue());
    expect(numerosAntes.has(numero), 'la mesa nueva lleva un número libre').toBe(false);
    await nueva.focus();
    await page.keyboard.press('ArrowRight');
    await page.keyboard.press('ArrowDown');
    await page.getByTestId('guardar-plano').click();
    await expect(page.getByText('Plano guardado: el camarero ya lo ve así')).toBeVisible();

    const guardado = await leerPlano();
    const patio = guardado.zonas.find(z => z.nombre === nombreZona);
    expect(patio, 'la zona nueva está guardada').toBeTruthy();
    const enPatio = guardado.mesas.find(m => m.zona === patio?.clave);
    expect(enPatio?.numero).toBe(numero);
    expect(enPatio?.x).toBe(1);
    expect(enPatio?.y).toBe(1);
    mesaNueva = enPatio?.id ?? null;

    // El camarero ve la sala en plano y reserva una mesa libre de la primera zona
    const libres = (await (await request.get('/api/mesas/')).json() as { id: number; estado: string }[])
      .filter(m => m.estado === 'DISPONIBLE').map(m => m.id);
    const primera = guardado.zonas[0];
    const mesa = guardado.mesas.find(m => m.zona === primera.clave && m.id !== null && libres.includes(m.id));
    test.skip(!mesa, 'hace falta una mesa libre colocada en la primera zona');
    if (!mesa?.id) return;
    reservada = mesa.id;

    await page.goto('/empleado/gestionar-mesas');
    await page.getByTestId('vista-mapa').click();
    if (guardado.zonas.length > 1) {
      await page.getByRole('tab', { name: primera.nombre }).click();
    }
    const enPlano = page.getByTestId(`mesa-plano-${mesa.numero}`);
    await expect(enPlano).toHaveAttribute('data-estado', 'disponible');
    await enPlano.click();
    const acciones = page.getByTestId('acciones-mesa');
    await expect(acciones).toContainText(`Mesa ${mesa.numero}`);
    await acciones.getByRole('button', { name: 'Reservar' }).click();
    await acciones.getByLabel('Nota de la reserva (opcional)').fill('E2E García, 4');
    await acciones.getByRole('button', { name: 'Reservar' }).click();
    await expect(enPlano).toHaveAttribute('data-estado', 'reservada');
    await expect(enPlano).toContainText('E2E García');

    // Con el teclado: Intro abre las acciones y quita la reserva
    await enPlano.focus();
    await page.keyboard.press('Enter');
    await acciones.getByRole('button', { name: 'Quitar reserva' }).click();
    await expect(enPlano).toHaveAttribute('data-estado', 'disponible');
    reservada = null;
    await acciones.getByRole('button', { name: 'Cerrar' }).click();
    await expect(acciones).toBeHidden();

    // La vista en lista sigue disponible
    await page.getByTestId('vista-lista').click();
    await expect(page.locator('.mesa-numero', { hasText: new RegExp(`^Mesa ${mesa.numero}$`) })).toBeVisible();
  } finally {
    if (reservada !== null) {
      await request.patch(`/api/mesas/${reservada}/estado`, { headers: personal, data: { estado: 'DISPONIBLE' } });
    }
    // El plano vuelve a como estaba: la zona nueva se quita, su mesa queda sin colocar y se borra
    const actual = await leerPlano();
    const restaurado = await request.put('/api/plano', {
      headers: personal,
      data: { ...inicial, version: actual.version },
    });
    expect(restaurado.ok(), 'restaurar el plano').toBe(true);
    if (mesaNueva !== null) {
      await request.delete(`/api/mesas/${mesaNueva}`, { headers: personal });
    }
    await request.put('/api/ajustes', { headers: personal, data: originales });
  }
});
