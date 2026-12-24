# Primeros pasos

Cómo levantar BarHub en tu propio equipo, cargar el bar de demostración y entrar por primera vez con cada rol. Para instalarlo en un servidor, con dominio y HTTPS, sigue después con la [guía de infraestructura](infraestructura.md).

## Índice

1. [Requisitos](#1-requisitos)
2. [Levantar la aplicación](#2-levantar-la-aplicación)
3. [El bar de demostración](#3-el-bar-de-demostración)
4. [Entrar por primera vez](#4-entrar-por-primera-vez)
5. [Probar un pedido en mesa con el QR](#5-probar-un-pedido-en-mesa-con-el-qr)
6. [Si se pierde la verificación en dos pasos](#6-si-se-pierde-la-verificación-en-dos-pasos)
7. [Parar, actualizar y empezar de cero](#7-parar-actualizar-y-empezar-de-cero)
8. [Desarrollar fuera de Docker](#8-desarrollar-fuera-de-docker)

---

## 1. Requisitos

- Docker y Docker Compose.
- Una app de autenticación en el móvil (Google Authenticator, Microsoft Authenticator, Aegis…): el administrador y los empleados entran con verificación en dos pasos (de serie es obligatoria).

## 2. Levantar la aplicación

```bash
git clone https://github.com/juanparejog/BarHub2.0.git
cd BarHub2.0/infra/docker
cp .env.example .env
nano .env
docker compose up -d --build
```

En el `.env` pon al menos contraseñas propias para la base de datos (`DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`) y un `JWT_SECRET` largo (`openssl rand -base64 32`). Los secretos nunca se versionan: el `docker-compose.yml` los lee del `.env`, que está en `.gitignore`. Cada variable está descrita en [`.env.example`](../infra/docker/.env.example) y en la [guía de infraestructura](infraestructura.md#6-repositorio-y-variables-de-entorno).

Cuando `docker compose ps` enseñe los contenedores en marcha:

| Dirección | Qué es |
| :--- | :--- |
| `http://localhost` | BarHub (la web y la API, en `/api`) |
| `http://localhost:8025` | Mailpit: recoge todos los correos de la aplicación y no entrega ninguno. Solo desde el propio equipo |
| `http://localhost:3001` | Uptime Kuma, la monitorización de disponibilidad. Solo desde el propio equipo |

## 3. El bar de demostración

Para ver la aplicación con datos sin preparar nada, pon en el `.env`:

```env
APP_SEED_DEMO=true
APP_SEED_ADMIN_USERNAME=admin
APP_SEED_ADMIN_PASSWORD=una-contraseña-de-8-o-más-caracteres
```

Con la base de datos vacía, el primer arranque carga «Bar La Avenida»:

- **19 productos** con sus traducciones al portugués y al inglés, sus alérgenos y sus ingredientes (la tortilla lleva patata, huevo y cebolla, que se puede quitar).
- **10 mesas** colocadas en un plano con dos zonas, Sala y Terraza.
- **3 proveedores** de ejemplo (bebidas, fruta y verdura, y mercado), con correos de `example.com` y sin teléfono, y algunas bebidas con unidades y mínimo, para que la lista de la compra tenga algo que enseñar.
- El **administrador** con la contraseña de `APP_SEED_ADMIN_PASSWORD`, si no existe ninguno. Con una contraseña de menos de 8 caracteres no se crea.

Las funciones que el bar enciende en sus ajustes (**Stock de productos**, **Ingredientes y proveedores** y **Mapa de mesas**) empiezan apagadas, como en un bar nuevo. Para verlas, entra como administrador y enciéndelas en *Admin → Ajustes del local → Funciones* ([guía del administrador](producto/admin.md#4-funciones-del-local)). En arranques posteriores la demo no duplica nada ni pisa lo que hayas cambiado.

## 4. Entrar por primera vez

| Rol | Cómo se consigue | Primera entrada |
| :--- | :--- | :--- |
| **Administrador** | El de la demo (`admin`) o, sin demo, el que crees en la base de datos | Configura la verificación en dos pasos: escanea el QR con la app, escribe el código y guarda los 10 códigos de recuperación ([guía del empleado](producto/empleado.md#11-verificación-en-dos-pasos)) |
| **Empleado** | El administrador lo da de alta en *Admin → Panel de Gestión → Gestionar Usuarios → Crear Nuevo*, con el rol `EMPLEADO` | Igual que el administrador: configura su verificación en dos pasos |
| **Cliente** | Se registra en la propia web (*Registrarse*) y abre el enlace de confirmación que llega a Mailpit | Entra con su usuario y contraseña; la verificación en dos pasos es opcional |

Sin registrarse también se puede pedir: el seguimiento del pedido queda guardado en ese navegador ([guía del cliente](producto/cliente.md#6-seguimiento-y-cancelación)).

## 5. Probar un pedido en mesa con el QR

El QR de cada mesa lleva la dirección de la web en la que se dibuja y un token propio de la mesa. En local esa dirección es `http://localhost`, que el móvil no alcanza, así que para probarlo desde el mismo ordenador:

1. Entra como empleado o administrador, abre **Estado mesas** y pulsa **Ver QR de Mesa** (en la lista) o **Ver el QR** (en el plano).
2. Debajo del código sale el enlace completo (`http://localhost/carta?mesa=…&t=…`). Ábrelo en una ventana privada: es lo que vería el cliente al escanearlo.

En un servidor con dominio, el mismo QR ya funciona desde cualquier móvil.

## 6. Si se pierde la verificación en dos pasos

- **Un empleado** que pierde el móvil y los códigos de recuperación: el administrador se la quita en *Gestionar Usuarios* (botón «Restablecer verificación en dos pasos») y la vuelve a configurar en su siguiente entrada.
- **El propio administrador**: se le quita desde la base de datos (cambia `admin` por su usuario) y la configura de nuevo al entrar.

```sql
DELETE FROM codigos_recuperacion WHERE id_user = (SELECT id FROM users WHERE username = 'admin');
DELETE FROM segundo_factor WHERE id_user = (SELECT id FROM users WHERE username = 'admin');
```

El secreto de cada usuario se cifra con `APP_TOTP_CLAVE` (o, si no se define, con una clave que sale de `JWT_SECRET`). Si esa clave cambia, los códigos dejan de valer y hay que quitársela igual a quien la tuviera activada.

## 7. Parar, actualizar y empezar de cero

```bash
cd infra/docker
docker compose down              # parar (los datos se quedan en los volúmenes)
git pull && docker compose up -d --build   # actualizar
docker compose down -v           # parar y BORRAR la base de datos y las imágenes subidas
```

Con `down -v` y `APP_SEED_DEMO=true`, el siguiente arranque vuelve a cargar la demo desde cero.

## 8. Desarrollar fuera de Docker

Para trabajar en una sola pieza sin levantar todo:

- **Backend:** [`backend/README.md`](../backend/README.md) (Gradle, tests y una MariaDB suelta con `infra/mysql`).
- **Frontend:** [`frontend/README.md`](../frontend/README.md) (`npm start` en `http://localhost:4200`).
- **Tests E2E:** [su documentación](../e2e/README.md), contra la aplicación levantada con Docker Compose.
