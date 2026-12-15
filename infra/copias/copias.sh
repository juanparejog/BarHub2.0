#!/usr/bin/env bash
# Copias de seguridad de BarHub: la base de datos (MariaDB) y las imagenes subidas (productos, fotos
# de perfil y del local). Se ejecuta en el servidor, con los contenedores de infra/docker en marcha.
#
#   infra/copias/copias.sh hacer                  copia de hoy en COPIAS_DIR y borra las de hace mas de COPIAS_DIAS
#   infra/copias/copias.sh comprobar FICHERO      la carga en una MariaDB de usar y tirar y cuenta lo que hay
#   infra/copias/copias.sh restaurar FICHERO      vuelve a dejar la base de datos (y las imagenes) como en la copia
#
# Cada copia son dos ficheros con la misma marca de tiempo: barhub-AAAAMMDD-HHMMSS.sql.gz (la base de
# datos) y barhub-AAAAMMDD-HHMMSS-subidas.tar.gz (las imagenes). Las contrasenas no salen del contenedor
# de MariaDB ni pasan por la linea de ordenes. Ver infra/copias/README.md.
#
# Con varios bares en el servidor, BAR=nombre copia ese bar (el de infra/bares/nombre.env) en
# /var/backups/barhub-nombre, con ficheros barhub-nombre-AAAAMMDD-HHMMSS...; sin BAR, el principal.
set -Eeuo pipefail
umask 077

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BAR="${BAR:-}"
[[ -z "$BAR" || "$BAR" =~ ^[a-z][a-z0-9]{1,19}$ ]] || { echo "BAR no es un nombre de bar valido" >&2; exit 2; }
if [[ -n "$BAR" && "$BAR" != "principal" ]]; then
    # Un bar de infra/bares: sus contenedores llevan su prefijo y sus copias van a su propia carpeta
    ENV_FICHERO="${ENV_FICHERO:-$RAIZ/infra/bares/$BAR.env}"
    PREFIJO="barhub-$BAR"
    COPIAS_DIR="${COPIAS_DIR:-/var/backups/$PREFIJO}"
else
    ENV_FICHERO="${ENV_FICHERO:-$RAIZ/infra/docker/.env}"
    PREFIJO="barhub"
    COPIAS_DIR="${COPIAS_DIR:-/var/backups/barhub}"
fi
COPIAS_DIAS="${COPIAS_DIAS:-14}"
# Opcional: destino de rsync por SSH fuera del servidor (usuario@maquina:/ruta/). Sin el, las copias se
# quedan solo en este servidor, que es justo lo que no sirve si se pierde el servidor. Cada bar que no
# sea el principal va a una subcarpeta con su nombre (usuario@maquina:/ruta/nombre/).
COPIAS_REMOTO="${COPIAS_REMOTO:-}"
if [[ -n "$COPIAS_REMOTO" && -n "$BAR" && "$BAR" != "principal" ]]; then
    COPIAS_REMOTO="${COPIAS_REMOTO%/}/$BAR/"
fi
COPIAS_SSH_PUERTO="${COPIAS_SSH_PUERTO:-22}"
MYSQL_CONTENEDOR="${MYSQL_CONTENEDOR:-$PREFIJO-mysql}"
BACKEND_CONTENEDOR="${BACKEND_CONTENEDOR:-$PREFIJO-backend}"
# Imagen de la MariaDB de usar y tirar de «comprobar»: la misma que la de docker-compose.yml
IMAGEN_MARIADB="${IMAGEN_MARIADB:-mariadb:13.0}"
prueba=""

aviso() { printf '%s %s\n' "$(date '+%F %T')" "$*"; }
fallo() { aviso "ERROR: $*" >&2; exit 1; }

# Solo DB_DATABASE del .env: lo demas (contrasenas) se queda donde esta
base_de_datos() {
    [[ -r "$ENV_FICHERO" ]] || fallo "no encuentro $ENV_FICHERO (ENV_FICHERO=... para otro)"
    local nombre
    nombre="$(sed -n 's/^DB_DATABASE=//p' "$ENV_FICHERO" | tail -n 1 | tr -d '"'"'"'\r')"
    [[ "$nombre" =~ ^[A-Za-z0-9_]+$ ]] || fallo "DB_DATABASE del .env vacio o con caracteres raros"
    printf '%s' "$nombre"
}

en_marcha() {
    local contenedor="$1"
    [[ "$(docker inspect -f '{{.State.Running}}' "$contenedor" 2>/dev/null)" == "true" ]] || fallo "el contenedor $contenedor no esta en marcha"
}

hacer() {
    local db marca sql subidas
    db="$(base_de_datos)"
    en_marcha "$MYSQL_CONTENEDOR"
    en_marcha "$BACKEND_CONTENEDOR"
    mkdir -p "$COPIAS_DIR"
    marca="$(date '+%Y%m%d-%H%M%S')"
    # Nunca encima de otra copia (la de antes de restaurar puede caer en el mismo segundo que la restaurada)
    while [[ -e "$COPIAS_DIR/$PREFIJO-$marca.sql.gz" ]]; do
        sleep 1
        marca="$(date '+%Y%m%d-%H%M%S')"
    done
    sql="$COPIAS_DIR/$PREFIJO-$marca.sql.gz"
    subidas="$COPIAS_DIR/$PREFIJO-$marca-subidas.tar.gz"

    # --single-transaction: copia coherente sin bloquear las tablas (todas son InnoDB), con la web abierta
    aviso "Base de datos $db -> $sql"
    docker exec -e DB="$db" "$MYSQL_CONTENEDOR" sh -c \
        'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mariadb-dump -uroot --single-transaction --quick --routines --triggers --events --hex-blob --databases "$DB"' \
        | gzip -9 > "$sql.parcial"
    gzip -t "$sql.parcial" || fallo "la copia de la base de datos esta corrupta"
    # mariadb-dump escribe esta linea al final solo si ha terminado bien
    zcat "$sql.parcial" | tail -n 1 | grep -q 'Dump completed' || fallo "la copia de la base de datos se ha cortado"
    mv "$sql.parcial" "$sql"

    aviso "Imagenes subidas -> $subidas"
    docker exec "$BACKEND_CONTENEDOR" tar -czf - -C /data uploads > "$subidas.parcial"
    gzip -t "$subidas.parcial" || fallo "la copia de las imagenes esta corrupta"
    mv "$subidas.parcial" "$subidas"

    aviso "Borrando las copias de hace mas de $COPIAS_DIAS dias"
    find "$COPIAS_DIR" -maxdepth 1 -type f -name "$PREFIJO-*" -mtime +"$COPIAS_DIAS" -print -delete

    if [[ -n "$COPIAS_REMOTO" ]]; then
        aviso "Enviando las copias a $COPIAS_REMOTO"
        # Sin --delete: si alguien borra las copias del servidor, las de fuera siguen ahi
        rsync -a -e "ssh -p $COPIAS_SSH_PUERTO -o BatchMode=yes" "$COPIAS_DIR/" "$COPIAS_REMOTO"
    else
        aviso "AVISO: sin COPIAS_REMOTO las copias solo estan en este servidor"
    fi
    aviso "Hecho: $(du -h "$sql" | cut -f1) de base de datos y $(du -h "$subidas" | cut -f1) de imagenes"
}

# La copia se carga en una MariaDB nueva, sin red y que se borra al terminar: una copia que no se ha
# podido restaurar no es una copia. Dice cuantas filas tienen las tablas que importan.
comprobar() {
    local sql="${1:-}" db clave
    [[ -f "$sql" ]] || fallo "uso: $0 comprobar barhub-AAAAMMDD-HHMMSS.sql.gz"
    db="$(base_de_datos)"
    prueba="barhub-copia-prueba-$$"
    clave="$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')"
    trap 'docker rm -f "$prueba" > /dev/null 2>&1 || true' EXIT
    aviso "Arrancando una MariaDB de prueba ($IMAGEN_MARIADB)"
    docker run -d --name "$prueba" --network none -e MARIADB_ROOT_PASSWORD="$clave" "$IMAGEN_MARIADB" > /dev/null
    for _ in $(seq 1 60); do
        # Por TCP: mientras prepara la base de datos nueva, MariaDB arranca un servidor temporal sin red
        if docker exec "$prueba" sh -c 'MYSQL_PWD="$MARIADB_ROOT_PASSWORD" mariadb-admin -h 127.0.0.1 -uroot ping --silent' > /dev/null 2>&1; then
            break
        fi
        sleep 2
    done
    aviso "Cargando $sql"
    zcat "$sql" | docker exec -i "$prueba" sh -c 'MYSQL_PWD="$MARIADB_ROOT_PASSWORD" exec mariadb -uroot'
    aviso "Filas en la copia:"
    docker exec -e DB="$db" "$prueba" sh -c 'MYSQL_PWD="$MARIADB_ROOT_PASSWORD" exec mariadb -uroot -t "$DB" -e "
        SELECT (SELECT COUNT(*) FROM users) AS usuarios, (SELECT COUNT(*) FROM productos) AS productos,
               (SELECT COUNT(*) FROM mesas) AS mesas, (SELECT COUNT(*) FROM pedidos) AS pedidos,
               (SELECT COUNT(*) FROM caja) AS cajas, (SELECT COUNT(*) FROM auditoria) AS auditoria,
               (SELECT MAX(created_at) FROM pedidos) AS ultimo_pedido"'
    aviso "La copia se restaura bien"
}

restaurar() {
    local sql="${1:-}" subidas db
    [[ -f "$sql" ]] || fallo "uso: $0 restaurar barhub-AAAAMMDD-HHMMSS.sql.gz"
    subidas="${sql%.sql.gz}-subidas.tar.gz"
    db="$(base_de_datos)"
    en_marcha "$MYSQL_CONTENEDOR"
    gzip -t "$sql" || fallo "$sql esta corrupto"
    printf 'Se va a BORRAR la base de datos %s y a cargar %s.\n' "$db" "$sql"
    [[ -f "$subidas" ]] && printf 'Las imagenes subidas se sustituyen por las de %s.\n' "$subidas"
    read -r -p 'Escribe RESTAURAR para seguir: ' respuesta
    [[ "$respuesta" == "RESTAURAR" ]] || fallo "cancelado, no se ha tocado nada"

    # Primero una copia de como esta ahora, por si la que se restaura no era la buena
    aviso "Copia de seguridad del estado actual antes de restaurar"
    COPIAS_REMOTO="" hacer

    aviso "Parando el backend"
    docker stop "$BACKEND_CONTENEDOR" > /dev/null
    aviso "Cargando $sql"
    # El volcado lleva CREATE DATABASE IF NOT EXISTS y USE: se borra antes para no mezclar tablas
    docker exec -e DB="$db" "$MYSQL_CONTENEDOR" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mariadb -uroot -e "DROP DATABASE \`$DB\`"'
    zcat "$sql" | docker exec -i "$MYSQL_CONTENEDOR" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mariadb -uroot'
    if [[ -f "$subidas" ]]; then
        aviso "Restaurando las imagenes de $subidas"
        # Con el backend parado se usan sus volumenes desde un contenedor de paso con su misma imagen
        docker run --rm -i --volumes-from "$BACKEND_CONTENEDOR" --user 0 --entrypoint sh \
            "$(docker inspect -f '{{.Config.Image}}' "$BACKEND_CONTENEDOR")" \
            -c 'find /data/uploads -mindepth 2 -delete && tar -xzf - -C /data && chown -R barhub:barhub /data/uploads' < "$subidas"
    fi
    aviso "Arrancando el backend"
    docker start "$BACKEND_CONTENEDOR" > /dev/null
    aviso "Restaurado. Comprueba la web y, si algo no cuadra, la copia de antes de restaurar esta en $COPIAS_DIR"
}

case "${1:-}" in
    hacer) hacer ;;
    comprobar) comprobar "${2:-}" ;;
    restaurar) restaurar "${2:-}" ;;
    *) sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
