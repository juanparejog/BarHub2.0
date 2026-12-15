# Copias de seguridad

`copias.sh` copia lo que no se puede volver a generar: la **base de datos** (pedidos, caja, cuentas, usuarios, auditoría, ajustes del local…) y las **imágenes subidas** (productos, fotos de perfil, logo y fotos del local). Lo demás sale del repositorio o se rehace solo: las imágenes de Docker se vuelven a construir y Caddy pide otra vez el certificado.

Se ejecuta en el servidor, con los contenedores de `infra/docker` en marcha, como un usuario que pueda usar Docker (`root` o del grupo `docker`).

| Orden | Qué hace |
| :--- | :--- |
| `copias.sh hacer` | Copia la base de datos (`mariadb-dump --single-transaction`, sin parar la web) y las imágenes a `COPIAS_DIR`, comprueba que no están cortadas, borra las de hace más de `COPIAS_DIAS` días y, si hay `COPIAS_REMOTO`, las envía fuera del servidor |
| `copias.sh comprobar FICHERO.sql.gz` | Carga la copia en una MariaDB de usar y tirar (sin red, se borra al terminar) y dice cuántos usuarios, productos, mesas, pedidos, cajas y entradas de auditoría tiene. No toca la de la web |
| `copias.sh restaurar FICHERO.sql.gz` | Pide escribir `RESTAURAR`, hace antes una copia del estado actual, para el backend, cambia la base de datos por la de la copia, cambia las imágenes por las de su `-subidas.tar.gz` (si está al lado) y vuelve a arrancar el backend |

Cada copia son dos ficheros con la misma marca de tiempo: `barhub-AAAAMMDD-HHMMSS.sql.gz` y `barhub-AAAAMMDD-HHMMSS-subidas.tar.gz`. Se crean con permisos `600` y las contraseñas no salen del contenedor de MariaDB.

| Variable | Por defecto | Para qué |
| :--- | :--- | :--- |
| `COPIAS_DIR` | `/var/backups/barhub` | Carpeta de las copias en el servidor |
| `COPIAS_DIAS` | `14` | Días que se guardan en el servidor |
| `COPIAS_REMOTO` | (vacía) | Destino de `rsync` por SSH fuera del servidor, por ejemplo `copias@almacen.example.com:barhub/`. Sin ella, las copias solo están en el servidor, y no sirven si se pierde el servidor |
| `COPIAS_SSH_PUERTO` | `22` | Puerto SSH de `COPIAS_REMOTO` |
| `ENV_FICHERO` | `infra/docker/.env` | De aquí sale solo `DB_DATABASE` |

## Copia diaria con systemd

```bash
# Si el repositorio no está en /home/barhubadmin/BarHub2.0, cambia la ruta de ExecStart
sudo cp infra/copias/barhub-copias.service infra/copias/barhub-copias.timer /etc/systemd/system/
# Opcional: copia fuera del servidor (clave SSH sin frase de root autorizada en el destino)
echo 'COPIAS_REMOTO=copias@almacen.example.com:barhub/' | sudo tee /etc/barhub-copias.env
sudo systemctl daemon-reload
sudo systemctl enable --now barhub-copias.timer
sudo systemctl start barhub-copias.service      # la primera, ahora
journalctl -u barhub-copias.service -n 20       # cómo ha ido
systemctl list-timers barhub-copias.timer       # cuándo toca la siguiente
```

Para `COPIAS_REMOTO`, `root` necesita una clave SSH propia (`sudo ssh-keygen -t ed25519`) autorizada en la máquina de destino, y conectarse una vez a mano (`sudo ssh -p PUERTO destino`) para aceptar su huella. Sirve cualquier almacenamiento con SSH y `rsync` (otro servidor, un NAS, un espacio de copias del proveedor del VPS). `rsync` va sin `--delete`: si alguien borra las copias del servidor, las de fuera siguen.

## Varios bares

Con varios bares en el servidor ([`infra/bares`](../bares/README.md)), `BAR=nombre` hace lo mismo con ese bar: lee `infra/bares/nombre.env`, usa sus contenedores (`barhub-nombre-mysql` y `barhub-nombre-backend`), guarda en `/var/backups/barhub-nombre` con ficheros `barhub-nombre-AAAAMMDD-HHMMSS…` y, si hay `COPIAS_REMOTO`, los envía a una subcarpeta con su nombre (`…/barhub/nombre/`). Sin `BAR`, el principal, como hasta ahora.

```bash
sudo BAR=perrisabor infra/copias/copias.sh hacer
sudo BAR=perrisabor infra/copias/copias.sh comprobar /var/backups/barhub-perrisabor/barhub-perrisabor-AAAAMMDD-HHMMSS.sql.gz
```

Para la copia diaria hay una plantilla de systemd, una instancia por bar (misma ruta de `ExecStart` que `barhub-copias.service` y el mismo `/etc/barhub-copias.env` para todos). Se lanzan entre las 04:30 y las 05:00, cada una a una hora al azar, para no copiar todos a la vez:

```bash
sudo cp infra/copias/barhub-copias@.service infra/copias/barhub-copias@.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now barhub-copias@perrisabor.timer
sudo systemctl start barhub-copias@perrisabor.service && journalctl -u barhub-copias@perrisabor.service -n 20
```

El principal sigue con `barhub-copias.timer`.

## Probar que se restauran

Una copia que nunca se ha restaurado no es una copia. Una vez al mes, y siempre después de cambiar algo del despliegue:

```bash
ls -t /var/backups/barhub/*.sql.gz | head -1                      # la última
sudo infra/copias/copias.sh comprobar /var/backups/barhub/barhub-AAAAMMDD-HHMMSS.sql.gz
```

Los números tienen que cuadrar con lo que se ve en el panel. La prueba de punta a punta (restaurar de verdad) se hace en local o en un servidor de pruebas, no en el de producción.

## Lo que no va en la copia

- **`infra/docker/.env`**: tiene las contraseñas y, sobre todo, `JWT_SECRET` y `APP_TOTP_CLAVE`. Sin la misma `APP_TOTP_CLAVE` (o el mismo `JWT_SECRET` si está vacía), quien tenga la verificación en dos pasos no podría entrar después de restaurar. Guárdalo aparte, en un gestor de contraseñas, y no junto a las copias.
- Los certificados de Caddy, Uptime Kuma y los datos del SOC: se rehacen o se vuelven a configurar.

Las copias llevan datos personales de clientes y empleados (RGPD): el destino de `COPIAS_REMOTO` tiene que ser de confianza, con acceso solo por clave, y en la UE.
