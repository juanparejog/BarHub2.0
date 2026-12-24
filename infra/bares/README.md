# Varios bares en el mismo servidor

Cada bar tiene **su propia copia de BarHub**: su base de datos, sus imágenes subidas, sus claves de Stripe y sus contenedores (`barhub-perrisabor-mysql`, `barhub-perrisabor-backend`…). No comparten nada salvo el servidor y un **Caddy común** que tiene el 80 y el 443, saca el certificado de cada dominio y pasa cada petición al Caddy de su bar. Si un bar se cae o se restaura una copia, los demás ni se enteran.

```mermaid
flowchart LR
    C1["Clientes de perrisabor.es"] -- "HTTPS" --> PROXY
    C2["Clientes de barhub2.duckdns.org"] -- "HTTPS" --> PROXY
    PROXY["barhub-proxy<br/>Caddy común: 80/443 y certificados"]
    subgraph RED["red barhub-proxy"]
        PROXY --> CA1["barhub-perrisabor-caddy"]
        PROXY --> CA0["barhub-caddy (principal)"]
    end
    CA1 --> FE1["frontend"]
    CA1 -- "/api" --> BE1["backend"] --> DB1[("MariaDB")]
    CA0 --> FE0["frontend"]
    CA0 -- "/api" --> BE0["backend"] --> DB0[("MariaDB")]
```

| Pieza | Dónde | Qué hace |
| :--- | :--- | :--- |
| `bar.sh` | `infra/bares/` | Da de alta los bares, los lista, los actualiza y los da de baja |
| `NOMBRE.env` | `infra/bares/` (no se sube al repositorio) | El `.env` de cada bar, con sus contraseñas. Lo escribe `bar.sh alta` |
| `docker-compose.varios.yml` | `infra/docker/` | Se añade al `docker-compose.yml` de cada bar: su Caddy deja el 80/443, entra en la red `barhub-proxy` y se cree la IP del cliente que le pasa el Caddy común |
| Caddy común | `infra/proxy/` | `barhub-proxy`, con un sitio por bar en `sitios/NOMBRE.caddy` (los escribe `bar.sh` a partir de cada `.env`) |
| Bar principal | `infra/docker/.env` | El de siempre, con los contenedores `barhub-*`, DuckDNS, Uptime Kuma y el SOC |

Lo multi-inquilino (todos los bares en una sola base de datos) queda descartado mientras sean pocos bares: con una copia por bar, un fallo o una fuga en uno no alcanza a los demás, y cada bar se puede mover a otro servidor con sus copias.

## Órdenes

| Orden | Qué hace |
| :--- | :--- |
| `bar.sh adoptar-principal` | Una sola vez: pasa el bar de `infra/docker/.env` detrás del Caddy común. Añade `COMPOSE_FILE` y `COMPOSE_PROFILES` a su `.env` (copia el de antes en `.env.antes-de-varios`), su Caddy suelta el 80/443 y arranca `barhub-proxy`. Se puede repetir si algo falla a medias |
| `bar.sh alta NOMBRE DOMINIO CORREO` | Crea `infra/bares/NOMBRE.env` con contraseñas nuevas, arranca el bar, crea su administrador (`admin`, con ese correo y una contraseña al azar que enseña una sola vez y borra del `.env`) y publica el dominio. El bar empieza vacío: sin carta, sin mesas y con las funciones de serie |
| `bar.sh alta NOMBRE DOMINIO CORREO --demo` | Igual, pero con los datos de demostración (carta, mesas con su plano y proveedores). Para enseñar BarHub a un bar con su propio dominio |
| `bar.sh alta NOMBRE DOMINIO CORREO --piloto ["Nombre del bar"]` | Un bar de verdad, vacío, para probar BarHub sin cobrar ni facturar con él ([bar en piloto](#bar-en-piloto)) |
| `bar.sh lista` | Cada bar con su dominio, sus contenedores en marcha y la memoria de su backend, y la memoria libre del servidor |
| `bar.sh NOMBRE ORDEN…` | `docker compose` de ese bar: `ps`, `logs -f backend`, `restart backend`, `up -d`… El principal se llama `principal` |
| `bar.sh actualizar` | Después de un `git pull`: construye las imágenes `barhub-backend` y `barhub-frontend` una sola vez y vuelve a arrancar todos los bares con ellas |
| `bar.sh proxy` | Vuelve a escribir los sitios del Caddy común a partir de los `.env` y lo recarga (o lo arranca). Después de cambiar el `SITE_ADDRESS` de un bar |
| `bar.sh baja NOMBRE` | Para el bar y quita su dominio. Sus datos se quedan en sus volúmenes y su `.env` pasa a `NOMBRE.env.baja`, por si vuelve |

El nombre del bar va en minúsculas, sin espacios ni guiones (`perrisabor`, `cafecentral`). `principal` y `proxy` están reservados.

## Dar de alta un bar

1. El dominio del bar (`perrisabor.es` o un subdominio tuyo, `perrisabor.barhub.es`) tiene que apuntar con un registro `A` a la IP del servidor **antes** del alta, para que Caddy pueda sacar el certificado.
2. En el servidor, la primera vez, `infra/bares/bar.sh adoptar-principal`.
3. `infra/bares/bar.sh alta perrisabor perrisabor.es gerencia@perrisabor.es`. Tarda un par de minutos la primera vez; al final enseña la contraseña del administrador. Apúntala en el gestor de contraseñas: no se guarda en ningún sitio.
4. Abre `https://perrisabor.es`, entra con `admin` y esa contraseña y configura la verificación en dos pasos, que de serie es obligatoria para el personal.
5. Edita `infra/bares/perrisabor.env` con `nano` para las claves de Stripe del bar, su SMTP y la clave de su certificado electrónico (el `.p12` va en `infra/docker/certificados/barhub-perrisabor/certificado.p12`, ver [facturas VERI\*FACTU](../../docs/facturas-verifactu.md#41-qué-hace-falta)), y `infra/bares/bar.sh perrisabor up -d` para que las coja. Los datos del fabricante de BarHub ya los copia `alta` del principal.
6. Copias diarias del bar: `sudo systemctl enable --now barhub-copias@perrisabor.timer` (ver [`infra/copias/README.md`](../copias/README.md#varios-bares)).
7. En Uptime Kuma (el del principal), un monitor HTTPS para `https://perrisabor.es/api/pedidos/disponibilidad`.

## Bar en piloto

Para un bar que quiere probar BarHub antes de contratarlo, sin tocar nada de cobros con tarjeta ni de facturación:

```bash
infra/bares/bar.sh alta perrisabor barhub-perrisabor.duckdns.org gerencia@ejemplo.com --piloto "Perrisabor"
```

El nombre entre comillas es el que sale en la web (sin él, el del bar con mayúscula). El bar empieza así:

| Qué | Cómo empieza | Dónde se cambia después |
| :--- | :--- | :--- |
| Pago con tarjeta | No hay: sin claves de Stripe, solo se paga en efectivo | Claves en `infra/bares/perrisabor.env` ([pagos con Stripe](../../docs/pagos-stripe.md)) |
| Caja de BarHub | Apagada: el bar cobra y da el ticket con su TPV, y BarHub lleva los pedidos, las mesas y las comandas | Ajustes del local → Funciones |
| Facturas VERI\*FACTU | Apagadas (necesitan la caja) | Ajustes del local → Funciones ([facturas](../../docs/facturas-verifactu.md)) |
| Cuentas de cliente | Apagadas: se pide sin registrarse, así que no hace falta el correo real | Ajustes del local → Funciones ([correo](../../docs/correo.md)) |
| Carrusel de fotos | Apagado, hasta que subas las suyas | Ajustes del local → Funciones e Imágenes |
| Verificación en dos pasos | Opcional para el personal | Ajustes del local → Acceso del personal |

Solo cuenta en el primer arranque: después mandan los ajustes del local, y volver a arrancar o actualizar no los toca. Antes de enseñárselo a nadie, en **Ajustes del local** pon la dirección, el horario, el correo o el teléfono, el titular y el NIF (salen en el aviso legal y en la política de privacidad, donde el responsable de los datos es el bar) las fotos y las formas de pedir que use, y carga la carta y las mesas. Activa también sus copias diarias (paso 6).

Cuando el bar pase a cliente no se empieza de cero: se encienden la caja y las facturas en los ajustes, se ponen las claves de Stripe y se quitan `APP_PILOTO` y `APP_PILOTO_NOMBRE` del `.env`.

## Borrar un bar del todo

`bar.sh baja` guarda los datos por si el bar vuelve. Cuando hay que borrarlos (al acabar un piloto o el contrato), después de la baja y **sin vuelta atrás**. Mira antes la lista de volúmenes: tienen que ser solo los de ese bar.

```bash
cd ~/BarHub2.0
infra/bares/bar.sh baja perrisabor
sudo systemctl disable --now barhub-copias@perrisabor.timer
docker volume ls -q --filter name=^barhub-perrisabor_
```

```bash
cd ~/BarHub2.0
docker volume ls -q --filter name=^barhub-perrisabor_ | xargs -r docker volume rm
sudo rm -rf /var/backups/barhub-perrisabor
rm -f infra/bares/perrisabor.env.baja
sudo rm -rf infra/docker/certificados/barhub-perrisabor
```

Quedan las copias que estén fuera de esas carpetas: la subcarpeta `perrisabor` de `COPIAS_REMOTO`, los duplicados en el servidor o en tu ordenador y las copias del VPS que haga el proveedor, que caducan solas. En el registro del Caddy común siguen las últimas visitas de todos los bares hasta que rota (5 ficheros de 10 MB).

## Memoria

Cada bar nuevo lleva `BACKEND_MEMORIA=768m` (Java usa el 75 % para el heap, unos 576 MB). En reposo, un bar ocupa unos 450 MB: 310 MB el backend, 105 MB MariaDB y lo demás Caddy, el frontend y Mailpit. En el VPS de 4 GB, con el principal (`BACKEND_MEMORIA=1024m`), el SOC y Uptime Kuma, caben dos o tres bares más; `bar.sh lista` enseña lo que queda. Antes de pasar de ahí, más memoria en el VPS o un segundo servidor.

## Lo que comparten y lo que no

- **Imágenes de Docker**: una para todos (`barhub-backend:local` y `barhub-frontend:local`). `bar.sh actualizar` las rehace y actualiza todos los bares a la vez.
- **SOC y Uptime Kuma**: solo en el principal. El SOC lee el log del Caddy del principal; el resto de bares tiene su propio log en su volumen `caddy_logs`.
- **Mailpit**: uno por bar, solo mientras el bar no tenga SMTP propio, en `127.0.0.1:PUERTO_MAILPIT` (8026, 8027…).
- **Copias**: una por bar, cada una en su carpeta (`/var/backups/barhub-perrisabor`).
- **El certificado de cada bar** (`infra/docker/certificados/barhub-NOMBRE/`) es del bar y las copias no lo guardan: que el bar conserve el suyo.
- **El `.env` de cada bar** lleva sus contraseñas, su `JWT_SECRET` y su `APP_TOTP_CLAVE`: guárdalo también en el gestor de contraseñas, porque sin él una copia no sirve para recuperar las cuentas con verificación en dos pasos.

## Variables de cada bar

Las de siempre ([`docs/infraestructura.md`](../../docs/infraestructura.md#6-repositorio-y-variables-de-entorno)) más estas, que `bar.sh alta` rellena:

| Variable | Para qué |
| :--- | :--- |
| `COMPOSE_PROJECT_NAME` | Proyecto de Compose del bar (`barhub-perrisabor`): de él salen los nombres de sus volúmenes y su red |
| `BAR_PREFIJO` | Prefijo de sus contenedores (`barhub-perrisabor-backend`). Sin él, `barhub` |
| `PUERTO_MAILPIT` | Puerto de su Mailpit en `127.0.0.1` |
| `APP_ADMIN_INICIAL_USUARIO`, `APP_ADMIN_INICIAL_CORREO`, `APP_ADMIN_INICIAL_CLAVE` | Primer administrador, sin datos de demostración. Se crea si no hay ninguno y la clave tiene 12 caracteres o más; `bar.sh` borra la clave del `.env` en cuanto se crea |

El principal, en modo de un solo bar, puede cambiar también `PUERTO_HTTP`, `PUERTO_HTTPS` y `PUERTO_KUMA`.
