# Correo real (SMTP)

Cómo poner en producción el correo de BarHub para que lleguen a la bandeja de entrada, y no a «correo no deseado», la confirmación de las cuentas, la recuperación de la contraseña, el cambio de correo y los avisos. En local los correos se quedan en Mailpit (`http://localhost:8025`), que los captura y no entrega ninguno.

## 1. Qué hace falta

- **Un dominio propio** del que salgan los correos (`no-responder@barpepe.es`). Con un subdominio de DuckDNS no se puede: DuckDNS solo deja un registro TXT y hacen falta varios (SPF, DKIM y DMARC). Cada bar usa el suyo.
- **Un servidor SMTP** que deje enviar desde ese dominio: el correo del proveedor del dominio o del hosting (OVHcloud incluido) o un servicio de envío (Brevo, Mailjet, Amazon SES y similares). Con unos pocos correos al día basta el plan más pequeño de cualquiera.
- Que el SMTP vaya **cifrado**: STARTTLS en el puerto 587 o TLS directo en el 465. El 25 no se usa (muchos proveedores, OVHcloud entre ellos, lo cierran hacia fuera).

## 2. El dominio: SPF, DKIM y DMARC

Son registros DNS que dicen quién puede enviar en nombre del dominio. Sin ellos, Gmail y Outlook mandan los correos a no deseado o los rechazan. El proveedor del SMTP da los valores exactos al dar de alta el dominio; se ponen en el panel DNS de quien gestione el dominio:

| Registro | Nombre | Ejemplo de valor | Para qué |
| :--- | :--- | :--- | :--- |
| SPF (`TXT`) | `@` (el dominio) | `v=spf1 include:<el del proveedor> ~all` | Qué servidores pueden enviar. Solo puede haber **uno**: si ya hay otro (el del correo de la oficina), se juntan los `include:` en él |
| DKIM (`TXT` o `CNAME`) | El que diga el proveedor (`<selector>._domainkey`) | La clave pública que da el proveedor | Firma cada correo: prueba que no se ha cambiado por el camino |
| DMARC (`TXT`) | `_dmarc` | `v=DMARC1; p=none; rua=mailto:dmarc@barpepe.es` | Qué hacer con lo que no pase SPF ni DKIM. Se empieza con `p=none` y, cuando los informes salgan bien, `p=quarantine` |

Los cambios de DNS tardan de minutos a unas horas en verse.

## 3. El servidor

En el `.env` del bar (`infra/docker/.env` o `infra/bares/NOMBRE.env`), con `nano`:

```
MAIL_HOST=smtp.tu-proveedor.com
MAIL_PORT=587
MAIL_USERNAME=usuario
MAIL_PASSWORD=clave
MAIL_STARTTLS=true
APP_CORREO_REMITENTE=Bar Pepe <no-responder@barpepe.es>
```

Con el puerto 465, `MAIL_SSL=true` en lugar de `MAIL_STARTTLS`. Con `MAIL_STARTTLS=true` la conexión no puede seguir sin cifrar aunque el servidor no ofrezca STARTTLS. El remitente tiene que ser una dirección del dominio verificado en el proveedor.

Después, `docker compose up -d backend` (o `infra/bares/bar.sh NOMBRE up -d`). Si el SMTP no contesta, cada envío se deja a los 10 segundos, y el fallo sale en el log como error (y el SOC lo avisa).

Al arrancar, si la web va por `https://` y los correos siguen yendo a Mailpit, o el SMTP va sin cifrar, el backend lo avisa en el log («Correo: …»).

## 4. Comprobarlo

1. **Admin → Ajustes del local → Correo** dice por qué servidor salen los correos, o que se quedan en Mailpit.
2. **Enviarme un correo de prueba** manda un correo a la dirección del administrador y espera al servidor: si no lo acepta, enseña el motivo (`535 Authentication failed` es usuario o clave). Una prueba cada 30 segundos (`POST /api/correo/prueba`).
3. Si llega a «correo no deseado», faltan o están mal SPF, DKIM o DMARC. En Gmail, **Mostrar original** dice `PASS` o `FAIL` para cada uno.

## 5. Los avisos del SOC

El SOC envía sus alertas con su propio SMTP (`SOC_SMTP_*`, ver [`seguridad/soc/README.md`](../seguridad/soc/README.md)). Puede ser el mismo proveedor y el mismo dominio: `soc.py comprobar` avisa si va sin TLS.
