import { defineConfig } from '@playwright/test';
import base from './playwright.config';

/**
 * Comparación visual de las pantallas, solo en local (no va en el CI): se sacan capturas de
 * referencia con el código de antes (`npm run capturas:base`), se cambia el CSS, se reconstruye y se
 * comparan (`npm run capturas`). Las diferencias quedan en test-results como imágenes -diff.png.
 * Las capturas de referencia se guardan en e2e/.capturas/, que no se sube al repositorio.
 */
export default defineConfig({
  ...base,
  testDir: './visual',
  snapshotPathTemplate: '{testDir}/../.capturas/{arg}{ext}',
  retries: 0,
  reporter: [['list']],
  expect: {
    ...base.expect,
    toHaveScreenshot: { maxDiffPixelRatio: 0.001, animations: 'disabled', caret: 'hide' },
  },
});
