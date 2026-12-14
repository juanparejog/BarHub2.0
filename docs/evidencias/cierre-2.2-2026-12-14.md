# Pasada final del cierre de la 2.2

Fecha: 2026-12-14 | Entorno: producción, VPS de OVHcloud (Ubuntu 24.04, 2 vCPU y 4 GB de RAM) con Docker Compose (perfiles `prod` y `soc`), en `https://barhub2.duckdns.org` | Versión: 2.2.0 (Spring Boot 4.2, Java 21, Angular 22)

Resultado: **todas las pruebas pasan, sin fallos**. La única prueba omitida es el pago con tarjeta en los E2E del CI, que no tiene claves de Stripe (2 tests).

El código de la 2.2.0 es el del commit `32e42a9` (techo de memoria del backend), que es el que corre en producción; el commit de la versión solo cambia documentación y números de versión.

## Resumen

| Prueba | Dónde | Resultado |
| :--- | :--- | :--- |
| Tests del backend (JUnit, unitarios e integración) | `./gradlew test` | **520 OK** en 73 clases, 0 fallos, 0 errores, 0 omitidos |
| Tests del frontend (Vitest) | CI, `npm test` | **409 OK** en 64 archivos |
| E2E (Playwright, Chromium) | CI, contra la aplicación completa en Docker | **61 OK** en 24 archivos (10,4 min); 2 omitidos: los de `15-pago-tarjeta` que necesitan las claves de pruebas de Stripe |
| Tests del SOC | CI, `python3 -m unittest discover -s seguridad/soc -p "test_*.py"` | **29 OK** |
| Secretos en el repositorio (gitleaks 8.30) | `gitleaks git .`, con las reglas de serie, sobre todo el historial (282 commits) | **0 secretos**. Falsos positivos revisados: las claves de Stripe inventadas de los tests, el nombre de una clave de traducción y el volcado de incidencias de SonarCloud que estuvo un commit en el repositorio (en `.gitleaksignore` y `.gitleaks.toml`) |
| Pruebas dinámicas de seguridad | Script propio contra `https://barhub2.duckdns.org/api` | **{{OK_SEGURIDAD}} OK, 0 fallos** en {{SECCIONES_SEGURIDAD}} secciones ([informe]({{INFORME_SEGURIDAD}}.md)) |
| Puesta en producción | Servidor | Todas las comprobaciones correctas (abajo) |

Las cuatro tareas del CI del commit `32e42a9` (build y análisis, E2E, SOC e imágenes Docker) terminaron en verde el 14 de diciembre de 2026.

## Pruebas dinámicas por sección

Lanzadas desde el propio servidor contra la web pública, a través de Caddy y con HTTPS. Antes se reinicia el backend, para que los bloqueos por IP de ejecuciones anteriores no den 429 donde no toca.

| Sección | OK |
| :--- | :---: |
{{TABLA_SEGURIDAD}}

Con HTTPS, la cabecera `Strict-Transport-Security`, que el script anota como informativa, ya tiene efecto: llega al navegador por una conexión cifrada.

## Puesta en producción

| Comprobación | Resultado |
| :--- | :--- |
| Servidor | VPS de OVHcloud con Ubuntu 24.04, 2 GB de intercambio y el backend con su techo de memoria (`mem_limit` de 1,5 GB) |
| HTTPS | Certificado emitido solo por Caddy para `barhub2.duckdns.org`, redirección de HTTP a HTTPS y cabeceras de seguridad (`Strict-Transport-Security`, CSP, `X-Frame-Options`) |
| Contenedores | Aplicación (MariaDB, backend, frontend, Caddy y DuckDNS) y SOC en marcha; solo Caddy publica puertos hacia fuera (80 y 443) |
| Bastionado | `seguridad/hardening/hardening-linux.py`: SSH solo con clave en el puerto 22022, cortafuegos que solo deja entrar SSH, HTTP y HTTPS, y Fail2Ban vigilando SSH |
| Copias de seguridad | Temporizador `barhub-copias.timer` activo (cada día a las 04:30), con la base de datos y las imágenes subidas, y una copia guardada fuera del servidor |
| SOC | Loki, Alloy, Alertmanager y Grafana en el servidor; los avisos llegan por Telegram. Grafana solo por túnel SSH |
| Uptime Kuma | Vigila la web pública; solo por túnel SSH |
| Reinicio de prueba | Tras reiniciar el servidor, todo vuelve a levantarse solo (aplicación, SOC, cortafuegos y temporizador de copias) |
| Demo | Bar de demostración cargado (`APP_SEED_DEMO`) y el administrador con la verificación en dos pasos |

## Pendiente después de la 2.2.0

- Correo real (SMTP con SPF, DKIM y DMARC): hasta entonces, los correos de la aplicación (confirmación de la cuenta y recuperación de la contraseña) no llegan a nadie.
- Stripe real, facturación conforme a VeriFactu, RGPD y cliente piloto ([hoja de ruta](../hoja-de-ruta.md#siguiente)).
