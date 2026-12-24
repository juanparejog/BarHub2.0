<div align="center">

<img src="docs/img/logo.png" alt="BarHub 2.0" width="320">

# BarHub 2.0

### Carta digital por QR y gestión operativa para bares y restaurantes

El cliente pide desde el móvil sin instalar nada; el personal lleva la sala, las comandas, la caja y el almacén en tiempo real; y el bar lo ajusta todo desde su panel, sin tocar código.

**[Ver la demo en barhub2.duckdns.org](https://barhub2.duckdns.org)**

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
![Versión](https://img.shields.io/badge/Versión-2.3.0-0A2342?style=flat-square)
[![Demo](https://img.shields.io/badge/Demo-barhub2.duckdns.org-2E7D32?style=flat-square)](https://barhub2.duckdns.org)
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

BarHub 2.0 es una aplicación web para bares y restaurantes. El cliente escanea el QR de su mesa (o entra en la web del bar), mira la carta en su idioma, pide en mesa, para recoger o a domicilio y paga en efectivo o con tarjeta. El pedido llega al momento a la pantalla de comandas, el camarero ve la sala en un plano con el estado de cada mesa y cobra la cuenta, y la gerencia controla la caja, el stock, los proveedores y las estadísticas. Cada bar pone su nombre, sus colores, sus fotos, su horario y las funciones que quiere usar desde los ajustes del panel.

Es la segunda versión de mi TFC. Además de rehacer la interfaz y añadir la lógica de un bar de verdad, he trabajado el ciclo de vida seguro del software: auditorías de dependencias, de código y de contenedores, pruebas de seguridad propias, integración continua, un SOC que avisa de los ataques y el bastionado del servidor.

> [!NOTE]
> **Estado:** la 2.3.0 es la versión para vender: varios bares en el mismo servidor, cobro real con Stripe, facturas VERI\*FACTU enviadas a Hacienda y correo de verdad. La 2.2.0 sigue en producción en un VPS con HTTPS, bastionado, copias diarias y el SOC avisando por Telegram. La demo pública, con el bar de ejemplo, está en **[barhub2.duckdns.org](https://barhub2.duckdns.org)**. Detalle en [Estado del proyecto](#estado-del-proyecto) y en la [hoja de ruta](docs/hoja-de-ruta.md).

---

## Funcionalidades

Cada perfil tiene su guía de uso con capturas en [`docs/`](docs/README.md).

<table>
<tr>
<td width="33%" valign="top">

#### Cliente · [guía](docs/producto/cliente.md)

- Carta por QR: la mesa sale del código, que lleva un token que el servidor comprueba
- Buscador, categorías, los 14 alérgenos con filtro, y ficha de cada producto para quitar ingredientes y dejar una nota
- Lo agotado sale en gris y no se puede pedir
- En mesa, para recoger o a domicilio, con la hora estimada y las condiciones del bar (pedido mínimo, zona de reparto)
- Pago en efectivo o con tarjeta (Stripe: de pruebas de serie, real con las claves del bar, aviso firmado y condiciones de venta); en mesa, a la cuenta y al final
- Facturas simplificadas VERI*FACTU al cobrar, con rectificativas, anulaciones, cadena de huellas, el QR de la AEAT y el envío automático a Hacienda (con reintentos, subsanación y declaración responsable)
- Seguimiento en tiempo real, también sin cuenta, y cancelación en los primeros minutos
- Cuenta opcional con verificación en dos pasos, sesiones, descarga de datos y baja
- Español, portugués e inglés

</td>
<td width="33%" valign="top">

#### Personal · [guía](docs/producto/empleado.md)

- Sala en lista o en plano por zonas, con el color de cada mesa, sus reservas y su tiempo
- Cuenta de cada mesa: cobro total o por comensal, en efectivo o con datáfono, partes iguales, cambiar de mesa y cerrar
- Comandas en tiempo real, con aviso sonoro, impresión en ticket de 80 mm y cancelación con motivo
- «Pedidos ahora»: pausar cada forma de pedir y sumar minutos cuando hay jaleo
- Cobros en efectivo y caja con arqueo e historial
- Stock de productos, ingredientes agotados y lista de la compra por WhatsApp o correo
- Turno con «Terminar turno» y verificación en dos pasos, obligatoria de serie

</td>
<td width="33%" valign="top">

#### Administración · [guía](docs/producto/admin.md)

- Ajustes del local: datos, textos en tres idiomas, redes, colores, logo y fotos
- Funciones que el bar enciende o apaga (cocina, caja, cuentas, stock, ingredientes, mapa de mesas…), comprobadas también en el servidor
- Horario de pedidos, tiempo estimado y zona de reparto
- Editor del plano del local por zonas
- Productos con alérgenos, ingredientes y traducciones; pedidos, usuarios y mesas
- Métricas, registro de jornada y auditoría de quién hizo qué
- Acciones críticas con confirmación de identidad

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

| Capa | Tecnologías |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 4.2, Spring Security 7, JWT (jjwt 0.13), Gradle |
| **Frontend** | Angular 22 (build con esbuild), TypeScript 6, Bootstrap 5.3, Bootstrap Icons |
| **Base de datos** | MariaDB, con TLS |
| **Tests** | JUnit y Mockito (backend), Vitest (frontend), Playwright (E2E) |
| **Infraestructura** | Docker (multi-stage), Docker Compose, Caddy, DuckDNS, Uptime Kuma, Mailpit (correo en local), copias con systemd |
| **SOC** | Grafana Alloy, Loki, Alertmanager y Grafana |
| **Calidad y seguridad** | SonarQube / SonarCloud, Snyk, Trivy, GitHub Actions, Dependabot |

El detalle está en [backend](docs/backend.md), [frontend](docs/frontend.md), [base de datos](docs/base-de-datos.md) e [infraestructura](docs/infraestructura.md).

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

### Autenticación y sesiones

- Contraseñas con hash en la base de datos. Sesión con token de acceso JWT de 15 minutos y token de renovación rotatorio en una cookie `HttpOnly` y `SameSite=Strict`, con detección de reutilización. La sesión vive en el servidor: cerrar sesión la revoca al momento, y cada rol tiene su límite de inactividad y de duración (administrador 15 min / 8 h, empleado 30 min / 10 h, cliente 1 h / 12 h).
- Bloqueo temporal del inicio de sesión, por usuario y por IP: 5 intentos fallidos seguidos de un mismo usuario bloquean esa cuenta 15 minutos, y 20 fallos desde una misma IP (aunque sean contra cuentas distintas) bloquean esa IP 15 minutos. Responde 429 con `Retry-After`. También cuentan los usuarios que no existen, para no revelar cuáles existen.
- Verificación en dos pasos con una app de autenticación (TOTP, RFC 6238), obligatoria de serie para el administrador y los empleados (el local puede dejarla opcional en sus ajustes): la configuran en su primer inicio de sesión escaneando un código QR y no reciben ningún token hasta escribir el código del móvil. Un código no se acepta dos veces, los códigos incorrectos cuentan para el bloqueo del login y hay 10 códigos de recuperación de un solo uso para entrar sin el móvil. El secreto se guarda cifrado con AES-256-GCM y de los códigos de recuperación solo su HMAC.
- Acciones críticas con confirmación («modo sudo»): dar de alta, editar o borrar usuarios y restablecer la verificación de un empleado exigen que el administrador haya demostrado quién es en los últimos 5 minutos (al iniciar sesión o escribiendo de nuevo el código de su app). Se comprueba en el servidor, con la sesión, así que un token robado no basta. Si ha pasado más tiempo, la aplicación pide el código en una ventana y repite la acción sola.
- Para cambiar la propia contraseña hay que indicar la actual.

**Limitaciones conocidas** (decisiones asumidas en esta versión):

- El contador de intentos vive en la memoria del backend: se reinicia al reiniciar el servicio y no se comparte entre varias instancias. Con una sola instancia es suficiente; para escalar habría que moverlo a Redis o a la base de datos.
- El bloqueo por usuario permite que alguien bloquee a propósito la cuenta de otra persona durante 15 minutos (desde cualquier IP). Es el precio de frenar a quien prueba claves contra una cuenta desde muchas IP; el bloqueo por IP cubre el caso contrario.
- La primera configuración de la verificación en dos pasos la hace quien conoce la contraseña: el administrador y cada empleado tienen que activarla en cuanto tengan su cuenta. Una vez activa, cambiarla exige que el administrador la restablezca (ver *Arranque en local*).
- Los login a medias (contraseña correcta, falta el código) se guardan en memoria durante 5 minutos: si el backend se reinicia, hay que volver a escribir la contraseña.

### Pruebas de seguridad dinámicas

Además de las auditorías estáticas, he probado el backend en ejecución con un script propio. En la pasada final de la 2.2, contra producción (`https://barhub2.duckdns.org`, a través de Caddy y con HTTPS): **{{OK_SEGURIDAD}} comprobaciones y 0 fallos** en {{SECCIONES_SEGURIDAD}} secciones ([informe](docs/evidencias/{{INFORME_SEGURIDAD}}.md)). Antes, en local: 154 el 6 de diciembre ([informe](docs/evidencias/seguridad-2026-12-06.md)) y 138 en el cierre de la 2.1 ([informe](docs/evidencias/seguridad-2026-11-28.md)). La pasada final de todas las pruebas automáticas y de la puesta en producción está en [`docs/evidencias/cierre-2.2-2026-12-14.md`](docs/evidencias/cierre-2.2-2026-12-14.md).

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
| QR de las mesas | El token no sale en el JSON público, el enlace del QR es solo del personal y un pedido en mesa sin token válido se rechaza | Verificado |
| Lógica del bar (2.2) | Cuentas de las mesas, stock, ingredientes, proveedores, pausa y horario de los pedidos y plano del local: cada acción solo con el rol que le toca, con la función del local encendida y con los datos comprobados en el servidor | {{VERIFICADO}} |
| HTTPS en producción | Certificado válido y `Strict-Transport-Security` servida de verdad (en local solo era informativa) | {{VERIFICADO}} |

### SOC: detección y alertas

Los logs de Caddy y del backend pasan por un SOC propio ([`seguridad/soc/`](./seguridad/soc)): Grafana Alloy los recoge, Loki los guarda 30 días y vigila 10 reglas de alerta, Alertmanager avisa por correo (o Telegram) y Grafana los muestra en un panel. Todo con Docker Compose (perfil `soc`) y sin abrir puertos hacia fuera.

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

El pipeline compila el frontend, ejecuta sus tests (Vitest) y los del backend (JUnit), con cobertura de los dos, y lo analiza todo en SonarCloud. En paralelo levanta la aplicación completa con Docker Compose y la recorre con Playwright: registro, pedido con ticket en PDF, comandas, caja, panel de administración y los recorridos de la 2.2 (cuentas de las mesas, cancelaciones, stock, ingredientes, proveedores, pausa de pedidos y plano), en 24 especificaciones ([`e2e/`](./e2e)). El job `soc` prueba la configuración del SOC y sus reglas en un Loki real. La imagen solo se publica en Docker Hub si pasa todo.

<details>
<summary><b>Prácticas de seguridad aplicadas</b></summary>

<br>

- **Secretos fuera del repositorio:** las credenciales van en un `.env` ignorado por git, el `docker-compose.yml` solo las referencia y el repo incluye un [`.env.example`](./infra/docker/.env.example) sin valores reales. En cada push, gitleaks revisa todo el historial.
- **Autenticación y autorización:** JWT, control de acceso por roles en el backend con regla por defecto de denegar, comprobación de propiedad en los datos de usuario (mismo `404` exista o no el recurso) y guardas de ruta en el frontend.
- **Datos del cliente no fiables:** el precio, el estado y el usuario de un pedido los calcula el servidor; el cliente no puede fijarlos. El stock, el horario y la pausa de los pedidos, el mínimo y la zona a domicilio y las funciones del local también se comprueban en el servidor.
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

## Estado del proyecto

| Versión | Estado |
| :--- | :--- |
| **2.1.0** | Publicada el 29 de noviembre de 2026: migración a Spring Boot 4.2 y Angular 22, alérgenos, QR, tres idiomas, tiempo real, pago con tarjeta en pruebas, seguridad de las cuentas, auditoría y SOC en local |
| **2.2.0** | Publicada el 14 de diciembre de 2026: ajustes y funciones del local, cuenta de cada mesa, pedidos cancelables y seguimiento sin cuenta, stock, ingredientes y proveedores, ajustes de pedidos, mapa de mesas, copias de seguridad y despliegue en producción con [demo pública](https://barhub2.duckdns.org) |
| **2.3.0** | Publicada el 15 de diciembre de 2026: varios bares en el mismo servidor, pago con tarjeta real con Stripe, facturas VERI\*FACTU con su envío a la AEAT y la declaración responsable, correo SMTP real y búsqueda de secretos en el CI |
| **Siguiente paso** | Llevar la 2.3.0 al servidor, probar el envío a la AEAT en preproducción, revisar con un asesor las condiciones de venta y la declaración responsable, RGPD y primer bar piloto |

La tabla completa de cada versión y lo que viene después están en la [hoja de ruta](docs/hoja-de-ruta.md); cada cambio, en el [CHANGELOG](CHANGELOG.md).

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

En local la aplicación se sirve en `http://localhost`. Para cargar el bar de demostración (19 productos con sus traducciones, alérgenos e ingredientes, 10 mesas con su plano, 3 proveedores de ejemplo y un administrador), pon `APP_SEED_DEMO=true` y una contraseña de al menos 8 caracteres en `APP_SEED_ADMIN_PASSWORD` dentro del `.env`. El stock, los ingredientes y proveedores y el mapa de mesas empiezan apagados, como en un bar nuevo: se encienden en *Admin → Ajustes del local → Funciones*. Un cliente se obtiene registrándose en la propia aplicación y abriendo el enlace del correo de confirmación, que en local llega a **Mailpit** (`http://localhost:8025`, solo desde el propio equipo): captura todos los correos y no entrega ninguno. Un empleado se crea desde Administración, Gestionar Usuarios. Paso a paso, con cómo probar el QR de una mesa en local, en [primeros pasos](docs/primeros-pasos.md).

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
├── e2e/                 Tests de extremo a extremo y comparación visual (Playwright)
├── infra/
│   ├── caddy/           Caddyfile (proxy inverso y HTTPS)
│   ├── copias/          Copias de seguridad y su temporizador de systemd
│   ├── docker/          docker-compose.yml y .env.example
│   └── mysql/           MariaDB suelta para desarrollar el backend
├── seguridad/           Bastionado del servidor Linux y SOC (detección y alertas)
├── docs/                Documentación técnica y de uso, auditorías y evidencias de pruebas
├── CHANGELOG.md
├── LICENSE.md
├── NOTICE.md
├── SECURITY.md
└── README.md
```

---

## Documentación

El mapa completo, con lo que cubre cada documento, está en [`docs/README.md`](docs/README.md).

| Documento | Contenido |
| :--- | :--- |
| [Primeros pasos](docs/primeros-pasos.md) | Instalación en local, datos de demostración y primer acceso de cada rol |
| Guías de uso: [cliente](docs/producto/cliente.md), [empleado](docs/producto/empleado.md), [administrador](docs/producto/admin.md) | Funcionamiento de la aplicación para cada perfil, con capturas |
| [Backend](docs/backend.md), [frontend](docs/frontend.md), [base de datos](docs/base-de-datos.md) | Arquitectura, API REST, pantallas y modelo de datos |
| [Infraestructura](docs/infraestructura.md), [varios bares](infra/bares/README.md), [pagos con tarjeta](docs/pagos-stripe.md), [facturas](docs/facturas-verifactu.md), [correo](docs/correo.md), [copias de seguridad](infra/copias/README.md), [bastionado](seguridad/hardening/README.md) | Despliegue, operación y endurecimiento del servidor |
| [Seguridad](docs/seguridad.md), [SOC](seguridad/soc/README.md), [auditorías](docs/auditorias.md), [pruebas E2E](e2e/README.md) | Modelo de amenazas, detección, análisis y pruebas |
| [Hoja de ruta](docs/hoja-de-ruta.md), [CHANGELOG](CHANGELOG.md) | Estado de cada versión e historial de cambios |
| [`.env.example`](infra/docker/.env.example) | Variables de entorno necesarias, sin secretos |
| [`SECURITY.md`](SECURITY.md) | Cómo reportar una vulnerabilidad |
| [`LICENSE`](LICENSE.md), [`NOTICE`](NOTICE.md) | Licencia propietaria y aviso legal |

---

<div align="center">

**Juan Parejo García**
Desarrollo web full-stack y ciberseguridad

[![GitHub](https://img.shields.io/badge/GitHub-juanparejog-181717?style=flat-square&logo=github)](https://github.com/juanparejog)

<sub>© Juan Parejo García. Todos los derechos reservados.</sub>

</div>
