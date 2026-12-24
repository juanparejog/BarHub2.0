#!/usr/bin/env bash
# Varios bares en el mismo servidor: una copia de BarHub por bar (su base de datos, sus imagenes y sus
# contenedores), todas detras de un Caddy comun que reparte por dominio. Ver infra/bares/README.md.
#
#   infra/bares/bar.sh alta NOMBRE DOMINIO CORREO [--demo]   da de alta un bar y lo arranca
#   infra/bares/bar.sh alta NOMBRE DOMINIO CORREO --piloto ["Nombre del bar"]
#                                                            igual, sin nada de cobrar ni facturar encendido
#   infra/bares/bar.sh lista                                 bares, dominio, estado y memoria
#   infra/bares/bar.sh NOMBRE ORDEN...                       docker compose de ese bar (ps, logs -f backend...)
#   infra/bares/bar.sh actualizar                            construye las imagenes una vez y reinicia todos
#   infra/bares/bar.sh proxy                                 arranca el Caddy comun y recarga los dominios
#   infra/bares/bar.sh adoptar-principal                     pasa el bar de infra/docker/.env detras del Caddy comun
#   infra/bares/bar.sh baja NOMBRE                           para el bar y quita su dominio (los datos se quedan)
#
# Cada bar es un fichero infra/bares/NOMBRE.env (no se sube al repositorio). El bar «principal» es el de
# siempre, el de infra/docker/.env, con sus contenedores barhub-*.
set -Eeuo pipefail
umask 077

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
BARES="$RAIZ/infra/bares"
DOCKER_DIR="$RAIZ/infra/docker"
PROXY_DIR="$RAIZ/infra/proxy"
SITIOS="$PROXY_DIR/sitios"
RED_PROXY="barhub-proxy"
PROXY_CONTENEDOR="barhub-proxy"
PRINCIPAL_ENV="$DOCKER_DIR/.env"
# Memoria del backend de un bar nuevo. Con 768m Java tiene unos 576 MB de heap, de sobra para un bar
MEMORIA_BAR="${MEMORIA_BAR:-768m}"

aviso() { printf '%s\n' "$*"; }
fallo() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

uso() {
    sed -n '2,17p' "$0" | sed 's/^# \{0,1\}//'
    exit 2
}

# Valor de una variable en un .env (la ultima vez que aparece, sin comillas)
valor() {
    local fichero="$1" clave="$2"
    sed -n "s/^${clave}=//p" "$fichero" | tail -n 1 | tr -d '"'"'"'\r'
}

# Cambia (o anade) una variable en un .env sin tocar el resto
poner() {
    local fichero="$1" clave="$2" nuevo="$3" tmp
    tmp="$(mktemp "$fichero.XXXXXX")"
    if grep -q "^${clave}=" "$fichero"; then
        awk -v c="$clave" -v v="$nuevo" 'index($0, c "=") == 1 { print c "=" v; next } { print }' "$fichero" > "$tmp"
    else
        cat "$fichero" > "$tmp"
        printf '%s=%s\n' "$clave" "$nuevo" >> "$tmp"
    fi
    chmod 600 "$tmp"
    mv "$tmp" "$fichero"
}

aleatorio() {
    # Solo letras y numeros: sin caracteres que haya que escapar en el .env ni en la shell. Sin pipefail:
    # tr acaba siempre con SIGPIPE cuando head ya tiene bastante
    (set +o pipefail; LC_ALL=C tr -dc 'A-Za-z0-9' < /dev/urandom | head -c "$1")
}

env_de() {
    local bar="$1"
    if [[ "$bar" == "principal" ]]; then
        printf '%s' "$PRINCIPAL_ENV"
    else
        printf '%s' "$BARES/$bar.env"
    fi
}

# El principal pasa por el Caddy comun solo si su .env lleva docker-compose.varios.yml en COMPOSE_FILE
principal_en_varios() {
    [[ -f "$PRINCIPAL_ENV" && "$(valor "$PRINCIPAL_ENV" COMPOSE_FILE)" == *docker-compose.varios.yml* ]]
}

# Todos los bares: el principal (si esta detras del Caddy comun) y los de infra/bares/*.env
bares() {
    principal_en_varios && printf 'principal\n'
    local f
    for f in "$BARES"/*.env; do
        [[ -e "$f" ]] || continue
        basename "$f" .env
    done
}

proyecto_de() {
    local bar="$1" env nombre
    env="$(env_de "$bar")"
    nombre="$(valor "$env" COMPOSE_PROJECT_NAME)"
    if [[ -z "$nombre" && "$bar" == "principal" ]]; then
        # El del contenedor que ya esta en marcha (si no, sus volumenes serian otros y la base de datos
        # saldria vacia) o, si no hay, el de la carpeta infra/docker, que es el que le pone Compose
        nombre="$(docker inspect -f '{{index .Config.Labels "com.docker.compose.project"}}' barhub-mysql 2>/dev/null || true)"
        nombre="${nombre:-docker}"
    fi
    [[ -n "$nombre" ]] || nombre="barhub-$bar"
    printf '%s' "$nombre"
}

compose_bar() {
    local bar="$1" env
    shift
    env="$(env_de "$bar")"
    [[ -f "$env" ]] || fallo "no existe el bar $bar ($env)"
    docker compose --project-directory "$DOCKER_DIR" --env-file "$env" -p "$(proyecto_de "$bar")" \
        -f "$DOCKER_DIR/docker-compose.yml" -f "$DOCKER_DIR/docker-compose.varios.yml" "$@"
}

dominio_de() {
    local direccion
    direccion="$(valor "$(env_de "$1")" SITE_ADDRESS)"
    direccion="${direccion#https://}"
    direccion="${direccion#http://}"
    printf '%s' "${direccion%%/*}"
}

prefijo_de() {
    local prefijo
    prefijo="$(valor "$(env_de "$1")" BAR_PREFIJO)"
    printf '%s' "${prefijo:-barhub}"
}

red_proxy() {
    docker network inspect "$RED_PROXY" > /dev/null 2>&1 || docker network create "$RED_PROXY" > /dev/null
}

puertos_web_ocupados() {
    # El bar principal en modo de un solo bar tiene el 80 y el 443. La salida se guarda antes de buscar:
    # con pipefail, un grep -q que acaba pronto haria fallar a docker ps
    local contenedores
    contenedores="$(docker ps --format '{{.Names}} {{.Ports}}')"
    grep -v "^$PROXY_CONTENEDOR " <<< "$contenedores" | grep -Eq ':(80|443)->'
}

# Escribe un sitio por bar a partir de su .env y arranca o recarga el Caddy comun
proxy() {
    local bar dominio prefijo
    red_proxy
    mkdir -p "$SITIOS"
    find "$SITIOS" -maxdepth 1 -name '*.caddy' -delete
    while read -r bar; do
        [[ -n "$bar" ]] || continue
        dominio="$(dominio_de "$bar")"
        prefijo="$(prefijo_de "$bar")"
        if [[ ! "$dominio" =~ ^[a-z0-9]([a-z0-9.-]*[a-z0-9])?$ ]]; then
            aviso "AVISO: el bar $bar no tiene un SITE_ADDRESS valido en su .env; no se publica"
            continue
        fi
        printf '%s {\n\timport bar %s-caddy\n}\n' "$dominio" "$prefijo" > "$SITIOS/$bar.caddy"
        chmod 644 "$SITIOS/$bar.caddy"
    done < <(bares)
    if [[ "$(docker inspect -f '{{.State.Running}}' "$PROXY_CONTENEDOR" 2>/dev/null)" == "true" ]]; then
        docker exec "$PROXY_CONTENEDOR" caddy reload --config /etc/caddy/Caddyfile --adapter caddyfile
        aviso "Caddy comun recargado"
    else
        if puertos_web_ocupados; then
            fallo "otro contenedor tiene el 80 o el 443 (el bar principal en modo de un solo bar): primero $0 adoptar-principal"
        fi
        docker compose -f "$PROXY_DIR/docker-compose.yml" up -d
        aviso "Caddy comun arrancado"
    fi
    aviso "Dominios publicados:"
    cat "$SITIOS"/*.caddy 2>/dev/null | sed -n 's/ {$//p' | sed 's/^/  /' || true
}

imagenes() {
    aviso "Construyendo las imagenes barhub-backend y barhub-frontend (una vez para todos los bares)"
    docker build -t "barhub-backend:local" "$RAIZ/backend"
    docker build -t "barhub-frontend:local" "$RAIZ/frontend"
}

siguiente_puerto_mailpit() {
    local puerto=8026 f
    while true; do
        local usado=0
        for f in "$BARES"/*.env; do
            [[ -e "$f" ]] || continue
            [[ "$(valor "$f" PUERTO_MAILPIT)" == "$puerto" ]] && usado=1
        done
        if [[ $usado -eq 0 && "$(docker ps --format '{{.Ports}}')" != *":$puerto->"* ]]; then
            printf '%s' "$puerto"
            return
        fi
        puerto=$((puerto + 1))
    done
}

esperar_backend() {
    local bar="$1" contenedor="$2" texto="$3" i
    aviso "Esperando a que arranque el backend de $bar (puede tardar un par de minutos)"
    for i in $(seq 1 90); do
        if grep -qF "$texto" < <(docker logs "$contenedor" 2>&1); then
            return 0
        fi
        if [[ "$(docker inspect -f '{{.State.Running}}' "$contenedor" 2>/dev/null)" != "true" ]] && [[ $i -gt 6 ]]; then
            docker logs --tail 40 "$contenedor" 2>&1 || true
            fallo "el backend de $bar se ha parado"
        fi
        sleep 4
    done
    return 1
}

alta() {
    local bar="${1:-}" dominio="${2:-}" correo="${3:-}" modo="${4:-}" rotulo="${5:-}" env clave
    [[ -n "$correo" && $# -le 5 ]] || fallo "uso: $0 alta NOMBRE DOMINIO CORREO [--demo | --piloto [\"Nombre del bar\"]]"
    [[ "$bar" =~ ^[a-z][a-z0-9]{1,19}$ ]] || fallo "el nombre del bar va en minusculas, sin espacios ni guiones, de 2 a 20 letras o numeros (p. ej. perrisabor)"
    [[ "$bar" != "principal" && "$bar" != "proxy" ]] || fallo "$bar es un nombre reservado"
    dominio="${dominio#https://}"
    dominio="${dominio%%/*}"
    dominio="${dominio,,}"
    [[ "$dominio" =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$ ]] || fallo "el dominio no es valido: $dominio"
    [[ "$correo" =~ ^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$ && ${#correo} -le 50 ]] || fallo "el correo del administrador no es valido (hasta 50 caracteres)"
    [[ -z "$modo" || "$modo" == "--demo" || "$modo" == "--piloto" ]] || fallo "opcion desconocida: $modo"
    if [[ "$modo" == "--piloto" ]]; then
        # El nombre que sale en la web. Va entre comillas en el .env: sin los caracteres que ahi significan algo
        rotulo="${rotulo:-${bar^}}"
        [[ ${#rotulo} -le 80 && ! "$rotulo" =~ [\"\$\\\`\'[:cntrl:]] ]] || fallo "el nombre del bar no puede pasar de 80 caracteres ni llevar comillas, \$ o barras invertidas"
    elif [[ -n "$rotulo" ]]; then
        fallo "el nombre del bar solo se indica con --piloto; en los demas se pone en los ajustes del local"
    fi
    env="$BARES/$bar.env"
    [[ ! -e "$env" ]] || fallo "el bar $bar ya existe ($env)"
    local otro
    while read -r otro; do
        [[ "$(dominio_de "$otro")" != "$dominio" ]] || fallo "el dominio $dominio ya es del bar $otro"
    done < <(bares)
    if ! principal_en_varios && puertos_web_ocupados; then
        fallo "el bar principal tiene el 80 y el 443: primero $0 adoptar-principal"
    fi

    clave="$(aleatorio 20)"
    aviso "Creando $env"
    cat > "$env" <<EOF
# Bar $bar ($dominio). Generado por infra/bares/bar.sh alta el $(date '+%F %T').
# No se sube al repositorio: lleva las contrasenas de este bar.
COMPOSE_PROJECT_NAME=barhub-$bar
BAR_PREFIJO=barhub-$bar
COMPOSE_PROFILES=

SITE_ADDRESS=https://$dominio
CORS_ALLOWED_ORIGINS=https://$dominio

DB_DATABASE=barhub
DB_USERNAME=barhub
DB_PASSWORD=$(aleatorio 32)
MYSQL_ROOT_PASSWORD=$(aleatorio 32)
JWT_SECRET=$(aleatorio 64)
APP_TOTP_CLAVE=$(aleatorio 44)

BACKEND_MEMORIA=$MEMORIA_BAR
# Bandeja de Mailpit de este bar (solo desde el servidor, por un tunel SSH) mientras no tenga SMTP
PUERTO_MAILPIT=$(siguiente_puerto_mailpit)

# Pago con tarjeta: las claves de la cuenta de Stripe del bar y el secreto de su webhook
STRIPE_SECRET_KEY=
STRIPE_PUBLISHABLE_KEY=
STRIPE_WEBHOOK_SECRET=

# Facturas VERI*FACTU: clave del certificado del bar (el fichero va en
# infra/docker/certificados/barhub-$bar/certificado.p12). Ver docs/facturas-verifactu.md
APP_FACTURAS_CERTIFICADO_CLAVE=

# Correo real del bar (sin esto, los correos se quedan en Mailpit). Cifrado: MAIL_STARTTLS=true
# con el 587 o MAIL_SSL=true con el 465. Ver docs/correo.md
# MAIL_HOST=smtp.tu-proveedor.com
# MAIL_PORT=587
# MAIL_USERNAME=usuario
# MAIL_PASSWORD=clave
# MAIL_STARTTLS=true
# APP_CORREO_REMITENTE=Nombre del bar <no-responder@$dominio>
EOF
    # Los datos del fabricante de BarHub son los mismos en todos los bares: se copian del principal
    if [[ -f "$PRINCIPAL_ENV" ]] && grep -qE '^APP_FACTURAS_(FABRICANTE|DECLARACION)_' "$PRINCIPAL_ENV"; then
        { echo; echo "# Fabricante de BarHub (copiado del principal)"
          grep -E '^APP_FACTURAS_(FABRICANTE|DECLARACION)_' "$PRINCIPAL_ENV"; } >> "$env"
    fi
    if [[ "$modo" == "--demo" ]]; then
        cat >> "$env" <<EOF

# Bar de demostracion: carta, mesas y proveedores de ejemplo
APP_SEED_DEMO=true
APP_SEED_ADMIN_USERNAME=admin
APP_SEED_ADMIN_PASSWORD=$clave
EOF
    else
        cat >> "$env" <<EOF

# Primer administrador. La clave se borra sola en cuanto se crea
APP_SEED_DEMO=false
APP_ADMIN_INICIAL_USUARIO=admin
APP_ADMIN_INICIAL_CORREO=$correo
APP_ADMIN_INICIAL_CLAVE=$clave
EOF
    fi
    if [[ "$modo" == "--piloto" ]]; then
        cat >> "$env" <<EOF

# Bar en piloto: empieza sin caja, facturas ni cuentas de cliente y con la verificacion en dos pasos
# opcional. Solo cuenta en el primer arranque: despues mandan los ajustes del local. Sin claves de Stripe
# (arriba, vacias) solo se paga en efectivo
APP_PILOTO=true
APP_PILOTO_NOMBRE="$rotulo"
EOF
    fi
    chmod 600 "$env"

    red_proxy
    if ! docker image inspect barhub-backend:local > /dev/null 2>&1 || ! docker image inspect barhub-frontend:local > /dev/null 2>&1; then
        imagenes
    fi
    aviso "Arrancando el bar $bar"
    compose_bar "$bar" up -d
    local texto="Administrador inicial 'admin' creado"
    [[ "$modo" == "--demo" ]] && texto="Started BarHubApplication"
    if ! esperar_backend "$bar" "barhub-$bar-backend" "$texto"; then
        fallo "el backend de $bar no ha terminado de arrancar; mira: $0 $bar logs backend"
    fi
    if [[ "$modo" != "--demo" ]]; then
        poner "$env" APP_ADMIN_INICIAL_CLAVE ""
    fi
    proxy
    aviso ""
    aviso "Bar $bar dado de alta: https://$dominio"
    aviso "  Administrador: admin  /  $clave"
    aviso "  Apuntala ahora: no se guarda en ningun sitio."
    if [[ "$modo" == "--piloto" ]]; then
        aviso "  En piloto: solo efectivo, sin caja, facturas ni cuentas de cliente, y con la verificacion en dos pasos"
        aviso "  opcional. Lo primero, Admin > Ajustes del local: direccion, horario y formas de pedir."
    else
        aviso "  Al entrar, pide configurar la verificacion en dos pasos."
    fi
    aviso "  El dominio tiene que apuntar a la IP de este servidor para que salga el certificado."
    aviso "  Copias diarias: sudo systemctl enable --now barhub-copias@$bar.timer (ver infra/copias/README.md)"
}

lista() {
    local bar n=0 prefijo dominio estado memoria
    printf '%-14s %-32s %-11s %s\n' BAR DOMINIO CONTENEDORES "MEMORIA (backend)"
    while read -r bar; do
        [[ -n "$bar" ]] || continue
        n=$((n + 1))
        prefijo="$(prefijo_de "$bar")"
        dominio="$(dominio_de "$bar")"
        estado="$(docker ps --filter "name=^${prefijo}-(mysql|backend|frontend|caddy)$" --format '{{.Names}}' | wc -l)/4"
        memoria="$(docker stats --no-stream --format '{{.MemUsage}}' "$prefijo-backend" 2>/dev/null || printf 'parado')"
        printf '%-14s %-32s %-11s %s\n' "$bar" "$dominio" "$estado" "$memoria"
    done < <(bares)
    [[ $n -gt 0 ]] || aviso "Ningun bar detras del Caddy comun todavia ($0 alta o $0 adoptar-principal)"
    if ! principal_en_varios && [[ -f "$PRINCIPAL_ENV" ]]; then
        aviso "(El bar de infra/docker/.env va solo, con su propio 80/443: $0 adoptar-principal para pasarlo detras del Caddy comun)"
    fi
    aviso ""
    free -h | sed -n '1,2p'
}

actualizar() {
    local bar
    imagenes
    while read -r bar; do
        [[ -n "$bar" ]] || continue
        aviso "Actualizando $bar"
        compose_bar "$bar" up -d
    done < <(bares)
    proxy
}

adoptar_principal() {
    [[ -f "$PRINCIPAL_ENV" ]] || fallo "no existe $PRINCIPAL_ENV"
    [[ -n "$(dominio_de principal)" ]] || fallo "falta SITE_ADDRESS en $PRINCIPAL_ENV"
    aviso "Pasando el bar principal ($(dominio_de principal)) detras del Caddy comun"
    # Se puede repetir: si algo falla a medias, se vuelve a lanzar y sigue donde se quedo
    if ! principal_en_varios; then
        cp -p "$PRINCIPAL_ENV" "$PRINCIPAL_ENV.antes-de-varios"
        poner "$PRINCIPAL_ENV" COMPOSE_FILE "docker-compose.yml:docker-compose.varios.yml"
        # DuckDNS (prod) y Uptime Kuma (vigilancia) siguen en el principal; el SOC lo arranca soc.py
        [[ -n "$(valor "$PRINCIPAL_ENV" COMPOSE_PROFILES)" ]] || poner "$PRINCIPAL_ENV" COMPOSE_PROFILES "prod,vigilancia"
    fi
    red_proxy
    # Su Caddy deja el 80 y el 443 y entra en la red del Caddy comun, que arranca justo despues
    compose_bar principal up -d
    proxy
    aviso "Hecho. Copia del .env de antes en $PRINCIPAL_ENV.antes-de-varios"
}

baja() {
    local bar="${1:-}"
    [[ -n "$bar" && "$bar" != "principal" ]] || fallo "uso: $0 baja NOMBRE (el principal no se da de baja con este script)"
    [[ -f "$BARES/$bar.env" ]] || fallo "no existe el bar $bar"
    compose_bar "$bar" down
    mv "$BARES/$bar.env" "$BARES/$bar.env.baja"
    proxy
    aviso "Bar $bar parado y sin dominio. Sus datos siguen en los volumenes barhub-${bar}_* y su .env en $BARES/$bar.env.baja"
    aviso "Para volver: renombra el .env.baja a .env y $0 $bar up -d && $0 proxy"
}

command -v docker > /dev/null || fallo "hace falta Docker"
case "${1:-}" in
    alta) shift; alta "$@" ;;
    lista) lista ;;
    actualizar) actualizar ;;
    proxy) proxy ;;
    adoptar-principal) adoptar_principal ;;
    baja) baja "${2:-}" ;;
    ""|-h|--help|ayuda) uso ;;
    *)
        bar="$1"
        shift
        [[ $# -gt 0 ]] || fallo "uso: $0 $bar ORDEN (p. ej. $0 $bar ps)"
        compose_bar "$bar" "$@"
        ;;
esac
