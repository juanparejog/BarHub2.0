# Estado y hoja de ruta

Qué se hizo en cada versión de BarHub 2.0 y qué viene después. Las tareas numeradas siguen la prioridad que se les dio al planificar; las que llevan «—» se añadieron por el camino. Cada cambio, con su detalle, está en el [CHANGELOG](../CHANGELOG.md).

| Versión | Fecha | Estado |
| :--- | :--- | :--- |
| 2.0.0 | 15 de noviembre de 2026 | Publicada |
| 2.0.1, 2.0.2 y 2.0.3 | 18, 19 y 20 de noviembre de 2026 | Publicadas |
| 2.1.0 | 29 de noviembre de 2026 | Publicada |
| 2.2.0 | 14 de diciembre de 2026 | Publicada, en producción con [demo pública](https://barhub2.duckdns.org) |
| 2.3.0 | 15 de diciembre de 2026 | Publicada: es la última versión etiquetada y la primera para vender |

## Hecho en 2.0.0

| Bloque | Estado |
| :--- | :--- |
| Base legal y estructura del repositorio | Hecho |
| Backend, base de datos y API REST | Hecho |
| Rediseño de la interfaz (cliente, personal y administración) | Hecho |
| Auditorías locales (Snyk, SonarQube, Trivy) | Hecho |
| Endurecimiento del backend y pruebas de seguridad dinámicas | Hecho |
| Pipeline CI/CD del frontend y análisis en SonarCloud (Quality Gate superado) | Hecho |
| Dependabot, acciones de GitHub fijadas por SHA y revisión de secretos con gitleaks | Hecho |

## Hecho en 2.0.1

| Bloque | Estado |
| :--- | :--- |
| Tests del backend (servicios, JWT, autenticación y permisos por rol) y cobertura con JaCoCo en SonarCloud | Hecho |
| Modo oscuro con contraste revisado (WCAG AA) en las pantallas públicas y de administración | Hecho |
| Bloqueo de intentos repetidos en el login, caducidad del token a 4 horas y contraseña actual para cambiarla | Hecho |
| Accesibilidad: avisos a lectores de pantalla, errores de formulario asociados a su campo y movimiento reducido | Hecho |
| Limpieza de configuración: conector de MariaDB, healthcheck, `DB_USERNAME` unificado, actuator y Caddyfile | Hecho |
| Prueba de escalada de privilegios con evidencia en `docs/evidencias` | Hecho |
| Despliegue verificado desde un clon limpio con Docker Compose | Hecho |

## Hecho en 2.0.2

| Bloque | Estado |
| :--- | :--- |
| Dominio del Caddyfile y orígenes CORS como variables de entorno (`SITE_ADDRESS` y `CORS_ALLOWED_ORIGINS`) | Hecho |
| Alertas de dependencias analizadas: limitaciones de Angular 14 documentadas en `SECURITY.md` y Dependabot ajustado a esa versión | Hecho |
| Actualizaciones seguras aplicadas (Gradle 8.14, acciones de GitHub y dependencias menores del frontend) y bloqueo de dependencias del backend regenerado | Hecho |
| Los `.jar` compilados ya no se versionan y la documentación de Caddy refleja la configuración real | Hecho |

## Hecho en 2.0.3

| Bloque | Estado |
| :--- | :--- |
| Tema oscuro sobre el modo de color nativo de Bootstrap 5.3, sin pisar a Bootstrap con `!important` (tema claro verificado idéntico con capturas automáticas) | Hecho |
| Estilos: `transition: all` sustituido por las propiedades que se animan y clases de Bootstrap adaptables al tema | Hecho |
| SonarCloud: quality gate superado; cobertura medida en el backend | Hecho |
| Dependencias del build parcheadas sin migrar (overrides en la misma rama) | Hecho |

## Hecho en 2.1.0

| Prioridad | Bloque | Estado |
| :-: | :--- | :--- |
| 7 | Migración a Spring Boot 4.2 (Spring Framework 7, Spring Security 7 y Jackson 3), Java 21 y conexión con MariaDB cifrada | Hecho |
| 8 | Migración de Angular 14 a 22, versión a versión, con Node 24 y build con esbuild | Hecho |
| 9 | Tests del frontend (Vitest) con cobertura en SonarCloud, y tests E2E con Playwright en el CI | Hecho |
| 10 | Alérgenos: los 14 del reglamento europeo, con iconos, filtro en la carta y en las comandas impresas | Hecho |
| 11 | Código QR por mesa, dibujado en el navegador y listo para imprimir | Hecho |
| 12 | Español, portugués e inglés en todo lo del cliente, con productos traducidos por el bar | Hecho |
| 13 | Impresión de comandas en formato ticket (80 mm) y pantalla de comandas en tiempo real | Hecho |
| 14 | SOC en local: Loki, Alloy, Alertmanager y Grafana, con 8 reglas de alerta | Hecho |
| 15 | Stripe en modo de pruebas, con el pago comprobado en el servidor | Hecho |
| — | Seguridad de las cuentas: sesiones en el servidor, verificación en dos pasos, confirmación del correo, recuperación de la contraseña, perfil por pestañas y privacidad | Hecho |
| — | Registro de jornada, registro de auditoría, paginación y estilos revisados, guías de uso con capturas nuevas | Hecho |

## Hecho en 2.2.0: la lógica del bar y el despliegue

El detalle está en el [CHANGELOG](../CHANGELOG.md), en «2.2.0», y la pasada final en [cierre-2.2-2026-12-14](evidencias/cierre-2.2-2026-12-14.md).

| Prioridad | Tarea | Estado |
| :-: | :--- | :--- |
| 16 | Ajustes del local: datos, textos en tres idiomas, redes, funciones, colores, logo y fotos de cada bar, desde el panel y sin tocar código | Hecho |
| 17 | Modo complemento del TPV (sin caja ni ticket de venta) y reglas del local comprobadas en el servidor | Hecho |
| 18 | QR de mesa con un token que se comprueba al crear el pedido, para que no se pueda pedir a nombre de otra mesa | Hecho |
| — | Estados de pedidos y mesas iguales en la web y en el servidor, y edición de pedidos del panel corregida | Hecho |
| — | Comanda con el formato del ticket de cada bar (nombre del local, mismo número, dirección y teléfono del cliente) y con si está cobrada | Hecho |
| — | Ingredientes de cada producto (el bar marca cuáles se pueden quitar), ficha del producto con casillas para quitarlos y una nota; la comanda y el ticket lo dicen | Hecho |
| — | Colores con transparencia sacados de los colores del local (`color-mix` sobre `--brand-blue` y `--brand-accent`) | Hecho |
| — | Pedidos que se cancelan con motivo (ya no se borran), pasos por tipo comprobados en el servidor y seguimiento sin cuenta | Hecho |
| — | Cuenta de cada mesa: Ocupada automática, reservas con nota, cobro por comensal, mover y cerrar la mesa | Hecho |
| — | Funciones que cada local enciende o apaga, comprobadas también en el servidor | Hecho |
| — | Stock de productos, catálogo de ingredientes con agotados, y proveedores con la lista de la compra por WhatsApp o correo | Hecho |
| — | Ajustes de pedidos: pausa, horario, tiempo estimado y zona de reparto por código postal | Hecho |
| — | Mapa de mesas: número de mesa, editor del plano por zonas y sala en plano para el camarero | Hecho |
| — | `!important` quitados de las pantallas, del menú en móvil y de los estilos comunes del panel (quedan solo los de impresión y movimiento reducido), comprobado con la comparación visual de `e2e/visual` | Hecho |
| — | Script de copias de seguridad (base de datos e imágenes subidas) con envío fuera del servidor, temporizador diario y restauración probada (`infra/copias`) | Hecho |
| 19 | Despliegue en VPS con HTTPS, bastionado, copias de seguridad programadas y demo pública ([barhub2.duckdns.org](https://barhub2.duckdns.org)) | Hecho |
| 20 | SOC en producción, con avisos por Telegram, y Uptime Kuma vigilando la web | Hecho |
| — | Techo de memoria del backend, para que Java no se quede con la memoria del servidor | Hecho |

## Hecho en 2.3.0: la versión para vender

El detalle está en el [CHANGELOG](../CHANGELOG.md), en «2.3.0», y las pruebas del cierre en [cierre-2.3-2026-12-15](evidencias/cierre-2.3-2026-12-15.md).

| Prioridad | Tarea | Estado |
| :-: | :--- | :--- |
| — | Varios bares en el mismo servidor, cada uno con su base de datos, sus imágenes, sus claves y su dominio, detrás de un Caddy común, con un script de alta, actualización y baja ([`infra/bares`](../infra/bares/README.md)) | Hecho |
| — | Primer administrador sin datos de demostración, para dar de alta un bar real | Hecho |
| 21 | Stripe real: avisos firmados de Stripe, devolución de los pagos sin pedido, límite de intentos, condiciones de venta y claves de cada bar ([guía](pagos-stripe.md)) | Hecho |
| — | Facturas VERI\*FACTU: factura simplificada, rectificativa y anulación, numeración por serie, huella encadenada, QR y libro de registros ([facturas](facturas-verifactu.md)) | Hecho |
| — | Envío de los registros a la AEAT con el certificado del local, reintentos, subsanación y [declaración responsable](declaracion-responsable.md) | Hecho |
| — | Correo SMTP real con cifrado, avisos al arrancar y prueba desde los ajustes ([guía](correo.md)) | Hecho |
| — | Búsqueda de secretos con gitleaks en cada push, que frena la publicación de las imágenes | Hecho |

## Siguiente

Antes de cobrar al primer bar:

| Tarea | Objetivo |
| :--- | :--- |
| Llevar la 2.3.0 al servidor y dar de alta el primer bar con su dominio | Que cada bar tenga su copia de BarHub en el VPS |
| Probar el envío a la AEAT en el entorno de pruebas con un certificado real | Ver los registros aceptados por Hacienda antes de pasar al entorno real |
| Revisar con un asesor la declaración responsable y con un abogado las condiciones de venta, y firmar la declaración | Vender con la documentación que pide la ley |
| Dominio propio con SPF, DKIM y DMARC | Que los correos lleguen y no vayan a spam |
| Claves reales de Stripe de cada bar y su aviso firmado | Cobrar de verdad |
| RGPD: contrato de encargado del tratamiento con cada bar | Tratar los datos de sus clientes con un contrato |

## Más adelante

| Versión o momento | Tarea |
| :--- | :--- |
| Con el primer bar | Precio cerrado y más bares piloto |
| Aparcado | Analítica adicional |
