import type { Page } from '@playwright/test';
import { test, expect, ADMIN, iniciarSesion } from '../tests/fixtures';

/**
 * Capturas de las pantallas en tema claro y oscuro, en escritorio y en móvil, para ver que un cambio
 * de CSS no mueve nada que no debía. Ver playwright.visual.config.ts.
 */

const PUBLICAS = [
  '/home', '/carta', '/contacto', '/politica-privacidad', '/terminos-condiciones', '/auth/login', '/auth/register',
];

const PERSONAL = [
  '/empleado/gestionar-comandas', '/empleado/gestionar-mesas', '/empleado/gestionar-pagos', '/empleado/gestionar-caja',
  '/admin', '/admin/gestionar-pedidos', '/admin/gestionar-productos', '/admin/gestionar-usuarios',
  '/admin/gestionar-mesas', '/admin/metricas', '/admin/registro-jornada', '/admin/auditoria', '/admin/ajustes',
  '/perfil/datos', '/perfil/direccion', '/perfil/cuenta', '/perfil/seguridad', '/perfil/privacidad',
];

/**
 * Lo que cambia solo con cada ejecución (cada inicio de sesión de los tests añade una fila a la
 * auditoría y una sesión al perfil; las horas del turno en curso avanzan) se oculta en la captura.
 * Taparlo no basta: cambia el número de filas y con él el alto de la página.
 */
const CAMBIANTE: Record<string, string[]> = {
  '/admin/auditoria': ['.crud-table tbody', 'app-paginador'],
  '/admin/registro-jornada': ['.crud-table tbody'],
  '/perfil/seguridad': ['app-perfil-sesiones'],
};

const VISTAS = { escritorio: { width: 1280, height: 800 }, movil: { width: 390, height: 844 } } as const;

function nombre(ruta: string): string {
  return ruta.replace(/^\//, '').replace(/\//g, '-') || 'inicio';
}

async function capturar(page: Page, ruta: string, prefijo: string): Promise<void> {
  await page.goto(ruta);
  await page.waitForLoadState('load');
  // Los datos llegan después de cargar la página; el tiempo real deja una conexión abierta, así que
  // no se puede esperar a que la red esté en reposo
  await page.waitForTimeout(1500);
  // Se ocultan con una hoja de estilos en la página, antes de medirla: así el alto de la captura
  // tampoco depende de cuántas filas haya
  if (CAMBIANTE[ruta]) {
    await page.addStyleTag({ content: `${CAMBIANTE[ruta].join(', ')} { display: none !important; }` });
  }
  await expect.soft(page, ruta).toHaveScreenshot(`${prefijo}-${nombre(ruta)}.png`, {
    fullPage: true,
    // Playwright espera a que dos capturas seguidas salgan iguales; las pantallas largas o con
    // avisos en tiempo real pueden tardar más de los 10 s de serie
    timeout: 30_000,
  });
}

/**
 * El menú del móvil abierto, y con el desplegable de «Admin» si se pasa: así la comparación cubre
 * también sus estilos, que con el menú cerrado no se ven.
 */
async function capturarMenu(page: Page, nombreCaptura: string, desplegable?: string): Promise<void> {
  await page.goto('/home');
  await page.waitForLoadState('load');
  await page.locator('.navbar-toggler').click();
  await expect(page.locator('.navbar-collapse.show')).toBeVisible();
  if (desplegable) {
    await page.locator(desplegable).click();
    await expect(page.locator(`${desplegable} + .dropdown-menu`)).toBeVisible();
  }
  await page.waitForTimeout(500);
  await expect.soft(page, nombreCaptura).toHaveScreenshot(`${nombreCaptura}.png`, { timeout: 30_000 });
}

for (const tema of ['claro', 'oscuro'] as const) {
  for (const [vista, tamano] of Object.entries(VISTAS)) {
    test(`pantallas en tema ${tema}, ${vista}`, async ({ page }) => {
      test.setTimeout(240_000);
      await page.setViewportSize(tamano);
      await page.addInitScript(valor => localStorage.setItem('theme', valor), tema === 'oscuro' ? 'dark' : 'light');
      const prefijo = `${tema}-${vista}`;

      for (const ruta of PUBLICAS) {
        await capturar(page, ruta, prefijo);
      }
      if (vista === 'movil') {
        await capturarMenu(page, `${prefijo}-menu`);
      }
      await iniciarSesion(page, ADMIN.usuario, ADMIN.clave);
      for (const ruta of PERSONAL) {
        await capturar(page, ruta, prefijo);
      }
      if (vista === 'movil') {
        await capturarMenu(page, `${prefijo}-menu-admin`, '.admin-toggle');
      }
    });
  }
}
