#!/usr/bin/env python3
import glob
import os
import sys
import subprocess

# Constantes usadas en varios pasos
SSHD_CONFIG = "/etc/ssh/sshd_config"
# Fichero propio, cargado antes que el resto: en sshd vale el primer valor de cada directiva
SSHD_BARHUB = "/etc/ssh/sshd_config.d/00-barhub.conf"
SSHD_INCLUDE = "Include /etc/ssh/sshd_config.d/*.conf"
SSH_PUERTO = "22022"
SEPARADOR = "=================================================="

# Entrada permitida (IPv4 e IPv6); el resto se descarta con la politica DROP
REGLAS_ENTRADA = (
    ["-i", "lo", "-j", "ACCEPT"],
    ["-m", "conntrack", "--ctstate", "ESTABLISHED,RELATED", "-j", "ACCEPT"],
    ["-m", "conntrack", "--ctstate", "INVALID", "-j", "DROP"],
    ["-p", "tcp", "--dport", SSH_PUERTO, "-m", "conntrack", "--ctstate", "NEW", "-j", "ACCEPT"],
    ["-p", "tcp", "--dport", "80", "-m", "conntrack", "--ctstate", "NEW", "-j", "ACCEPT"],
    ["-p", "tcp", "--dport", "443", "-m", "conntrack", "--ctstate", "NEW", "-j", "ACCEPT"],
)

def run_cmd(cmd, shell=False, env=None, input_data=None):
    """Ejecuta un comando de forma segura pasándole listas limpias de argumentos."""
    try:
        print(f"[+] Ejecutando: {' '.join(cmd) if isinstance(cmd, list) else cmd}")
        current_env = os.environ.copy()
        if env:
            current_env.update(env)
            
        result = subprocess.run(
            cmd, 
            shell=shell, 
            check=True, 
            text=True, 
            capture_output=True, 
            env=current_env,
            input=input_data
        )
        return result.stdout
    except subprocess.CalledProcessError as e:
        print(f"[-] Error al ejecutar: {e}\nSalida de error: {e.stderr}")
        return None

def check_root():
    if os.geteuid() != 0:
        print("[!] Este script debe ejecutarse como ROOT (sudo python3 hardening-linux.py)")
        sys.exit(1)

def leer_os_release(ruta="/etc/os-release"):
    """Campos de /etc/os-release (ID, VERSION_CODENAME...) en un diccionario."""
    campos = {}
    try:
        with open(ruta) as f:
            for linea in f:
                clave, igual, valor = linea.strip().partition("=")
                if igual:
                    campos[clave] = valor.strip('"\'')
    except OSError:
        pass
    return campos

def repositorio_docker(os_release, arquitectura):
    """Distribucion, version y arquitectura del repositorio oficial de Docker para este sistema.
    Ubuntu y Debian usan el suyo; cualquier otra derivada de Debian (Kali, por ejemplo) el de Debian 12."""
    distro = os_release.get("ID", "")
    version = os_release.get("VERSION_CODENAME", "")
    if distro not in ("ubuntu", "debian") or not version:
        distro, version = "debian", "bookworm"
    return distro, version, arquitectura or "amd64"

def es_ubuntu():
    return leer_os_release().get("ID") == "ubuntu"

def paso_0_preparacion():
    print("\n=== [0] Preparación e Instalación de Docker ===")
    arquitectura = (run_cmd(["dpkg", "--print-architecture"]) or "").strip()
    distro, version, arquitectura = repositorio_docker(leer_os_release(), arquitectura)
    print(f"[*] Repositorio de Docker: {distro} {version} ({arquitectura})")
    run_cmd(["rm", "-f", "/etc/apt/sources.list.d/docker.list"])
    run_cmd(["mkdir", "-p", "/etc/apt/keyrings"])
    run_cmd(["curl", "-fsSL", f"https://download.docker.com/linux/{distro}/gpg", "-o", "/etc/apt/keyrings/docker.asc"])
    run_cmd(["chmod", "a+r", "/etc/apt/keyrings/docker.asc"])
    
    repo_line = f'deb [arch={arquitectura} signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/{distro} {version} stable'
    with open("/etc/apt/sources.list.d/docker.list", "w") as f:
        f.write(repo_line + "\n")
        
    run_cmd(["apt", "update"])
    run_cmd(["apt", "install", "lynis", "curl", "docker-ce", "docker-ce-cli", "containerd.io", "docker-compose-plugin", "-y"])
    
    if os.path.exists("/lib/systemd/system/docker.service"):
        run_cmd(["systemctl", "start", "docker"])
        run_cmd(["systemctl", "enable", "docker"])

def paso_1_usuarios_y_permisos():
    print("\n=== [1] Gestión de Usuarios y Directivas PAM ===")
    run_cmd(["apt", "install", "libpam-tmpdir", "libpam-pwquality", "-y"])
    
    login_defs_path = "/etc/login.defs"
    if os.path.exists(login_defs_path):
        with open(login_defs_path, "r") as f:
            content = f.read()
        
        directives = {
            "PASS_MIN_DAYS": "7",
            "PASS_MAX_DAYS": "90",
            "PASS_WARN_DAYS": "7",
            "UMASK": "027",
            "SHA_CRYPT_MIN_ROUNDS": "5000",
            "SHA_CRYPT_MAX_ROUNDS": "10000"
        }
        
        with open(login_defs_path, "a") as f:
            f.write("\n# Hardening Directives Added by Script\n")
            for key, val in directives.items():
                if key not in content:
                    f.write(f"{key}\t{val}\n")

    with open("/etc/security/pwquality.conf", "w") as f:
        f.write("minlen = 12\ndcredit = -1\nucredit = -1\nlcredit = -1\nocredit = -1\nminclass = 3\n")

    with open("/etc/pam.d/common-password", "r+") as f:
        content = f.read()
        if "pam_pwhistory.so" not in content:
            f.write("\npassword required pam_pwhistory.so remember=13 use_authtok\n")

    run_cmd(["chmod", "700", "/etc/crontab"])
    run_cmd("chmod 700 /etc/cron.d /etc/cron.daily /etc/cron.hourly /etc/cron.weekly /etc/cron.monthly", shell=True)

def paso_2_banners():
    print("\n=== [2] Configuración de Banners Legales ===")
    banner_text = "Authorized uses only. All activity may be monitored and reported.\n"
    with open("/etc/issue.net", "w") as f:
        f.write(banner_text)
    with open("/etc/issue", "w") as f:
        f.write(banner_text)

def paso_3_kernel():
    print("\n=== [3] Ajustando Directivas de Kernel (sysctl) ===")
    sysctl_hardened = """
dev.tty.ldisc_autoload = 0
fs.protected_fifos = 2
kernel.dmesg_restrict = 1
kernel.kptr_restrict = 2
kernel.sysrq = 0
kernel.unprivileged_bpf_disabled = 1
kernel.yama.ptrace_scope = 1
net.core.bpf_jit_harden = 2
fs.protected_hardlinks = 1
fs.protected_symlinks = 1
kernel.randomize_va_space = 2
net.ipv4.conf.all.log_martians = 1
net.ipv4.conf.all.rp_filter = 1
net.ipv4.conf.all.send_redirects = 0
net.ipv4.conf.all.accept_redirects = 0
net.ipv4.conf.default.accept_redirects = 0
net.ipv4.conf.all.secure_redirects = 0
net.ipv4.conf.default.secure_redirects = 0
net.ipv4.conf.default.log_martians = 1
net.ipv6.conf.all.accept_redirects = 0
net.ipv6.conf.default.accept_redirects = 0
net.ipv4.tcp_syncookies = 1
net.ipv4.tcp_synack_retries = 5
net.ipv4.tcp_rfc1337 = 1
net.ipv4.icmp_echo_ignore_broadcasts = 1
net.ipv4.icmp_ignore_bogus_error_responses = 1
"""
    with open("/etc/sysctl.conf", "a") as f:
        f.write(sysctl_hardened)
    run_cmd(["sysctl", "-p"])

def paso_4_eliminar_servicios():
    print("\n=== [4] Eliminando Servicios Inseguros ===")
    run_cmd(["apt", "remove", "rsh-client", "atftpd", "tftp", "-y"])
    run_cmd(["apt", "autoremove", "-y"])

def paso_5_auditoria():
    print("\n=== [5] Auditoría Avanzada y Logs ===")
    # rkhunter y chkrootkit recomiendan un servidor de correo (postfix en Ubuntu y Debian): sin respuesta
    # previa, su pregunta de instalacion se quedaria esperando sin verse. Solo correo local, sin puerto 25 abierto
    run_cmd(["debconf-set-selections"], input_data="postfix postfix/main_mailer_type select Local only\n")
    run_cmd(["apt", "install", "apt-listchanges", "debsums", "apt-show-versions", "fail2ban", "aide", "-y"])
    # apt-listbugs consulta el gestor de fallos de Debian: Ubuntu no lo tiene, y pedirlo en la misma
    # orden haria fallar la instalacion del resto (fail2ban y aide incluidos)
    if not es_ubuntu():
        run_cmd(["apt", "install", "apt-listbugs", "-y"])
    run_cmd(["apt", "install", "acct", "auditd", "sysstat", "rkhunter", "chkrootkit", "needrestart", "-y"])
    
    run_cmd(["sed", "-i", 's/ENABLED="false"/ENABLED="true"/g', "/etc/default/sysstat"])
    run_cmd(["systemctl", "enable", "--now", "auditd"])
    run_cmd(["systemctl", "enable", "--now", "sysstat"])
    
    print("[*] Inyectando set de reglas robustas de supervisión en auditd...")
    run_cmd(["curl", "-fsSL", "https://raw.githubusercontent.com/Neo23x0/auditd/master/audit.rules", "-o", "/etc/audit/rules.d/audit.rules"])
    run_cmd(["systemctl", "restart", "auditd"])

def paso_6_compiladores_y_modulos():
    print("\n=== [6] Robustecimiento de Compiladores y Módulos de Red ===")
    run_cmd("chmod 700 /usr/bin/gcc /usr/bin/g++ /usr/bin/make 2>/dev/null || true", shell=True)
    
    print("[*] Deshabilitando protocolos de red poco comunes (DCCP, SCTP, RDS, TIPC)...")
    uncommon_protocols = "install dccp /bin/true\ninstall sctp /bin/true\ninstall rds /bin/true\ninstall tipc /bin/true\n"
    with open("/etc/modprobe.d/blacklist-uncommon.conf", "w") as f:
        f.write(uncommon_protocols)

def paso_7_cifrado():
    print("\n=== [7] Configuración de Integridad (AIDE) ===")
    aide_conf_dir = "/etc/aide/aide.conf.d"
    if os.path.exists(aide_conf_dir):
        run_cmd("find /etc/aide/aide.conf.d/ -type f -exec sed -i 's/KALI-ROLLING/kali/g' {} +", shell=True)
    
    print("[*] Inicializando base de datos AIDE...")
    run_cmd(["aide", "--init", "--config", "/etc/aide/aide.conf"])
    if os.path.exists("/var/lib/aide/aide.db.new"):
        run_cmd(["mv", "/var/lib/aide/aide.db.new", "/var/lib/aide/aide.db"])

def hay_claves_autorizadas():
    """Si root o algun usuario de /home tiene una clave publica autorizada (fichero no vacio)."""
    candidatos = ["/root/.ssh/authorized_keys"] + glob.glob("/home/*/.ssh/authorized_keys")
    return any(os.path.isfile(ruta) and os.path.getsize(ruta) > 0 for ruta in candidatos)


def paso_8_ssh_hardening():
    print("\n=== [8] Hardening Avanzado de OpenSSH ===")
    if os.path.exists(SSHD_CONFIG) and not os.path.exists("/etc/ssh/sshd_config.bak"):
        run_cmd(["cp", SSHD_CONFIG, "/etc/ssh/sshd_config.bak"])

    ssh_dir = "/root/.ssh"
    if os.path.exists(ssh_dir):
        run_cmd(["chmod", "700", ssh_dir])
        auth_keys = os.path.join(ssh_dir, "authorized_keys")
        if os.path.exists(auth_keys):
            run_cmd(["chmod", "600", auth_keys])

    # Sin ninguna clave autorizada, quitar las contrasenas dejaria el servidor sin acceso
    if hay_claves_autorizadas():
        contrasenas = "no"
    else:
        contrasenas = "yes"
        print("[!] No hay ninguna clave publica autorizada: se mantiene el acceso con contrasena.")
        print("[!] Instala tu clave (docs/infraestructura.md, seccion 5) y vuelve a ejecutar el script.")

    # AllowTcpForwarding local: permite los tuneles -L hacia los paneles de 127.0.0.1 (Uptime Kuma,
    # Mailpit, Grafana), pero no abrir puertos del servidor hacia fuera (-R)
    ssh_conf = (
        f"Port {SSH_PUERTO}\n"
        "PermitRootLogin prohibit-password\n"
        "PubkeyAuthentication yes\n"
        f"PasswordAuthentication {contrasenas}\n"
        "KbdInteractiveAuthentication no\n"
        "PermitEmptyPasswords no\n"
        "MaxAuthTries 3\n"
        "MaxSessions 2\n"
        "ClientAliveInterval 300\n"
        "ClientAliveCountMax 2\n"
        "X11Forwarding no\n"
        "AllowTcpForwarding local\n"
        "AllowAgentForwarding no\n"
        "LogLevel VERBOSE\n"
        "Banner /etc/issue.net\n"
    )

    # El fichero propio en sshd_config.d se carga antes que el resto, asi que sus valores mandan
    # aunque sshd_config o la imagen del proveedor digan otra cosa. Se reescribe en cada ejecucion.
    os.makedirs(os.path.dirname(SSHD_BARHUB), exist_ok=True)
    with open(SSHD_CONFIG) as f:
        principal = f.read()
    if SSHD_INCLUDE not in principal:
        with open(SSHD_CONFIG, "w") as f:
            f.write(SSHD_INCLUDE + "\n" + principal)
    with open(SSHD_BARHUB, "w") as f:
        f.write(ssh_conf)
    os.chmod(SSHD_BARHUB, 0o600)

    if run_cmd(["sshd", "-t"]) is None:
        print("[-] La configuracion de SSH no es valida: se quita la de BarHub y no se reinicia SSH.")
        os.remove(SSHD_BARHUB)
        return
    reiniciar_ssh()
    if ssh_escucha_en(SSH_PUERTO):
        print(f"[+] SSH escucha en el puerto {SSH_PUERTO}. Prueba a entrar por el desde otra terminal antes de cerrar esta.")
    else:
        print(f"[!] SSH no escucha en el puerto {SSH_PUERTO}: el cortafuegos dejara tambien el 22 abierto.")

def reiniciar_ssh():
    """Reinicia SSH para que coja el puerto nuevo. En Ubuntu 22.10 y posteriores lo abre ssh.socket
    (activacion por socket): el puerto sale de sshd_config al recargar systemd, y lo que hay que
    reiniciar es el socket. Las sesiones abiertas no se cortan (KillMode=process)."""
    run_cmd(["systemctl", "daemon-reload"])
    socket_activo = subprocess.run(["systemctl", "is-active", "--quiet", "ssh.socket"], check=False).returncode == 0
    if socket_activo:
        run_cmd(["systemctl", "stop", "ssh.service"])
        run_cmd(["systemctl", "restart", "ssh.socket"])
    else:
        run_cmd(["systemctl", "restart", "ssh"])

def ssh_escucha_en(puerto):
    """Si algun proceso (sshd o systemd, con ssh.socket) escucha en ese puerto TCP."""
    salida = run_cmd(["ss", "-Htln", f"sport = :{puerto}"])
    return bool(salida and salida.strip())

def paso_9_red():
    print("\n=== [9] Control de Acceso por Red (Fail2ban) ===")
    if os.path.exists("/etc/fail2ban/jail.conf"):
        run_cmd(["cp", "/etc/fail2ban/jail.conf", "/etc/fail2ban/jail.local"])
        run_cmd(["systemctl", "restart", "fail2ban"])

def paso_10_firewall():
    print("\n=== [10] Firewall Local (iptables y Netfilter - Compatible con Docker) ===")
    run_cmd(["debconf-set-selections"], input_data="iptables-persistent iptables-persistent/v4save boolean true\n")
    run_cmd(["debconf-set-selections"], input_data="iptables-persistent iptables-persistent/v6save boolean true\n")
        
    apt_env = {
        "DEBIAN_FRONTEND": "noninteractive",
        "DEBCONF_NONINTERACTIVE_SEEN": "true"
    }
    run_cmd(
        ["apt", "-y", "-o", "Dpkg::Options::=--force-confdef", "-o", "Dpkg::Options::=--force-confold", "install", "iptables-persistent", "netfilter-persistent", "apparmor-profiles", "apparmor-utils"], 
        env=apt_env
    )
        
    print("[*] Entrada: solo SSH, HTTP y HTTPS; el resto se descarta (IPv4 e IPv6)")
    # FORWARD, NAT y las cadenas de Docker no se tocan: los puertos que publica Docker (Caddy) pasan
    # por FORWARD, y Docker ya pone su politica. Solo se rehace INPUT, que es el trafico al propio servidor.
    for programa, icmp in (("iptables", None), ("ip6tables", ["-p", "ipv6-icmp", "-j", "ACCEPT"])):
        # Primero ACCEPT y vaciar, para que al repetir el script la sesion SSH no se corte mientras
        # se rehacen las reglas; la politica DROP va al final
        if run_cmd([programa, "-P", "INPUT", "ACCEPT"]) is None:
            print(f"[!] {programa} no disponible: se omite.")
            continue
        reglas = [["-F", "INPUT"]] + [["-A", "INPUT", *regla] for regla in REGLAS_ENTRADA]
        if not ssh_escucha_en(SSH_PUERTO):
            # Si SSH no ha cambiado de puerto, cerrar el 22 dejaria fuera a cualquier sesion nueva
            print(f"[!] SSH no escucha en {SSH_PUERTO}: se deja tambien el 22 abierto en {programa}.")
            reglas.append(["-A", "INPUT", "-p", "tcp", "--dport", "22", "-m", "conntrack", "--ctstate", "NEW", "-j", "ACCEPT"])
        if icmp:
            # IPv6 necesita ICMPv6 para descubrir vecinos y rutas
            reglas.append(["-A", "INPUT", *icmp])
        # Sin todas las reglas de entrada (SSH incluido), la politica DROP podria dejar el servidor sin acceso
        if all(run_cmd([programa, *regla]) is not None for regla in reglas):
            run_cmd([programa, "-P", "INPUT", "DROP"])
        else:
            print(f"[-] Fallo alguna regla de {programa}: INPUT se queda en ACCEPT. Revisalo antes de repetir el paso.")

    run_cmd(["netfilter-persistent", "save"])

def main():
    check_root()
    # La salida de cada orden se recoge para mostrarla despues: una pregunta de apt o de debconf no
    # se veria y el script se quedaria parado. Sin preguntas, se usan los valores por defecto, y
    # needrestart solo lista los servicios que habria que reiniciar (no reinicia Docker por su cuenta)
    os.environ["DEBIAN_FRONTEND"] = "noninteractive"
    os.environ["NEEDRESTART_MODE"] = "l"
    print(SEPARADOR)
    print("[*] Iniciando Script de Hardening (Docker Compatible)")
    print(SEPARADOR)
    paso_0_preparacion()
    paso_1_usuarios_y_permisos()
    paso_2_banners()
    paso_3_kernel()
    paso_4_eliminar_servicios()
    paso_5_auditoria()
    paso_6_compiladores_y_modulos()
    paso_7_cifrado()
    paso_8_ssh_hardening()
    paso_9_red()
    paso_10_firewall()
    print("\n==================================================")
    print("[✓] Hardening completado con éxito.")
    print(SEPARADOR)

if __name__ == "__main__":
    main()