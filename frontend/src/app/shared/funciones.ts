import { inject } from '@angular/core';
import { type CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { type AjustesLocal, AjustesService } from '../services/ajustes.service';
import { AvisoService } from './avisos/aviso.service';
import { IdiomaService } from './i18n/idioma.service';

/**
 * Funciones que el local activa o desactiva en sus ajustes (las mismas que `Funcion` en el servidor).
 * Desactivada, una función no sale en el menú, su ruta no abre ({@link funcionGuard}) y el servidor la
 * rechaza.
 */
export type Funcion = 'pantallaCocina' | 'cajaActiva' | 'cuentasCliente' | 'cuentaPorComensal' | 'stockProductos'
  | 'ingredientesProveedores' | 'mapaMesas' | 'facturas';

/** Las que empiezan apagadas: mientras los ajustes no dicen que sí, no están (el stock, los ingredientes, el mapa y las facturas). */
const APAGADAS_POR_DEFECTO: ReadonlySet<Funcion> = new Set<Funcion>(['stockProductos', 'ingredientesProveedores', 'mapaMesas', 'facturas']);

/** Las que necesitan otra encendida (como en el servidor): sin ella, cuentan como apagadas. */
const REQUISITOS: Readonly<Partial<Record<Funcion, Funcion>>> = { ingredientesProveedores: 'stockProductos', facturas: 'cajaActiva' };

/**
 * Si la función está activa. Mientras los ajustes no han llegado, sí (el servidor tiene la última
 * palabra), salvo las que empiezan apagadas, que solo lo están si los ajustes lo dicen.
 */
export function funcionActiva(ajustes: AjustesLocal | null | undefined, funcion: Funcion): boolean {
  const requisito = REQUISITOS[funcion];
  if (requisito && !funcionActiva(ajustes, requisito)) {
    return false;
  }
  return APAGADAS_POR_DEFECTO.has(funcion) ? ajustes?.[funcion] === true : ajustes?.[funcion] !== false;
}

/**
 * Guard de las rutas de una función (`data: { funcion: 'cajaActiva' }`): con la función apagada, vuelve
 * al inicio y lo avisa. Si los ajustes no se pueden leer, deja pasar: la pantalla y el servidor responden.
 */
export const funcionGuard: CanActivateFn = route => {
  const funcion = route.data['funcion'] as Funcion | undefined;
  if (!funcion) {
    return true;
  }
  const router = inject(Router);
  const avisos = inject(AvisoService);
  const idiomas = inject(IdiomaService);
  return inject(AjustesService).obtener().pipe(
    map(ajustes => {
      if (funcionActiva(ajustes, funcion)) {
        return true;
      }
      avisos.flotante(idiomas.t('funcion.desactivada'), 'info');
      return router.createUrlTree(['/home']);
    }),
    catchError(() => of(true))
  );
};
