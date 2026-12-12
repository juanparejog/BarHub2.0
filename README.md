<div align="center">

<img src="docs/img/logo.png" alt="BarHub 2.0" width="320">

# BarHub 2.0

### Carta digital por QR y gestión operativa para bares y restaurantes

Pedidos desde el móvil, comandas con actualización automática, control de caja y un ciclo de desarrollo pensado con la seguridad en mente.

<br>

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Angular](https://img.shields.io/badge/Angular_22-DD0031?style=for-the-badge&logo=angular&logoColor=white)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![MariaDB](https://img.shields.io/badge/MariaDB-003545?style=for-the-badge&logo=mariadb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

![GitHub Actions](https://img.shields.io/badge/CI-GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)
![SonarQube](https://img.shields.io/badge/Calidad-SonarQube_·_SonarCloud-4E9BCD?style=flat-square&logo=sonarqubeserver&logoColor=white)
![Snyk](https://img.shields.io/badge/Dependencias-Snyk-4C4A73?style=flat-square&logo=snyk&logoColor=white)
![Trivy](https://img.shields.io/badge/Contenedores-Trivy-1904DA?style=flat-square&logo=aqua&logoColor=white)
![Versión](https://img.shields.io/badge/Versión-2.1.0-0A2342?style=flat-square)
![Licencia](https://img.shields.io/badge/Licencia-Propietaria-lightgrey?style=flat-square)

[Funcionalidades](#funcionalidades) ·
[Arquitectura](#arquitectura) ·
[Seguridad y calidad](#seguridad-y-calidad) ·
[Estado](#estado-del-proyecto) ·
[Arranque](#arranque-en-local) ·
[Estructura](#estructura-del-repositorio) ·
[Documentación](#documentación)

</div>

---

## Sobre el proyecto

BarHub 2.0 es una aplicación full-stack para establecimientos de hostelería. El cliente escanea un QR, mira la carta y pide desde su móvil sin instalar nada. El personal gestiona mesas, comandas y cobros en efectivo con actualización automática, y la gerencia lleva el control de la caja y consulta estadísticas del negocio.

Es la segunda versión de mi TFC. Esta vez me he centrado en tres cosas: rediseñar la interfaz, añadir los módulos de caja y analítica, y trabajar el ciclo de vida seguro del software, con auditorías de dependencias, calidad de código y contenedores, integración continua y bastionado del servidor.

> [!NOTE]
> **Estado actual:** la aplicación funciona y está auditada en local, con un SOC automático que avisa de los ataques. El despliegue en VPS sigue pendiente. Más abajo está el [estado detallado](#estado-del-proyecto).

---

## Funcionalidades

<table>
<tr>
<td width="33%" valign="top">

#### Cliente

- Carta digital por QR: el QR de la mesa abre la carta con la mesa ya elegida, y lleva un token que el servidor comprueba al pedir
- Buscador, categorías y los 14 alérgenos del reglamento europeo, con filtro para ocultar lo que lleve cada uno
- Pedido en mesa, a recoger o a domicilio
- Seguimiento del pedido en tiempo real
- Pago en efectivo y con tarjeta (Stripe en modo de pruebas, sin cargos reales), con el pago comprobado en el servidor
- Registro con confirmación del correo, recuperación de la contraseña y verificación en dos pasos opcional
- Perfil por pestañas: datos personales, dirección de entrega, cuenta y correo (cambio de correo con enlace de confirmación), seguridad (contraseña, verificación en dos pasos y sesiones abiertas) y privacidad (descargar mis datos y eliminar la cuenta)
- Historial de pedidos
- Todo lo del cliente en español, portugués e inglés, con selector de banderas, y productos traducidos por el bar

</td>
<td width="33%" valign="top">

#### Personal y sala

- Comandas, estado de mesas y pagos en tiempo real, con aviso sonoro opcional
- Comanda impresa en formato ticket (impresora térmica de 80 mm) con los alérgenos
- Confirmación de pagos en efectivo en barra y en mesa
- Apertura y cierre de caja con arqueo, ventas del turno al momento e historial por semana, mes o año
- Control de descuadres por turno
- Turno de cada empleado, que empieza al iniciar sesión y termina con «Terminar turno»
- Verificación en dos pasos obligatoria para el personal

</td>
<td width="33%" valign="top">

#### Administración

- Gestión de productos, precios, alérgenos y traducciones
- Gestión de mesas, pedidos y usuarios, con paginación; alta de empleados y restablecimiento de su verificación en dos pasos
- Roles: `admin`, `empleado` y `cliente`
- Métricas: ingresos, productos más vendidos y horas pico
- Registro de jornada del personal
- Registro de auditoría: quién hizo qué, cuándo y desde dónde

</td>
</tr>
</table>

---

## Arquitectura

```mermaid
flowchart LR
    C["Cliente<br/>(escanea QR)"] -->|HTTPS| P["Caddy<br/>proxy inverso + TLS"]
    S["Personal / Admin"] -->|HTTPS| P
    P --> F["Angular<br/>frontend"]
    P --> B["Spring Boot<br/>API REST + JWT"]
    F -->|REST| B
    B -.->|avisos en tiempo real SSE| F
    B --> D[("MariaDB")]
    B -->|pagos| T["Stripe"]
```

### Stack

| Capa | Tecnologías |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 4.2, Spring Security 7, JWT (jjwt 0.13), Gradle |
| **Frontend** | Angular 22 (build con esbuild), TypeScript 6, Bootstrap 5.3, Bootstrap Icons |
| **Base de datos** | MariaDB, con TLS |
| **Tests** | JUnit y Mockito (backend), Vitest (frontend), Playwright (E2E) |
| **Infraestructura** | Docker (multi-stage), Docker Compose, Caddy, DuckDNS, Uptime Kuma, Mailpit (correo en local) |
| **SOC** | Grafana Alloy, Loki, Alertmanager y Grafana ([`seguridad/soc/`](./seguridad/soc)) |
| **Calidad y seguridad** | SonarQube / SonarCloud, Snyk, Trivy, GitHub Actions, Dependabot |

---

## Seguridad y calidad

He intentado tratar la seguridad como parte del desarrollo y no como algo que se pega al final. Estos son los resultados de las auditorías (el detalle y las capturas están en [`docs/`](./docs)):

| Herramienta | Alcance | Antes | Después |
| :--- | :--- | :---: | :---: |
| **SonarQube** (local) | Backend | 48 incidencias | 0 abiertas, Quality Gate superado |
| **SonarQube** (local) | Frontend | 1 de seguridad, 145 de fiabilidad, 173 de mantenibilidad | 0 abiertas, Quality Gate superado |
| **SonarCloud** (CI, 15-nov-2026) | Repositorio completo | 10 de seguridad (C), 49 de fiabilidad (C), 363 de mantenibilidad (A) | 0 de seguridad (A), 45 de fiabilidad (A), 363 de mantenibilidad (A) |
| **SonarCloud** (CI, cierre de la 2.1, 28-nov-2026) | Código nuevo de la 2.1 | 131 incidencias, fiabilidad D y seguridad D, Quality Gate no superado | 0 abiertas, todo A, cobertura 81,6 %, Quality Gate superado ([detalle](docs/auditorias.md#revisión-del-28-de-noviembre-de-2026-cierre-de-la-21)) |
| **Snyk** | Dependencias del backend | 136 incidencias | 2 (reanálisis del 28-nov-2026, con Spring Boot 4.2): ninguna crítica y ninguna explotable, sin parche publicado ([detalle](docs/auditorias.md)) |
| **Snyk** | Dependencias del frontend y de los E2E | 29 incidencias | 0 (reanálisis del 28-nov-2026, con Angular 22) |
| **Trivy** | Dockerfiles | 1 HIGH y 2 LOW | 0 (usuario no root y `HEALTHCHECK`) |
| **Trivy** | Dependencias de todo el repositorio | — | 0 altas o críticas (28-nov-2026) |
| **Dependabot** | Alertas de GitHub | 53 abiertas | 0 (28-nov-2026) |

> El Quality Gate de SonarCloud se evalúa sobre el código nuevo de cada versión (`sonar.projectVersion`) y está superado desde la 2.0.3: la cobertura se mide en el backend con JaCoCo y los avisos que quedan están revisados. Desde la 2.1 el frontend también tiene tests (Vitest) y su cobertura se envía a SonarCloud, de modo que el código nuevo del frontend tiene que cumplir el mismo 80 % que el backend.

> [!IMPORTANT]
> Los avisos de Spring Framework 6.2, Spring Security 6.5 y Angular 14 solo tenían corrección migrando de versión mayor. En la 2.1 el backend ya está en Spring Boot 4.2 (Spring Framework 7 y Spring Security 7) y el frontend en Angular 22: Dependabot ha pasado de 53 alertas abiertas a 0, y Snyk de 54 incidencias (29 + 25) a 2 en el backend, que no son explotables en BarHub y no tienen parche ([detalle](docs/auditorias.md)).

<!-- autenticacion -->
### Autenticación y sesiones

- Contraseñas con hash en la base de datos. Sesión con token de acceso JWT de 15 minutos y token de renovación rotatorio en una cookie `HttpOnly` y `SameSite=Strict`, con detección de reutilización. La sesión vive en el servidor: cerrar sesión la revoca al momento, y cada rol tiene su límite de inactividad y de duración (administrador 15 min / 8 h, empleado 30 min / 10 h, cliente 1 h / 12 h).
- Bloqueo temporal del inicio de sesión, por usuario y por IP: 5 intentos fallidos seguidos de un mismo usuario bloquean esa cuenta 15 minutos, y 20 fallos desde una misma IP (aunque sean contra cuentas distintas) bloquean esa IP 15 minutos. Responde 429 con `Retry-After`. También cuentan los usuarios que no existen, para no revelar cuáles existen.
- Verificación en dos pasos con una app de autenticación (TOTP, RFC 6238), obligatoria para el administrador y los empleados: la configuran en su primer inicio de sesión escaneando un código QR y no reciben ningún token hasta escribir el código del móvil. Un código no se acepta dos veces, los códigos incorrectos cuentan para el bloqueo del login y hay 10 códigos de recuperación de un solo uso para entrar sin el móvil. El secreto se guarda cifrado con AES-256-GCM y de los códigos de recuperación solo su HMAC.
- Acciones críticas con confirmación («modo sudo»): dar de alta, editar o borrar usuarios y restablecer la verificación de un empleado exigen que el administrador haya demostrado quién es en los últimos 5 minutos (al iniciar sesión o escribiendo de nuevo el código de su app). Se comprueba en el servidor, con la sesión, así que un token robado no basta. Si ha pasado más tiempo, la aplicación pide el código en una ventana y repite la acción sola.
- Para cambiar la propia contraseña hay que indicar la actual.

**Limitaciones conocidas** (decisiones asumidas en esta versión):

- El contador de intentos vive en la memoria del backend: se reinicia al reiniciar el servicio y no se comparte entre varias instancias. Con una sola instancia es suficiente; para escalar habría que moverlo a Redis o a la base de datos.
- El bloqueo por usuario permite que alguien bloquee a propósito la cuenta de otra persona durante 15 minutos (desde cualquier IP). Es el precio de frenar a quien prueba claves contra una cuenta desde muchas IP; el bloqueo por IP cubre el caso contrario.
- La primera configuración de la verificación en dos pasos la hace quien conoce la contraseña: el administrador y cada empleado tienen que activarla en cuanto tengan su cuenta. Una vez activa, cambiarla exige que el administrador la restablezca (ver *Arranque en local*).
- Los login a medias (contraseña correcta, falta el código) se guardan en memoria durante 5 minutos: si el backend se reinicia, hay que volver a escribir la contraseña.

### Pruebas de seguridad dinámicas

Además de las auditorías estáticas, he probado el backend en ejecución (instancia local con Docker Compose, a través de Caddy) con un script propio: en la última ejecución, ya con los ajustes del local y el token del QR de las mesas de la 2.2, **154 comprobaciones y 0 fallos** ([informe](docs/evidencias/seguridad-2026-12-06.md)); en el cierre de la 2.1 fueron 138 ([informe](docs/evidencias/seguridad-2026-11-28.md)). La pasada final de todas las pruebas automáticas está en [`docs/evidencias/cierre-2.1-2026-11-28.md`](docs/evidencias/cierre-2.1-2026-11-28.md).

| Área | Qué se comprueba | Resultado |
| :--- | :--- | :---: |
| Registro | No se puede obtener el rol de admin o de empleado al registrarse | Verificado |
| Control de acceso | 36 rutas protegidas frente a anónimos y clientes (401 / 403), también una ruta no declarada | 0 fallos |
| Propiedad de los datos | Un cliente no lee ni modifica el perfil de otro ni se asigna roles | Verificado |
| Pedidos | El servidor ignora los precios, el estado y el usuario enviados por el cliente | Verificado |
| Pagos con tarjeta | Sin pago cobrado en Stripe, con un id inventado o con el estado de pago del cliente, el pedido no queda pagado; el importe del pago lo pone el servidor | Verificado |
| JWT | Firma alterada y `alg=none` rechazados | Verificado |
| Subidas | Extensión, tipo, firma del fichero, tamaño y ruta | Verificado |
| Errores | Respuestas genéricas y `404` en recursos inexistentes | Verificado |
| Fuerza bruta en el login | Bloqueo tras 5 intentos fallidos (429 con `Retry-After`), cubierto por tests | Verificado |
| Cabeceras y CSP | Cabeceras de seguridad y CSP estricta, sin scripts ni fuentes de fuera salvo Stripe; el endpoint de avisos de la CSP solo acepta informes | Verificado |
| Correo | Enlaces de confirmación, recuperación y cambio de correo de un solo uso, con el token en el fragmento; misma respuesta exista o no la cuenta | Verificado |
| Dos pasos, perfil y privacidad | Desafíos inventados, reautenticación, sesiones ajenas, descarga de datos sin secretos y eliminación de la cuenta | Verificado |
| Tiempo real | Canales cerrados sin sesión, el del personal cerrado a clientes y cada cliente solo con sus pedidos | Verificado |
| Ajustes del local | Se leen sin sesión y solo con los datos públicos; sin sesión o como cliente no se cambian; el servidor aplica las formas de pedir y de pago del local | Verificado |

### SOC: detección y alertas

Los logs de Caddy y del backend pasan por un SOC propio ([`seguridad/soc/`](./seguridad/soc)): Grafana Alloy los recoge, Loki los guarda 30 días y vigila 8 reglas de alerta, Alertmanager avisa por correo (o Telegram) y Grafana los muestra en un panel. Todo con Docker Compose (perfil `soc`) y sin abrir puertos hacia fuera.

| Alerta | Qué detecta |
| :--- | :--- |
| Fuerza bruta | Inicios de sesión, segundos pasos o reautenticaciones fallidos desde una IP, o muchos repartidos entre IP |
| Accesos denegados y privilegios | Pruebas de zonas de otro rol, y altas, ediciones o bajas de usuarios |
| Escaneo y errores | Muchas respuestas 4xx para una IP, 5xx y errores del backend |
| CSP | Cualquier recurso que el navegador bloquee por la política de seguridad de contenido |

`seguridad/soc/soc.py` (Python, sin dependencias) lo valida, lo despliega y lo prueba con un ataque simulado: comprueba que las alertas llegan a Alertmanager y los correos al buzón. En CI, el job `soc` carga y evalúa las reglas en un Loki real. Detalle en [`seguridad/soc/README.md`](seguridad/soc/README.md).

### Pipeline CI/CD

```mermaid
flowchart LR
    A["Push"] --> B["Build y tests<br/>(Vitest y JUnit)"]
    B --> C["SonarCloud<br/>Quality Gate"]
    A --> D["Tests E2E<br/>(Playwright con Docker Compose)"]
    A --> S["SOC<br/>(reglas en un Loki real)"]
    C --> E["Imagen Docker<br/>multi-stage"]
    D --> E
    S --> E
    E --> F["Docker Hub"]
```

El pipeline compila el frontend, ejecuta sus tests (Vitest) y los del backend (JUnit), con cobertura de los dos, y lo analiza todo en SonarCloud. En paralelo levanta la aplicación completa con Docker Compose y la recorre con Playwright: registro, pedido con ticket en PDF, comandas, caja y panel de administración ([`e2e/`](./e2e)). El job `soc` prueba la configuración del SOC y sus reglas en un Loki real. La imagen solo se publica en Docker Hub si pasa todo.

<details>
<summary><b>Prácticas de seguridad aplicadas</b></summary>

<br>

- **Secretos fuera del repositorio:** las credenciales van en un `.env` ignorado por git, el `docker-compose.yml` solo las referencia y el repo incluye un [`.env.example`](./infra/docker/.env.example) sin valores reales.
- **Autenticación y autorización:** JWT, control de acceso por roles en el backend con regla por defecto de denegar, comprobación de propiedad en los datos de usuario (mismo `404` exista o no el recurso) y guardas de ruta en el frontend.
- **Datos del cliente no fiables:** el precio, el estado y el usuario de un pedido los calcula el servidor; el cliente no puede fijarlos.
- **Subidas de archivos:** extensión, Content-Type y firma del fichero comprobados, tamaño limitado, nombre generado en el servidor y borrado restringido a la carpeta de subidas.
- **Errores:** respuestas genéricas al cliente y detalle solo en el log del servidor.
- **Contenedores:** imágenes multi-stage, usuario no root, `HEALTHCHECK` y `.dockerignore` para no meter secretos en las imágenes.
- **Red:** solo Caddy publica puertos hacia fuera; base de datos, backend y frontend viven en una red interna de Docker.
- **Base de datos:** el backend se conecta a MariaDB con TLS 1.3 y certificado verificado, y el usuario de la aplicación tiene el TLS obligatorio (`REQUIRE SSL`): una conexión sin cifrar se rechaza ([evidencia](docs/evidencias/tls-mariadb-2026-11-20.md)).
- **Dependencias:** auditoría con Snyk, versiones de seguridad alineadas donde hace falta (restricciones de Gradle) y Dependabot para las actualizaciones.
- **Servidor:** script de bastionado del sistema Linux (SSH solo con clave en el puerto 22022 y cortafuegos que solo deja entrar SSH, HTTP y HTTPS, en IPv4 e IPv6) y SOC con alertas en [`seguridad/`](./seguridad).
- **Accesibilidad:** contrastes revisados para cumplir los mínimos de WCAG y elementos nativos (`<output>`, `<dialog>`, `<fieldset>`) en lugar de roles ARIA.
- **Divulgación responsable:** política de reporte de vulnerabilidades en [`SECURITY.md`](./SECURITY.md).

</details>

---

<!-- hoja-de-ruta -->
## Estado del proyecto

Versión publicada: **2.1.0** (29 de noviembre de 2026). Las tareas están ordenadas por prioridad dentro de cada versión; el detalle de cada versión está en el [CHANGELOG](CHANGELOG.md).

### Hecho en 2.0.0

| Bloque | Estado |
| :--- | :--- |
| Base legal y estructura del repositorio | Hecho |
| Backend, base de datos y API REST | Hecho |
| Rediseño de la interfaz (cliente, personal y administración) | Hecho |
| Auditorías locales (Snyk, SonarQube, Trivy) | Hecho |
| Endurecimiento del backend y pruebas de seguridad dinámicas | Hecho |
| Pipeline CI/CD del frontend y análisis en SonarCloud (Quality Gate superado) | Hecho |
| Dependabot, acciones de GitHub fijadas por SHA y revisión de secretos con gitleaks | Hecho |

### Hecho en 2.0.1

| Bloque | Estado |
| :--- | :--- |
| Tests del backend (servicios, JWT, autenticación y permisos por rol) y cobertura con JaCoCo en SonarCloud | Hecho |
| Modo oscuro con contraste revisado (WCAG AA) en las pantallas públicas y de administración | Hecho |
| Bloqueo de intentos repetidos en el login, caducidad del token a 4 horas y contraseña actual para cambiarla | Hecho |
| Accesibilidad: avisos a lectores de pantalla, errores de formulario asociados a su campo y movimiento reducido | Hecho |
| Limpieza de configuración: conector de MariaDB, healthcheck, `DB_USERNAME` unificado, actuator y Caddyfile | Hecho |
| Prueba de escalada de privilegios con evidencia en `docs/evidencias` | Hecho |
| Despliegue verificado desde un clon limpio con Docker Compose | Hecho |

### Hecho en 2.0.2

| Bloque | Estado |
| :--- | :--- |
| Dominio del Caddyfile y orígenes CORS como variables de entorno (`SITE_ADDRESS` y `CORS_ALLOWED_ORIGINS`) | Hecho |
| Alertas de dependencias analizadas: limitaciones de Angular 14 documentadas en `SECURITY.md` y Dependabot ajustado a esa versión | Hecho |
| Actualizaciones seguras aplicadas (Gradle 8.14, acciones de GitHub y dependencias menores del frontend) y bloqueo de dependencias del backend regenerado | Hecho |
| Los `.jar` compilados ya no se versionan y la documentación de Caddy refleja la configuración real | Hecho |

### Hecho en 2.0.3

| Bloque | Estado |
| :--- | :--- |
| Tema oscuro sobre el modo de color nativo de Bootstrap 5.3, sin pisar a Bootstrap con `!important` (tema claro verificado idéntico con capturas automáticas) | Hecho |
| Estilos: `transition: all` sustituido por las propiedades que se animan y clases de Bootstrap adaptables al tema | Hecho |
| SonarCloud: quality gate superado; cobertura medida en el backend | Hecho |
| Dependencias del build parcheadas sin migrar (overrides en la misma rama) | Hecho |

### Hecho en 2.1.0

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

### Hoja de ruta

**v2.2: la lógica del bar y el despliegue** (detalle en el [CHANGELOG](CHANGELOG.md), en «Sin publicar»)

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
| 19 | Despliegue en VPS con HTTPS, bastionado, copias de seguridad programadas y demo pública | En curso |
| — | Facturación conforme a VeriFactu | Antes de vender la caja y los tickets |

**Cuando haya servidor**

| Prioridad | Tarea | Objetivo |
| :-: | :--- | :--- |
| 20 | SOC en producción | Monitorización real |
| 21 | Stripe real | Último paso, tras validar todo en pruebas |

**Más adelante**

| Versión o momento | Tarea |
| :--- | :--- |
| Con demo en producción | RGPD, cliente piloto y precio |
| Aparcado | Analítica adicional |

---

## Arranque en local

Requisitos: Docker y Docker Compose.

```bash
git clone https://github.com/juanparejog/BarHub2.0.git
cd BarHub2.0/infra/docker
cp .env.example .env
docker compose up -d --build
```

Los secretos nunca se versionan: el `docker-compose.yml` los lee del `.env`. Todas las variables necesarias están descritas en [`.env.example`](./infra/docker/.env.example) y el despliegue se explica con más detalle en [`docs/infraestructura.md`](./docs/infraestructura.md).

En local la aplicación se sirve en `http://localhost`. Para cargar datos de demostración (19 productos con sus traducciones y alérgenos, 10 mesas y un administrador), pon `APP_SEED_DEMO=true` y una contraseña en `APP_SEED_ADMIN_PASSWORD` dentro del `.env`. Un cliente se obtiene registrándose en la propia aplicación y abriendo el enlace del correo de confirmación, que en local llega a **Mailpit** (`http://localhost:8025`, solo desde el propio equipo): captura todos los correos y no entrega ninguno. Un empleado se crea desde Administración, Gestionar Usuarios.

El administrador y los empleados configuran la verificación en dos pasos en su primer inicio de sesión, con una app de autenticación en el móvil (Google Authenticator, Microsoft Authenticator, Aegis...). Si un empleado pierde el móvil y también los códigos de recuperación, el administrador se la quita en *Gestionar Usuarios* (botón «Restablecer verificación en dos pasos») y la vuelve a configurar en su siguiente login. Si es el propio administrador quien la pierde, se le quita desde la base de datos (cambia `admin` por su usuario):

```sql
DELETE FROM codigos_recuperacion WHERE id_user = (SELECT id FROM users WHERE username = 'admin');
DELETE FROM segundo_factor WHERE id_user = (SELECT id FROM users WHERE username = 'admin');
```

El secreto de cada usuario se cifra con `APP_TOTP_CLAVE` (o, si no se define, con una clave derivada de `JWT_SECRET`). Si esa clave cambia, los códigos dejan de valer y hay que quitarla igual a quien la tuviera activada.

---

## Estructura del repositorio

```text
BarHub2.0/
├── .github/
│   ├── workflows/       Pipeline CI/CD
│   ├── dependabot.yml   Actualización automática de dependencias
│   └── CODEOWNERS       Revisión de pipeline, infra y bastionado
├── backend/             API REST (Spring Boot)
├── frontend/            Aplicación web (Angular)
├── e2e/                 Tests de extremo a extremo (Playwright)
├── infra/
│   ├── caddy/           Caddyfile (proxy inverso y HTTPS)
│   ├── docker/          docker-compose.yml y .env.example
│   └── mysql/           MariaDB suelta para desarrollar el backend
├── seguridad/           Bastionado del servidor Linux y SOC (detección y alertas)
├── docs/                Documentación técnica, auditorías y evidencias de pruebas
├── CHANGELOG.md
├── LICENSE.md
├── NOTICE.md
├── SECURITY.md
└── README.md
```

---

## Documentación

| Documento | Contenido |
| :--- | :--- |
| [`docs/`](./docs) | Mapa de toda la documentación: guías de uso por rol, backend, frontend, base de datos, infraestructura, seguridad, auditorías y evidencias |
| [`infra/`](./infra) | Ficheros de Docker Compose y Caddy; la guía de despliegue está en [`docs/infraestructura.md`](./docs/infraestructura.md) |
| [`seguridad/`](./seguridad) | Bastionado del servidor y SOC |
| [`.env.example`](./infra/docker/.env.example) | Variables de entorno necesarias, sin secretos |
| [`SECURITY.md`](./SECURITY.md) | Cómo reportar una vulnerabilidad |
| [`CHANGELOG.md`](./CHANGELOG.md) | Historial de cambios por versión |
| [`LICENSE`](./LICENSE.md) | Términos de la licencia propietaria |
| [`NOTICE`](./NOTICE.md) | Aviso legal y reserva de derechos |

---

<div align="center">

**Juan Parejo García**
Desarrollo web full-stack y ciberseguridad

[![GitHub](https://img.shields.io/badge/GitHub-juanparejog-181717?style=flat-square&logo=github)](https://github.com/juanparejog)

<sub>© Juan Parejo García. Todos los derechos reservados.</sub>

</div>
