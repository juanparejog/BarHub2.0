# Tests de extremo a extremo (E2E)

Tests con [Playwright](https://playwright.dev) que recorren BarHub como un usuario, en un navegador real y contra la aplicación completa: Caddy, frontend, backend y MariaDB. Complementan a los tests unitarios (JUnit en el backend, Vitest en el frontend), que prueban cada pieza por separado.

## Qué se prueba

| Archivo | Recorrido |
| :--- | :--- |
| `01-publico.spec.ts` | Portada y menú; la carta no deja añadir productos sin indicar la modalidad; las pantallas del personal y del administrador rechazan a un visitante; un login incorrecto no inicia sesión; la web lleva una CSP estricta y un `<script>` inyectado no se ejecuta; las condiciones de venta se abren desde el pie |
| `02-pedido.spec.ts` | Un cliente nuevo se registra, no puede entrar hasta abrir el enlace de confirmación que llega a Mailpit, y después pide para recoger, confirma, descarga el ticket en PDF y ve el pedido en el seguimiento; no puede entrar en las pantallas del personal; el personal ve la comanda y la marca como lista; el administrador la ve en la gestión de pedidos |
| `03-caja.spec.ts` | El personal abre la caja y la cierra con su arqueo |
| `04-admin.spec.ts` | Panel de administración, listados de productos y usuarios (con sus roles) y métricas |
| `05-sesion.spec.ts` | Con un cliente creado por la API: la cookie de renovación es `HttpOnly` y `SameSite=Strict`; con el token de acceso caducado la sesión se renueva sola; si ya no se puede renovar, el login avisa; cerrar sesión revoca la cookie y el token en el servidor; el aviso de inactividad aparece con su cuenta atrás, "Seguir conectado" renueva y, sin respuesta, la sesión se cierra |
| `06-turno.spec.ts` | El administrador da de alta a un empleado desde el panel; el empleado entra con esa contraseña (configurando la verificación en dos pasos) y termina su turno desde el menú; el administrador lo ve en el registro de jornada |
| `07-correo.spec.ts` | Recuperar la contraseña con el enlace de Mailpit: la nueva sustituye a la vieja, cierra las sesiones de otros navegadores, el enlace no sirve dos veces, y un correo inexistente responde igual sin enviar nada |
| `08-dos-factores.spec.ts` | Un empleado nuevo no recibe ningún token hasta configurar la app de autenticación (QR, clave escrita, un código incorrecto no la activa) y guardar los 10 códigos de recuperación; sin el móvil entra con uno de ellos, que no sirve una segunda vez; el administrador se la restablece desde el listado de usuarios y el empleado tiene que configurarla otra vez |
| `09-perfil.spec.ts` | Mi perfil: cada pestaña tiene su URL y el botón «atrás» funciona; datos y dirección se guardan por separado; cambiar la contraseña cierra la sesión de otro navegador; se ven las sesiones abiertas y se cierran las demás; un cliente activa la verificación en dos pasos, su login la pide y la vuelve a quitar |
| `10-privacidad.spec.ts` | Cambio de correo: el enlace llega al nuevo (Mailpit) y el aviso al anterior, la cuenta no cambia hasta abrirlo y el enlace no sirve dos veces; cancelar el cambio deja el enlace sin efecto; descargar mis datos baja un JSON sin la contraseña; eliminar la cuenta cierra la sesión y el login deja de funcionar |
| `11-auditoria.spec.ts` | Un login fallido y un cliente que intenta leer la auditoría quedan anotados; el administrador los encuentra en *Admin → Auditoría* filtrando por usuario y acción |
| `12-alergenos-qr.spec.ts` | Crea por la API un producto con alérgenos y otro sin indicarlos (y los borra al final, también los que queden de una ejecución cortada): la carta muestra los iconos (con su nombre accesible) y «pregunta al personal», y el filtro de gluten esconde los dos; el QR de una mesa se dibuja en el navegador (`data:`) con la dirección de la propia web |
| `13-tiempo-real.spec.ts` | Avisos en tiempo real: sin sesión `401` y un cliente no abre el canal del personal; un pedido creado por la API aparece en la pantalla de comandas en menos de 4 s sin recargar (sin conexión tardaría 5) y se imprime en formato ticket (con `print` simulado y la página vista como impresión: solo el ticket, con producto, cantidad y alérgenos); el seguimiento del cliente cambia de paso cuando el personal marca el pedido como listo en otro navegador; un empleado reserva una mesa con su nota o le quita la reserva (el cliente recibe `403`) y otra pantalla abierta lo ve al momento |
| `14-idiomas.spec.ts` | El visitante cambia la carta a inglés y a portugués desde el menú: títulos, botones, alérgenos (también en los nombres accesibles), aviso de lo que falta y formato del precio; `lang` de la página; la elección se recuerda al recargar; con un navegador en portugués y el sistema en modo oscuro, la primera visita sale en español y en modo claro; inicio de sesión, registro, recuperación de la contraseña y textos legales en inglés y portugués; el perfil de un cliente (pestañas, sesiones abiertas, privacidad) en inglés; un producto con traducciones sale con su nombre y su descripción en inglés y en portugués (sin descripción en portugués, la española). El idioma se elige con los botones de bandera |
| `15-pago-tarjeta.spec.ts` | Pago con tarjeta: un pedido con tarjeta sin pago o con un id de pago inventado no se crea (`400` con las claves de Stripe, `503` sin ellas) y uno en efectivo que dice estar pagado queda pendiente; sin claves, la tarjeta aparece desactivada. Con las claves de pruebas en el backend, además (marcando la casilla de las condiciones de venta): pago con la tarjeta 4242 (el pedido queda `COMPLETADO` por el total del servidor) y la tarjeta 4000 0000 0000 0002, rechazada, que no crea el pedido. Estos dos dejan pasar las peticiones a Stripe |
| `16-ingredientes.spec.ts` | Un cliente abre la ficha de la tortilla (patata y huevo sin casilla, cebolla quitable), quita la cebolla, escribe una nota y pide para recoger: la confirmación dice «Sin cebolla» y la nota, el pedido guardado lleva `sin: ["Cebolla"]` y la comanda del personal «SIN CEBOLLA». Pedir sin un ingrediente fijo o con una nota de más de 100 caracteres da `400`. Usa la tortilla de los datos de demostración |
| `17-cancelar.spec.ts` | Un pedido para recoger hecho sin cuenta trae su enlace de seguimiento; el cliente lo abre sin registrarse, ve el pedido y lo cancela en los primeros minutos («lo has cancelado tú»). Con otro token, `404`; cancelarlo otra vez, `409`. Necesita que el local acepte recoger en efectivo y dé minutos para cancelar |
| `18-cuenta-mesa.spec.ts` | Juan y Pepe piden desde el QR de una mesa libre con su nombre: la mesa pasa a ocupada y su cuenta sale separada por comensal. El camarero cobra lo de Juan en efectivo, ve que no puede cerrar con pedidos sin servir, cobra el resto con el datáfono y cierra la cuenta: la mesa vuelve a estar disponible. Necesita una mesa libre y que el local acepte pedidos en mesa en efectivo con la cuenta por comensal |
| `19-funciones.spec.ts` | El administrador apaga la pantalla de cocina y la caja: el menú no las enseña, sus direcciones vuelven al inicio y abrir la caja da `409`; un pedido para recoger sale en «Pedidos en curso» de la sala y se marca servido desde allí. Al terminar deja los ajustes como estaban, aunque algo falle |
| `20-stock.spec.ts` | Con el stock apagado, `/stock` da `409`. El administrador lo enciende, pone 2 unidades a un producto y suma una en la pantalla **Stock**; un pedido de 3 la deja en 0 (la pantalla lo ve sola y lo marca agotado), otro pedido da `400` «está agotado», la carta lo enseña agotado con el botón de añadir desactivado y, al cancelar el pedido, vuelven las 3. Al terminar deja el producto y los ajustes como estaban, aunque algo falle |
| `21-ingredientes.spec.ts` | Con los ingredientes apagados, `/ingredientes` da `409`, y no se pueden encender sin el stock (`400`). El personal marca la cebolla como agotada en la pantalla **Ingredientes**: el gazpacho se pide sin ella aunque el cliente no la quite, y su ficha la enseña «Cebolla (agotado)» con la casilla desactivada. Con la patata agotada, la tortilla da `400` «se ha acabado «Patata»» y sale agotada en la carta. Usa la tortilla y el gazpacho de los datos de demostración y al terminar deja los ingredientes y los ajustes como estaban |
| `22-proveedores.spec.ts` | Con los proveedores apagados, la lista de la compra da `409`. El administrador da de alta un proveedor en la pantalla **Proveedores** (el teléfono se guarda solo con cifras) y se lo asigna a un producto en **Stock** y a la cebolla. Con el producto bajo mínimo y la cebolla quedando poco, la lista de la compra los junta en el pedido a ese proveedor con 5 unidades propuestas, y los enlaces de WhatsApp (`wa.me` con el prefijo 34) y de correo llevan el mensaje escrito. «Recibido» con 6 unidades deja el producto en 7 y la cebolla disponible. Al terminar deja el producto, la cebolla y los ajustes como estaban y borra el proveedor |
| `23-ajustes-pedidos.spec.ts` | El administrador pausa los pedidos a domicilio con el motivo «Sin repartidor» desde «Pedidos ahora»: la carta de un visitante lo dice y no deja elegirlos, el servidor le da `409` y el personal sí puede anotar uno. «+10 min» deja el tiempo para recoger en 35 (25 + 10) y el pedido nuevo guarda su hora estimada. Reanudado, con la zona de reparto en el 06001, la carta avisa al escribir el 28001 y el servidor lo rechaza (`400`); con el 06001 el pedido se crea con su código postal. Necesita que el local acepte recoger y a domicilio en efectivo; al terminar cancela los pedidos de prueba y deja la pausa, los minutos y los ajustes como estaban |
| `24-mapa-mesas.spec.ts` | Con el mapa de mesas encendido, el administrador añade en el plano una zona con una mesa nueva (que recibe un número libre), la mueve con las flechas y guarda. El camarero ve la sala en plano, toca una mesa libre, la reserva con una nota (sale en el plano) y con el teclado le quita la reserva; la vista en lista sigue ahí. Al terminar deja el plano, la mesa nueva y los ajustes como estaban. Los tests de la sala (`12`, `13` y `18`) abren las mesas en lista aunque el mapa esté encendido (`mesasEnLista`) |
| `25-facturas.spec.ts` | Facturas VERI*FACTU: con la función encendida, un pedido en efectivo cobrado tiene su factura simplificada (`F2`) con el QR de la AEAT, sale en el libro de facturas, se descarga en PDF, espera su envío a Hacienda (sin certificado, la página dice que no se envía), la cadena está entera y se abre la declaración responsable; al terminar se cancela el pedido (queda rectificada) y se dejan los ajustes como estaban |
| `26-acceso-personal.spec.ts` | Verificación en dos pasos opcional: el administrador deja de exigirla en los ajustes, un empleado nuevo entra solo con su contraseña y, al volver a exigirla, su login le pide configurarla; los ajustes públicos no lo dicen |

Los listados del panel y la carta van por páginas: los tests buscan lo que necesitan (`buscarEnListado()` y el buscador de la carta) en lugar de suponer que está en la primera.

En todos los tests se comprueba además que la página no lanza errores de JavaScript sin capturar y que nada infringe la política de seguridad de contenido (CSP) de Caddy: un script en línea, un `eval` o un recurso de un dominio no permitido hacen fallar el test. Solo se permiten peticiones a la propia aplicación: Stripe y Google Maps se bloquean para que el resultado no dependa de servicios de terceros (las fuentes y los iconos ya se sirven desde la propia web).

Los tests van uno detrás de otro (`workers: 1`) porque comparten la base de datos.

### Verificación en dos pasos

El administrador y los empleados tienen que pasar el segundo paso (los tests cuentan con que el local lo exige, como viene de serie). `iniciarSesion()` lo hace como la app del móvil: calcula el código TOTP con el secreto del usuario. Si el usuario aún no la tiene, la configura con la clave que muestra la pantalla y guarda el secreto y los códigos de recuperación en `e2e/.auth/totp.json` (fuera del repositorio). El servidor no acepta dos veces el código del mismo intervalo de 30 segundos, así que dos logins seguidos del administrador esperan al siguiente: por eso los tests de sesión usan un cliente.

## En el CI

El job `e2e` del workflow genera claves aleatorias, levanta la aplicación con `docker compose` y los datos de demostración (`APP_SEED_DEMO=true`), espera a que la API sirva la carta y ejecuta los tests. Si alguno falla, sube como artefacto el informe de Playwright con capturas y trazas. La imagen del frontend solo se publica en Docker Hub si pasan el análisis, los tests E2E y los del SOC.

## En local

Con la aplicación levantada en `http://localhost` (ver los [primeros pasos](../docs/primeros-pasos.md)):

```bash
cd e2e
npm ci --ignore-scripts
npm run navegador                     # descarga Chromium para Playwright (una vez)
read -rs 'E2E_ADMIN_PASSWORD?Clave del admin: '; echo; export E2E_ADMIN_PASSWORD   # zsh; en bash: read -rsp 'Clave del admin: ' E2E_ADMIN_PASSWORD
read -rs 'E2E_ADMIN_TOTP_SECRET?Clave TOTP del admin: '; echo; export E2E_ADMIN_TOTP_SECRET   # solo si ya la configuraste a mano
npm test
npm run informe                       # informe HTML del último resultado
```

Variables opcionales: `E2E_URL` (por defecto `http://localhost`), `E2E_ADMIN_USER` (por defecto `admin`), `E2E_MAILPIT_URL` (por defecto `http://localhost:8025`) y `E2E_ADMIN_TOTP_SECRET`. Esta última es la clave que mostró la pantalla al configurar la verificación del administrador (la de *«¿No puedes escanearlo? Escribe esta clave»*): hace falta si la configuraste tú desde el navegador. Antes de empezar se comprueba que lo sea: un código de 6 dígitos o un código de recuperación se rechazan con un aviso. Si la configuran los propios tests, la guardan en `e2e/.auth/totp.json`, y puedes añadir esa misma clave a tu app para entrar con ese administrador. Los tests de registro y recuperación leen los correos de Mailpit, así que tiene que estar levantado.

En local los tests escriben en tu base de datos: crean clientes `e2e_*`, `e2es_*`, `e2ep_*`, `e2ec_*` y `aud_*` (uno con un pedido de prueba; uno de los `e2ec_*` se elimina a sí mismo y queda anonimizado como `eliminado-<id>`) y empleados `emp_*` y `dosf_*`, y dejan una caja abierta y cerrada en el historial. Si al empezar hay una caja abierta, el test de caja la cierra primero.

### Comparación visual (solo en local)

Para cambios de CSS que no deberían notarse, `visual/pantallas.spec.ts` saca capturas de 25 pantallas (7 públicas y 18 del personal, el administrador y el perfil) en tema claro y oscuro, en escritorio y en móvil. No va en el CI ni en `npm test`: tiene su propia configuración, `playwright.visual.config.ts`.

```bash
npm run capturas:base   # con el código de antes: guarda las capturas de referencia en e2e/.capturas/
# cambiar el CSS, reconstruir el frontend (docker compose up -d --build frontend)
npm run capturas        # compara; cada diferencia queda en test-results como -expected, -actual y -diff.png
```

Se ocultan las partes que cambian solas en cada ejecución: las filas de la auditoría y del registro de jornada y las sesiones del perfil, porque cada inicio de sesión de los tests añade una. Conviene no usar la aplicación entre las dos ejecuciones, para que los datos sean los mismos.
