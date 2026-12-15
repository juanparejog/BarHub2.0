# Pruebas del cierre de la 2.3

Fecha: 2026-12-15 | Entorno: desarrollo (Linux, Java 21, Node 22) y CI de GitHub | Versión: 2.3.0 (Spring Boot 4.2, Java 21, Angular 22)

Resultado: **todas las pruebas lanzadas pasan, sin fallos**. La 2.3.0 todavía no está en el servidor: la pasada contra producción y las pruebas con Hacienda y con Stripe en real se hacen al llevarla, antes de cobrar al primer bar (abajo).

## Resumen

| Prueba | Dónde | Resultado |
| :--- | :--- | :--- |
| Tests del backend (JUnit, unitarios e integración) | `./gradlew test` | **574 OK** en 83 clases, 0 fallos, 0 errores, 0 omitidos |
| Tests del frontend (Vitest) | `npx ng test --watch=false` | **433 OK** en 68 archivos |
| Build de producción del frontend | `npx ng build` | Correcto |
| Tests del SOC | `python3 -m unittest discover -s seguridad/soc -p "test_*.py"` | **31 OK** |
| Secretos en el repositorio (gitleaks 8.30.0) | `gitleaks git .` desde la 2.2.0 hasta la 2.3.0, y el job `secretos` del CI sobre toda la historia | **0 secretos**. Falso positivo nuevo revisado: el secreto de webhook inventado de los tests de Stripe (en `.gitleaks.toml`) |
| E2E (Playwright, Chromium) | CI, contra la aplicación completa en Docker | Los lanza el CI con el commit de la versión. Archivos nuevos o ampliados en la 2.3: `01-publico` (condiciones de venta), `15-pago-tarjeta` y `25-facturas` |

## Comprobaciones de las piezas nuevas

| Pieza | Cómo se ha comprobado |
| :--- | :--- |
| Varios bares | Dos bares levantados con `infra/bares/bar.sh` detrás del proxy común, cada uno con su base de datos y su dominio, con HTTPS de prueba de Caddy |
| Stripe real | Avisos firmados (firma buena, de otro secreto y antigua), pago sin pedido devuelto pasado el rato, devolución entera desde Stripe, casilla de las condiciones, modo real solo con el secreto de los avisos y límite de intentos por IP y por cuenta, con Stripe simulado |
| Facturas VERI\*FACTU | Huella comprobada con los ejemplos oficiales de la AEAT, cadena recalculada desde la API, QR con la dirección de cotejo, factura, rectificativa y anulación desde pedidos, cuentas y devoluciones |
| Envío a la AEAT | El XML que se envía y la respuesta validados con los esquemas oficiales (versión 1.0); 18 tests contra una AEAT simulada: aceptados, rechazados, duplicados, caídas, espera entre envíos, subsanación y anulación sin registro previo; conexión con certificado de cliente (PKCS#12) probada con un certificado generado |
| Correo | Tests del estado del SMTP, la prueba con el servidor caído y los avisos al arrancar con Mailpit y sin cifrar; los correos de la aplicación, con sus tests de integración de siempre |

## Pendiente antes de cobrar al primer bar

- Llevar la 2.3.0 al servidor y lanzar allí la pasada del script de seguridad, como en el [cierre de la 2.2](cierre-2.2-2026-12-14.md).
- Envío a la AEAT en el entorno de pruebas (`prewww1.aeat.es`) con un certificado electrónico real, y ver los registros aceptados.
- Declaración responsable revisada por un asesor y firmada; condiciones de venta revisadas por un abogado.
- Dominio propio con SPF, DKIM y DMARC, y el botón de prueba del correo en verde.
- Claves reales de Stripe del bar y un primer cobro pequeño devuelto después.

El resto está en la [hoja de ruta](../hoja-de-ruta.md#siguiente).
