# Frontend

Aplicación **Angular 22** organizada en módulos por área funcional, con rutas protegidas por guardas, un interceptor que añade el token y renueva la sesión, avisos en tiempo real del servidor y la interfaz del cliente en tres idiomas.

## Índice

1. [Configuración del proyecto](#1-configuración-del-proyecto)
2. [Mapa de rutas y áreas](#2-mapa-de-rutas-y-áreas)
3. [Módulo de autenticación](#3-módulo-de-autenticación)
4. [Área pública](#4-área-pública)
5. [Área de administración](#5-área-de-administración)
6. [Componentes compartidos](#6-componentes-compartidos)
7. [Actualización de datos en el cliente](#7-actualización-de-datos-en-el-cliente)
8. [Estilos, temas y accesibilidad](#8-estilos-temas-y-accesibilidad)
9. [Idiomas](#9-idiomas)

---

## 1. Configuración del proyecto

Archivos de la raíz `frontend/`:

| Archivo | Función |
| :--- | :--- |
| `angular.json` | Configuración de Angular CLI: build, optimizaciones, entornos |
| `package.json` / `package-lock.json` | Dependencias y scripts (`npm start`, `npm build`, `npm test`) |
| `Caddyfile` | Servidor estático del contenedor: caché (`immutable` para los bundles con hash, `no-cache` para el resto) y reescritura de rutas de la SPA |
| `Dockerfile` | Multi-etapa (Node.js + Caddy) para producción, usuario no root y `HEALTHCHECK` |
| `.editorconfig` | Estilo de código consistente entre editores |

```bash
npm ci --legacy-peer-deps   # igual que en el CI y en Docker; alguna dependencia aún declara versiones antiguas de Angular
npm start
npm test                              # tests unitarios con Vitest
npm test -- --watch=false --coverage  # con cobertura (coverage/BarHub/lcov.info, el que lee SonarCloud)
```

Versiones y decisiones de la migración a Angular 22 (versión 2.1):

| Pieza | Situación |
| :--- | :--- |
| Angular | 22, migrado desde la 14 versión a versión con `ng update` |
| Build | Builder `application` (esbuild); la web compilada queda en `dist/barhub/browser`, que es lo que copia el Dockerfile |
| TypeScript | 6.0; `tsconfig.json` usa `paths` para los imports `src/...` en lugar de `baseUrl`, que TypeScript 6 declara obsoleto |
| Node.js | 24, en Docker y en el CI |
| Detección de cambios | `ChangeDetectionStrategy.Eager` en los componentes que venían de antes (la migración de la 22 conserva así su comportamiento) y `OnPush` con señales en los nuevos de la 2.1 (paginador, avisos, perfil, idiomas...) |
| Plantillas | Todas usan el control flow nuevo (`@if`, `@for`, `@switch`); no queda ningún `*ngIf` ni `*ngFor` |
| Ticket en PDF | `pdfmake` se carga con `import()` dinámico solo al generar el ticket: el bundle inicial bajó de 2,80 MB a 1,13 MB. Con todo lo de la 2.1 (idiomas, avisos, pagos, fuentes propias) es de 1,49 MB, 268 kB comprimido |
| CSP | La build de producción desactiva `inlineCritical`: Angular cargaría la hoja de estilos con un `onload` en línea, que la CSP de Caddy bloquea. No hay scripts en línea ni `eval`; los estilos de los componentes sí van en línea (`style-src 'unsafe-inline'`) |
| Tests | Vitest con jsdom (sin navegador), desde el builder `@angular/build:unit-test`; se ejecutan en el CI y su cobertura va a SonarCloud. Los recorridos completos en navegador están en [`e2e/`](../e2e/README.md) (Playwright) |

Tests unitarios: **más de 400 en 64 archivos** (Vitest). Por áreas:

| Área | Archivos `*.spec.ts` | Qué comprueban |
| :--- | :--- | :--- |
| Autenticación y sesión | `auth.service`, `auth.interceptor`, `role.guard`, `sesion-aviso.service`, `reautenticacion.service`, `dos-factores.component`, `correo/cuenta-correo`, `shared/aviso-sesion`, `shared/reautenticacion` | Token y cabecera `Bearer`, renovación con una sola petición para varias caducadas, acceso por rol, aviso de inactividad, verificación en dos pasos, enlaces del correo y confirmar que eres tú |
| Perfil | `perfil`, `perfil/seguridad/formato` | Las cinco pestañas, cambio de correo, privacidad y sesiones con su navegador y sistema |
| Carta y pedidos | `carta-alergenos`, `carta-busqueda`, `carta-modalidades`, `carta-ingredientes`, `carta-agotados`, `carta-ingredientes-agotados`, `confirmar-pedido`, `confirmar-pedido/comensal`, `ticket`, `pago.service`, `alergenos`, `alergeno-icono`, `imagen-por-defecto` | Filtro de alérgenos, buscador sin tildes, pago con tarjeta (cobro, rechazo, reintento sin cobrar dos veces), formas de pedir y de pago según los ajustes del local, datos del local en el ticket e iconos, ficha del producto (quitar ingredientes, nota y líneas separadas en el pedido), condiciones a domicilio (pedido mínimo y no solo bebidas, en la carta y antes de cobrar), nombre del comensal en la mesa (recordado en el navegador, solo si el local separa la cuenta), código postal solo a domicilio en el intento de pago |
| Personal | `gestionar-comandas`, `gestionar-comandas/comanda`, `gestionar-mesas-empleado`, `gestionar-mesas-empleado/sala-plano`, `pedidos-en-sala`, `gestionar-stock`, `gestionar-ingredientes`, `gestionar-proveedores`, `mesas/services/cuenta`, `aviso-sonoro.service`, `tiempo-real.service`, `turno.service`, `caja.service`, `gestionar-caja/periodo` | Tiempo real (lectura del flujo, agrupación, reconexión, respaldo), aviso sonoro, impresión, datos de la comanda (ubicación, teléfono, cobro), color y pasos de cada tipo de pedido, reservas con nota (también si llega un aviso mientras se escribe), sala en plano (estado, tiempo abierta, total y preparados de cada mesa, vista recordada, lista si el mapa está apagado o no se puede leer), cuenta de la mesa (por comensal, cobro en efectivo o con datáfono, partes iguales sin perder céntimos, cerrar y pasar a otra mesa), pedidos en curso sin pantalla de cocina (pasos que quedan, cancelar con motivo), pantalla de stock (buscar, bajo mínimo, +1 / −1, poner unidades y agotado, motivos del servidor), «Pedidos ahora» (`ritmo-pedidos`: pausar con motivo y hora, reanudar, ±10 min sin salir de 0 a 120, estado para el personal), turnos y periodos de caja |
| Administración | `auditoria.component`, `registro-jornada.component`, `editar-productos`, `editar-pedidos`, `ajustes-local.component`, `plano/editor-plano` | Plano del local (mesa nueva en un hueco libre, mover con el teclado sin salirse, qué impide guardar, aviso si otro administrador lo ha cambiado), Rangos rápidos y filtros, horas por empleado, alérgenos y traducciones del producto, edición de pedidos (solo lo que cambia el servidor, con sus valores), ajustes del local (vacíos como `null`, pedido mínimo a domicilio con coma, validación antes de enviar, motivos del servidor, la cuenta por comensal bloqueada sin pedidos en mesa, horario de pedidos por día con «copiar el lunes», tiempos y zona de reparto por códigos postales) |
| Compartidos | `avisos`, `paginador`, `estados`, `funciones`, `plano`, `reglas-domicilio`, `disponibilidad`, `pedidos-guardados`, `ingredientes`, `dialog.service`, `idioma.service`, `textos`, `producto-idioma`, `theme.service`, `ajustes.service`, `app.component`, `home.component`, `contacto.component`, `footer.component` | Diálogos y avisos flotantes, paginación, estados de pedidos y mesas iguales que en el servidor (con el color de cada tipo y de cada estado), idiomas (mismas claves y datos en los tres), por qué no se puede pedir ahora y cuándo se vuelve a poder (hoy, mañana o el día), código postal de la zona de reparto, modo claro de inicio, ajustes del local (una sola petición, textos en cada idioma con el español de respaldo), funciones apagadas que no abren su ruta y portada, contacto y aviso legal con los datos del local |


## 2. Mapa de rutas y áreas

`AppRoutingModule` divide la navegación en tres áreas:

```mermaid
flowchart TB
    R[AppRoutingModule]
    R --> P["Área pública<br/>(cliente y visitantes)"]
    R --> A["Área de autenticación<br/>login · registro"]
    R --> AD["Área de administración<br/>protegida con guards"]
    P -.-> G1[auth.guard / role.guard]
    AD -.-> G2[auth.guard + role.guard]
```

| Área | Acceso | Contenido |
| :--- | :--- | :--- |
| Pública | Visitantes y clientes; vistas de personal con guarda | Portada, carta, pedido, seguimiento, perfil, contacto y textos legales; y, para el personal, sala, cobros, comandas, caja, stock, ingredientes y proveedores |
| Autenticación | Abierta | Login, registro, verificación en dos pasos y enlaces del correo |
| Administración | Rol admin | Tablas del negocio, ajustes del local, plano, métricas, registro de jornada y auditoría |

## 3. Módulo de autenticación

`auth/`

| Pieza | Función |
| :--- | :--- |
| `login` | Formulario de inicio de sesión (`/auth/login`) |
| `register` | Registro de clientes (`/auth/register`) |
| `dos-factores` | Segundo paso y configuración de la app de autenticación con su QR (`/auth/2fa`) |
| `correo/` | Confirmar el correo, recuperar y restablecer la contraseña y confirmar el cambio de correo (`/auth/verificar`, `/auth/recuperar`, `/auth/restablecer`, `/auth/confirmar-cambio-correo`); el token se lee del fragmento de la URL |
| `auth.service.ts` | Inicio y cierre de sesión, token de acceso y estado de la sesión |
| `auth.guard.ts` | Exige sesión iniciada |
| `role.guard.ts` | Exige el rol adecuado para la ruta |
| `shared/funciones.ts` (`funcionGuard`) | Cierra la ruta de una función que el local tiene apagada (`data: { funcion: 'cajaActiva' }`): vuelve al inicio con un aviso. Lo usan las comandas (`pantallaCocina`), la caja (`cajaActiva`), el stock (`stockProductos`), los ingredientes y los proveedores (`ingredientesProveedores`, que además necesita el stock), el plano del local (`mapaMesas`), las dos que empiezan apagadas (sin los ajustes leídos no abren), y el registro (`cuentasCliente`) |
| `auth.interceptor.ts` | Añade el token a las peticiones; ante un `401`, renueva la sesión con la cookie y repite la petición |
| `sesion-aviso.service.ts` | Avisa antes de cerrar la sesión por inactividad |
| `reautenticacion.service.ts` | Pide confirmar la identidad antes de las acciones críticas |

```mermaid
sequenceDiagram
    participant U as Usuario
    participant L as login
    participant S as auth.service
    participant I as auth.interceptor
    participant API as Backend

    U->>L: credenciales
    L->>S: login()
    S->>API: POST /api/auth/login
    API-->>S: JWT (15 min) + roles, y cookie HttpOnly de renovación
    S->>S: guarda el token y la sesión
    U->>I: cualquier petición HTTP
    I->>API: añade la cabecera Authorization
    API-->>I: 401 (token caducado)
    I->>API: POST /api/auth/refresh (con la cookie)
    API-->>I: token nuevo
    I->>API: repite la petición
```

## 4. Área pública

`public/` · experiencia del cliente y operativa diaria del personal.

| Componente | Función | Usuario |
| :--- | :--- | :--- |
| `home` | Página de inicio con carrusel | Todos |
| `carta` | Carta con buscador, filtro de alérgenos, paginación y carrito; la mesa sale del QR (`?mesa=`). El nombre de cada producto abre su ficha: ingredientes en el idioma del cliente (`shared/i18n/ingredientes.ts`, un diccionario de los habituales), casillas para quitar los quitables y una nota para la cocina; cada combinación va en su propia línea del pedido. Solo ofrece las formas de pedir que acepta el local y la recogida es en su dirección (ajustes del local). Pide `GET /pedidos/disponibilidad` al abrirse y cada minuto (`DisponibilidadService`): una forma de pedir en pausa o fuera de horario sale desactivada, con el motivo y cuándo se vuelve a poder pedir (`shared/disponibilidad.ts`), y no deja añadir ni seguir; enseña el tiempo estimado de la forma elegida. A domicilio pide el código postal y avisa al escribirlo si no es de la zona de reparto | Cliente |
| `confirmar-pedido` | Revisión y confirmación del pedido y pago. Con tarjeta (`PagoService`): pide al servidor si hay pago con tarjeta y su clave publicable, carga Stripe.js solo al elegirla, crea el intento de pago en el servidor, lo confirma con `confirmCardPayment` y crea el pedido con el id del pago. Un pago cobrado cuyo pedido no llega a crearse se guarda en `barhub.pagoPendiente` y se reutiliza al reintentar (si el carrito es el mismo), para no cobrar dos veces. Si el local solo acepta tarjeta, no ofrece el efectivo. El ticket lleva los datos del local (`ticket.ts`) y, si el local cobra con su TPV, sale como resumen del pedido, no como ticket simplificado. Enseña el tiempo estimado y, hecho el pedido, la hora («para las 21:40»); un `409` en efectivo dice que ahora no se aceptan pedidos de esa forma | Cliente |
| `seguimiento-pedidos` | Estado de cada pedido y su hora estimada, en curso arriba y terminados debajo, con **Cancelar pedido** en los primeros minutos. Con sesión, los de la cuenta, en tiempo real; sin cuenta, los guardados en el navegador (`pedidos-guardados.ts`: id y token de las últimas 24 horas), que se piden cada 15 s por su enlace (`/pedidos/{id}/seguimiento?t=`) | Cliente |
| `perfil` | Mi perfil: cabecera con foto y estado de la cuenta, y pestañas como rutas hijas (`datos`, `direccion`, `cuenta`, `seguridad`, `privacidad`). `PerfilService` (proveído en el componente) comparte el perfil entre la cabecera y las pestañas | Todos con sesión |
| `contacto` | Formulario e información de contacto | Todos |
| `politica-privacidad`, `terminos-condiciones`, `condiciones-venta` | Páginas legales; las condiciones de venta llevan el nombre, el NIF y la dirección del local de sus ajustes y los minutos para cancelar | Todos |
| `gestionar-comandas` | Comandas con actualización automática. Arriba, «Pedidos ahora» (`<app-ritmo-pedidos>`) para pausar cada forma de pedir y sumar minutos; cada comanda dice para cuándo es («→ 21:40», y «PARA LAS 21:40» en la impresa) | Empleado |
| `gestionar-mesas-empleado` | Estado de las mesas, en tarjetas o, con el mapa de mesas, en plano (`<app-sala-plano>`, SVG sin librerías, en un tablero oscuro: mapa general con todas las zonas y una pestaña por zona, mesas con sus sillas y un color por estado, nota de la reserva, tiempo abierta, marca de preparado sin servir, resaltar por estado y acercar o alejar). Al tocar una mesa, un panel al lado (abajo en el móvil) con sus datos y sus acciones (cobrar, cuenta, añadir pedido, reservar, cambiar de mesa, QR). Los colores del tablero están en `shared/plano/plano-tablero.css` y el dibujo, igual que en el editor, en `plano-dibujo.css`. La vista se guarda en `barhub.vistaMesas`; en el móvil empieza en lista | Empleado |
| `gestionar-pagos-efectivo` | Registro de pagos en efectivo | Empleado |
| `gestionar-caja` | Apertura, arqueo y cierre, e historial por semana, mes o año con sus totales | Empleado |
| `gestionar-stock` | Unidades, mínimo y agotado de cada producto, con +1 / −1, «Poner unidades», solo bajo mínimo y, con los ingredientes, su proveedor | Empleado |
| `facturas` | Libro de facturas (`/empleado/facturas`): facturas, rectificativas y anulaciones, de 50 en 50, con la descarga de cada factura en PDF con su QR dibujado en SVG (`documento-factura`; un PNG haría que pdfmake abriera un worker `blob:`, que la CSP no deja) el estado de cada registro en Hacienda (Pendiente, Enviada, Con errores, Rechazada) y, para el administrador, el recuadro **Envío a Hacienda** (qué falta, fallos, caducidad del certificado y lo que hay que **Subsanar**) y **Comprobar la cadena**. Se abre aunque la función esté apagada, para reimprimir las ya hechas | Empleado |
| `facturas/declaracion-responsable` | Declaración responsable del sistema de facturación (`/empleado/facturas/declaracion`), con los datos del fabricante que da el servidor, para leerla o imprimirla | Empleado |
| `gestionar-ingredientes` | Estado de cada ingrediente (disponible, queda poco, agotado) con los productos que lo llevan; el administrador añade, renombra, borra y elige el proveedor | Empleado |
| `gestionar-proveedores` | Lista de la compra por proveedor (enlaces `wa.me` y `mailto:` con el mensaje escrito, «Recibido») y, para el administrador, el alta y los cambios de proveedores | Empleado |

## 5. Área de administración

`admin/` · estilos compartidos en `crud-styles.css`. Cada entidad sigue el patrón **gestionar / editar / ver**.

| Módulo | Componentes | Función |
| :--- | :--- | :--- |
| `bienvenida` | — | Panel de Administración: indicadores y accesos a las tablas |
| `productos` | `gestionar-productos`, `editar-productos`, `ver-producto` | Catálogo de la carta |
| `pedidos` | `gestionar-pedidos`, `editar-pedidos`, `ver-pedido` | Control general de pedidos: sin alta ni borrado; se edita el estado, el cobro, la dirección y el teléfono, y se cancela con motivo |
| `detalles_pedidos` | `gestionar-detalles`, `ver-detalle` | Líneas de cada pedido, solo de consulta |
| `mesas` | `gestionar-mesas`, `editar-mesas`, `ver-mesa` | Mesas, con su número visible y su estado |
| `plano` | `editor-plano` | Plano del local por zonas con nombre libre (Planta 1, Terraza 1…), en pestañas, cada una interior o terraza: mesas (con sus sillas, `mesaConSillas`) y elementos fijos que se arrastran ajustados a la rejilla o se mueven con el teclado, propiedades de cada uno y guardado de todo a la vez con la versión leída (`PlanoService`, `shared/plano`). Solo con el mapa de mesas encendido |
| `usuarios` | `gestionar-usuarios`, `editar-usuarios`, `ver-usuario` | Cuentas, roles y permisos |
| `metricas` | — | Estadísticas y rendimiento del negocio |
| `registro-jornada` | — | Entradas, salidas y horas del personal, con rangos rápidos y una tarjeta por empleado |
| `auditoria` | — | Registro de auditoría con filtros por fechas, usuario, acción y resultado, paginado (`AuditoriaService`) |
| `ajustes-local` | — | Ajustes del local: datos, presentación y horario en los tres idiomas, redes, «Pedidos ahora» (pausa y minutos de más, el mismo componente que en las comandas), horario de pedidos por día (hasta dos franjas, «copiar el lunes a todos»), minutos antes del cierre, tiempo estimado de cada forma de pedir, zona de reparto por códigos postales, funciones, colores (con muestra y aviso si el contraste no llega al mínimo de WCAG), imágenes (logo, tres fotos del carrusel y la del local, con vista previa, subir y quitar) y aviso legal (`AjustesService`) Debajo, `correo-ajustes.component` (recuadro **Correo**: estado del SMTP y botón de prueba, con `CorreoService` de `/api/correo`). Debajo, **Acceso del personal** (`acceso-ajustes`): exigir o no la verificación en dos pasos |

## 6. Componentes compartidos

| Carpeta | Contenido |
| :--- | :--- |
| `shared/avisos` | Diálogo de éxito o error y avisos flotantes (`AvisoService` y `<app-avisos>`), ver la sección 8 |
| `shared/paginador` | `<app-paginador>` (rango, páginas y tamaño, con `[(pagina)]` y `[(tamano)]`) y `paginar()` para cortar una lista en el navegador. Con `(paginaChange)` y `[conTamano]="false"` vale para listados que pagina el servidor, como la auditoría |
| `shared/i18n` | Idiomas: textos, `IdiomaService`, tuberías `t` y `precio` y selector de idioma (ver la sección 9) |
| `shared/ritmo-pedidos` | «Pedidos ahora» (`<app-ritmo-pedidos>`, standalone con señales): estado de cada forma de pedir que acepta el local, pausar con motivo y hora de vuelta, reanudar y ±10 min. Lo usan las comandas y los ajustes; `[refresco]` lo vuelve a pedir con cada aviso de las comandas |
| `shared/alergenos` | Los 14 alérgenos y su icono en SVG (`<app-alergeno-icono>`) |
| `shared/aviso-sesion` | Aviso de que la sesión se va a cerrar por inactividad |
| `shared/reautenticacion` | Diálogo para confirmar que eres tú antes de una acción crítica |
| `shared/codigos-recuperacion` | Los códigos de recuperación de la verificación en dos pasos, para copiarlos o descargarlos |
| `shared/custom-toast` | Notificaciones flotantes (feedback visual) |
| `shared/footer` | Pie de página común |
| `shared/modals` | Diálogos reutilizables, p. ej. `modal-confirmar-eliminar` |
| `uicomponents/menu` | Navegación principal, que se compacta al bajar |

## 7. Actualización de datos en el cliente

Las comandas, la sala (lista y plano), las cuentas, los pagos en efectivo, el stock, los ingredientes, los proveedores y el seguimiento del cliente con sesión se actualizan con los avisos del servidor (Server-Sent Events, ver [backend.md](backend.md#6-actualización-de-datos)). `TiempoRealService.recargas(canal)` devuelve un `Observable` que emite cuando hay que volver a pedir los datos; cada pantalla lo combina con su petición de siempre (`switchMap`). Las escrituras se hacen siempre por REST.

| Aspecto | Detalle |
| :--- | :--- |
| Conexión | `fetch` leyendo el cuerpo como flujo, y no `EventSource`, que no deja enviar la cabecera `Authorization`: así el token no va en la URL ni en los logs |
| Canales | `personal` (todas las pantallas del personal) y `mis-pedidos` (seguimiento del cliente con sesión; sin cuenta no hay flujo y se pregunta cada 15 s) |
| Cuándo recarga | Al entrar, con cada aviso de `pedido`, `mesa` (y los demás: `producto`, `ingrediente`, `proveedor`, `plano`, `ritmo`) (los que llegan juntos en 250 ms se agrupan), al reconectar y, por si se perdiera alguno, cada 60 s |
| Sin conexión | Se reconecta sola esperando 1, 2, 4… hasta 30 s y, mientras tanto, recarga cada 5 s como antes. Un token caducado se renueva en la siguiente recarga, que va por `HttpClient` y su interceptor |
| Listas | `@for` con `track` por id: una recarga no vuelve a pintar las tarjetas ni cierra lo que estaba abierto |
| Buenas prácticas | La suscripción se cancela al salir de la pantalla (`takeUntil` en `ngOnDestroy`), lo que cierra la conexión |

### Comandas: aviso sonoro e impresión

- **Aviso sonoro** (`AvisoSonoroService`): dos pitidos cortos generados con Web Audio, sin ficheros de sonido, cuando entra una comanda nueva. Lo activa cada persona con el botón de la cabecera y se recuerda en el navegador (`barhub.avisoSonoroComandas`). Los navegadores solo dejan sonar después de un clic en la página, por eso al activarlo suena una vez de prueba.
- **Imprimir comanda**: cada tarjeta tiene un botón que pinta la comanda en `.ticket-comanda` y llama a `window.print()`. Mientras se imprime, el `body` lleva `imprimiendo-comanda` y `styles.css` oculta todo lo demás (`@media print` con `:has()`) y deja el ticket a 72 mm, el ancho que imprime una térmica de 80 mm, en letra monoespaciada, negro sobre blanco. Sigue el formato del ticket del cliente: nombre del local arriba (de los ajustes), «COMANDA #id» con el mismo número que el ticket (`BH-000123`), hora del pedido y de impresión, modalidad y ubicación (la dirección del cliente si es a domicilio, y su teléfono si es para llevar o recoger), productos con cantidad, notas y alérgenos por nombre («sin indicar, consultar» si el producto no los tiene indicados) y, al final, si está cobrado y cómo o, si no, el total a cobrar. La tarjeta de la pantalla también dice «Cobrado» o «Sin cobrar». Los datos salen de `gestionar-comandas/comanda.ts`, los mismos para la pantalla y la impresa. Al terminar (`afterprint`) todo vuelve a su estado. En la impresora, elegir el tamaño de papel de 80 mm y márgenes mínimos.

## 8. Estilos, temas y accesibilidad

| Elemento | Detalle |
| :--- | :--- |
| `crud-styles.css` | Estilos compartidos del área de administración |
| Estilos por componente | Hojas específicas de cada vista |
| Sin `!important` | `styles.css` (con `crud-styles.css`) se carga **antes** que Bootstrap, así que a igual peso gana Bootstrap. Para ganarle sin `!important`: en una hoja de componente, el atributo que añade Angular ya da peso de sobra; en las globales, `html` delante del selector (`html .search-input`); y contra una utilidad de Bootstrap, que ya lleva `!important` (`border`, `border-top`…), se cambia la variable que lee (`--bs-border-color`). Solo quedan los de la comanda impresa y los del movimiento reducido, que tienen que ganar a todo. Un cambio de CSS se comprueba con `e2e/visual` |
| `theme.service.ts` | Modo claro u oscuro. La primera visita siempre en claro; lo que elija el visitante se guarda en el navegador |
| `assets/` | Imágenes corporativas y de fondo |
| Fuentes | Inter (texto) y Merriweather (títulos), variables, y los iconos de Material, desde npm (`@fontsource-variable/*`, `material-icons`) en los `styles` de `angular.json`: se sirven con la web, sin Google Fonts (CSP `font-src 'self'`). En el CSS se usan con `var(--fuente-texto)` y `var(--fuente-titulos)` |
| Transiciones | `enableViewTransitions` en el router; las animaciones están en `styles.css` (`::view-transition-old/new(root)`). La barra y el pie tienen su propio `view-transition-name` para no moverse. Con `prefers-reduced-motion` no hay animación |
| Barra superior | Se queda arriba al bajar: el `sticky` está en `<app-menu>` (en `styles.css`). Lo que se pegue debajo usa `top: var(--alto-barra)` |
| Avisos | `AvisoService` (`shared/avisos`) con señales: `exito()` y `error()` abren un diálogo con título, mensaje, detalles y acciones; `flotante()` muestra un aviso breve. `<app-avisos>` está una sola vez en `app.component.html`. Diálogo para lo que cierra un proceso (pedido hecho, cobro registrado) y flotante para lo que el personal hace muchas veces (comandas, mesas, caja) |

**Colores de los pedidos:** el tipo y el estado de un pedido tienen paletas que no se pisan, definidas una vez en `styles.css` («Colores de los pedidos») para los dos temas. El tipo es azul en mesa, naranja para recoger y morado a domicilio; el estado es amarillo en cocina, cian preparado, rosa listo para recoger o de camino y verde servido. Las clases `tipo-mesa`, `tipo-recoger` y `tipo-domicilio` (de `claseTipo` en `shared/estados.ts`) y `estado-pedido-*` (de `claseColorEstado`) solo fijan variables (`--tipo-color`, `--tipo-fondo`, `--tipo-texto` y sus equivalentes del estado), y cada pantalla decide dónde las usa: la franja de la tarjeta en las comandas, los distintivos del panel, los cobros en efectivo, el seguimiento, el icono de cada forma de pedir en la carta y la gráfica de tipos de las métricas (`colorDeTipo`). Los iconos de cada tipo están en `ICONO_TIPO`.

**Accesibilidad (WCAG):** todas las interfaces se refactorizaron para cumplir los ratios mínimos de contraste: colores sólidos optimizados, eliminación de opacidades conflictivas en textos y contraste verificado en botones y elementos interactivos. Además, tras la auditoría de SonarQube, cada `<input>` y `<select>` tiene su `<label>` asociado para ofrecer nombres accesibles.

En la 2.1, a raíz de SonarCloud, se usan elementos nativos en lugar de roles ARIA: `<output>` para los mensajes que se anuncian (en vez de `role="status"`), `<dialog open>` para los diálogos propios (en vez de `role="dialog"`; `styles.css` le quita el estilo del navegador con `:where(dialog.dialogo-propio)`), `<fieldset>` para los grupos de botones y `<ul>` para las listas. Los colores que SonarCloud no podía medir sobre fondos transparentes pasan a fondos sólidos, y los iconos de acción del panel tienen un contraste de 5:1 o más.

## 9. Idiomas

Las pantallas del cliente están en **español, portugués (de Portugal) e inglés (británico)**. El personal y la administración siguen en español. Los textos de la interfaz se traducen en el navegador, sin librerías; los nombres y descripciones de los productos, que escribe el bar, vienen traducidos de la API (ver abajo).

| Pieza | Detalle |
| :--- | :--- |
| Textos | `shared/i18n/textos.es.ts` es la referencia; `textos.pt.ts` y `textos.en.ts` son `Record<Clave, string>`, así que TypeScript no deja compilar si falta una clave. Un test comprueba además que cada traducción lleva los mismos datos entre llaves (`{id}`, `{n}`...) |
| En las plantillas | `{{ 'carta.titulo' \| t }}` y, con datos, `{{ 'carta.mesa.opcion' \| t: { id: mesa.id } }}`. Precios con `{{ producto.precio \| precio }}` (`Intl.NumberFormat`: 12,50 € en español y portugués, €12.50 en inglés) |
| En el código | `IdiomaService.t(clave, datos)` para avisos y textos montados en TypeScript; `tSiExiste` para claves que salen de la API (estados de pedidos y mesas) |
| Cambio al momento | El idioma es una señal; las tuberías `t` y `precio` no son puras, así que al cambiarlo se repinta lo que esté a la vista, también en componentes `OnPush` |
| Selector | `SelectorIdiomaComponent` en el menú: una pastilla con tres botones redondos con la bandera de España, Portugal y Reino Unido (SVG dibujado, sin imágenes), como el interruptor del modo oscuro. Cada botón lleva el nombre del idioma en ese idioma, su `lang` y `aria-pressed` en el activo |
| Productos | `nombrePt`, `nombreEn`, `descripcionPt` y `descripcionEn` de cada producto (los escribe el administrador). `nombreDe()` y `descripcionDe()` de `producto-idioma.ts` eligen la del idioma y, si falta, la española. Se usan en la carta, la confirmación y el seguimiento |
| Primera visita | Siempre en español, esté el navegador en el idioma que esté (y en modo claro, aunque el sistema use el oscuro). Lo que elige el visitante se guarda en `barhub.idioma` (y el tema en `theme`) |
| Accesibilidad | Se cambia el `lang` de `<html>` para que los lectores de pantalla pronuncien bien. Los alérgenos tienen el nombre del Reglamento (UE) 1169/2011 en cada idioma |
| Stripe | El formulario de la tarjeta se crea con el idioma elegido (`elements({ locale })`) |
| Mensajes de la API | El servidor responde en español. `IdiomaService.delServidor(mensaje, clave)` lo muestra tal cual en español y, en portugués o inglés, pone el texto de la clave, que dice lo mismo sin los detalles (por ejemplo, «Incorrect code.») |
| Fechas | `IdiomaService.fecha()` y los formatos de las sesiones («há 2 horas», «2 hours ago») usan la configuración regional del idioma |
| Tests | `src/test-setup.ts` deja el idioma en español antes de cada fichero de Vitest, porque jsdom dice estar en inglés; los tests de idiomas lo cambian por su cuenta |
| Sin traducir | El ticket en PDF del pedido (factura simplificada, documento fiscal) y la comanda impresa para cocina, que salen en español |

Están traducidas todas las pantallas del cliente: menú y pie, portada, carta, confirmación del pedido, seguimiento, inicio de sesión, registro, verificación en dos pasos, recuperar la contraseña y los enlaces del correo, el perfil con sus cinco pestañas, contacto, la política de privacidad y los términos y condiciones (enteros), y los avisos comunes (sesión a punto de cerrarse, confirmar que eres tú, diálogos).
