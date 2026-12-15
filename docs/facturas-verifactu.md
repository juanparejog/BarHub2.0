# Facturas VERI*FACTU

Cómo hace BarHub las facturas de cada venta con el registro que pide el Reglamento de sistemas de facturación (RD 1007/2023) y la Orden HAC/1177/2024, qué queda guardado y cómo se envían a la AEAT. La referencia de la API está en [backend](backend.md#320-facturas--facturas).

## 1. Cuándo se hace una factura

La función **Facturas VERI\*FACTU** se enciende en los ajustes del local (apagada de serie). Necesita la caja de BarHub, el titular y un NIF sin erratas (se comprueba la letra o el dígito de control). Si las facturas las hace el TPV del bar, se deja apagada.

| Qué pasa con el pedido | Qué registro se genera |
| :--- | :--- |
| Se cobra (con tarjeta al pedir, en efectivo o con el datáfono al cobrar, o al cobrar la cuenta de la mesa) | **Factura simplificada** (`F2`), serie `T` y el año: `T2026-000001` |
| Se cancela un pedido cobrado y se devuelve el dinero, o se devuelve entero desde el panel de Stripe | **Rectificativa** (`R5`) por la diferencia, serie `R`: `R2026-000001`, con los importes en negativo y la factura que corrige |
| Se deshace un cobro en efectivo apuntado por error | **Anulación** de la factura. Si se vuelve a cobrar, sale otra con otro número |

Una factura por pedido: la cuenta de una mesa con tres pedidos lleva tres facturas. Un pedido de más de 3.000 € (IVA incluido) no admite factura simplificada: BarHub no la hace y lo deja en el log; esa factura, completa y con los datos del cliente, se hace aparte. Las facturas que ya existen siguen ahí aunque se apague la función, y sus rectificativas y anulaciones se siguen haciendo.

Los precios de la carta llevan el IVA incluido. Todo va al 10 % de la hostelería (`APP_FACTURAS_TIPO_IVA`); la base se calcula a partir del total y la cuota es la diferencia, así que base más cuota da siempre el total.

## 2. Qué lleva la factura

La factura simplificada (RD 1619/2012, art. 7) sale en el formato del ticket (80 mm) y en español:

- Nombre y dirección del local, titular y NIF del emisor.
- «FACTURA SIMPLIFICADA» o «FACTURA RECTIFICATIVA» (con la que corrige), y «ANULADA» si lo está.
- Número, fecha y hora, y el número del pedido.
- Lo vendido con su importe, la base imponible, el tipo y la cuota del IVA, y el total.
- El **QR tributario** (35 mm, corrección de errores M) con la dirección de cotejo de la AEAT: `ValidarQR?nif=...&numserie=...&fecha=dd-mm-aaaa&importe=...`, y debajo la leyenda **VERI\*FACTU**.

Quién la ve:

- El cliente que paga con tarjeta la descarga en el aviso del pedido hecho («Descargar ticket»). Con las facturas encendidas, el ticket de un pedido sin cobrar dice «RESUMEN DEL PEDIDO · La factura se entrega al pagar».
- El personal la reimprime desde **Facturas** (`/empleado/facturas`), el libro de registros del más nuevo al más antiguo.

## 3. La cadena de registros

Cada factura, rectificativa y anulación es un **registro de facturación** (tabla `registros_facturacion`) que no se cambia ni se borra. Cada uno lleva la **huella** (SHA-256) de sus datos y de la huella del anterior, así que tocar o quitar uno rompe la cadena desde ahí.

- La huella se calcula como dice la AEAT («Detalle de las especificaciones técnicas para generación de la huella», v0.1.2): los campos en su orden como `Campo=valor` unidos con `&`, las fechas como `dd-mm-aaaa`, los importes con punto y dos decimales, la hora de generación con su huso (`2026-12-15T21:30:05+01:00`) y el resultado en hexadecimal en mayúsculas. Los tests lo comprueban con los tres ejemplos oficiales.
- Los registros se generan de uno en uno: la fila de `cadena_facturas` se bloquea mientras tanto, para que dos cobros a la vez no tomen la misma huella anterior ni el mismo número. La numeración es correlativa por serie (`contadores_facturas`).
- **Comprobar la cadena** (botón del administrador en Facturas, `GET /api/facturas/cadena`) recalcula todas las huellas y dice el primer registro que no cuadra.

## 4. El envío a la AEAT

BarHub funciona **solo como VERI\*FACTU**: cada registro se envía solo a la AEAT, en el orden de la cadena, por el servicio web de remisión voluntaria (SOAP, esquemas `SuministroLR.xsd` y `SuministroInformacion.xsd` versión 1.0). Los tests comprueban el mensaje con un servicio simulado, y el XML que genera se ha validado con los esquemas oficiales.

| Entorno (`APP_FACTURAS_ENTORNO`) | Adónde va el envío | Adónde lleva el QR |
| :--- | :--- | :--- |
| `pruebas` (de serie) | `https://prewww1.aeat.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP` | `prewww2.aeat.es` |
| `real` | `https://www1.agenciatributaria.gob.es/wlpl/TIKE-CONT/ws/SistemaFacturacion/VerifactuSOAP` | `www2.agenciatributaria.gob.es` |

Con un **certificado de sello** (el de una empresa, no el de una persona), la dirección es la de `www10` (`prewww10.aeat.es` en pruebas): se pone entera en `APP_FACTURAS_ENVIO_URL`.

### 4.1 Qué hace falta

- **El certificado electrónico** del titular del local (o de quien tenga su apoderamiento), en PKCS#12 con su clave privada: el `.p12`/`.pfx` que exporta el navegador o la FNMT. Va en `infra/docker/certificados/<BAR_PREFIJO>/certificado.p12` (`barhub` en el bar principal, `barhub-NOMBRE` en uno de `bar.sh`), que el contenedor ve en solo lectura. Su clave, en `APP_FACTURAS_CERTIFICADO_CLAVE`. Ni el fichero ni la clave se suben al repositorio.
- **Los datos del fabricante** (`APP_FACTURAS_FABRICANTE_NOMBRE` y `_NIF`): van en cada registro (bloque `SistemaInformatico`) junto con el nombre `BarHub`, el código `BH`, la versión y el número de instalación, que BarHub genera la primera vez y no cambia.

Sin cualquiera de las dos cosas no se envía nada: los registros esperan (no se pierden) y la página **Facturas** dice qué falta. El cobro y las facturas siguen funcionando.

Preparar el certificado en el servidor (el usuario del contenedor tiene que poder leerlo):

```bash
cd ~/BarHub2.0/infra/docker
mkdir -p certificados/barhub && cp /ruta/al/certificado.p12 certificados/barhub/certificado.p12
sudo chown "$(docker exec barhub-backend id -u)" certificados/barhub/certificado.p12
chmod 400 certificados/barhub/certificado.p12
```

Al renovar el certificado basta con cambiar el fichero (y la clave, si cambia, con un reinicio del backend): se vuelve a leer en el siguiente envío. La página avisa 30 días antes de que caduque.

### 4.2 Cómo se envía

- Cada 30 segundos se mira si hay registros esperando. Se envían hasta **1.000** de una vez y, después de cada envío, se espera lo que diga la AEAT en la respuesta (`TiempoEsperaEnvio`, 60 s de serie), salvo que ya haya 1.000 esperando. La espera se guarda en la base de datos (`envio_aeat`), así que un reinicio no la salta.
- Un envío lleva los registros de un solo NIF: si el local cambia de titular, los del NIF nuevo van en el siguiente.
- **Sin respuesta** (la AEAT o la conexión caídas, un error 5xx, un SOAP Fault): los mismos registros siguen pendientes y se reintentan cada vez más espaciados (1, 2, 4… minutos, hasta una hora). Mientras dure, el envío lleva la marca de `Incidencia`. Se puede seguir cobrando: los registros salen en cuanto vuelva.
- **Con respuesta**, cada registro queda **Enviada** (con el CSV del envío), **Con errores** (la AEAT lo guarda pero avisa de un dato) o **Rechazada**. Un registro que la AEAT ya tenía (se envió y se perdió la respuesta) sale como duplicado y se da por enviado.

### 4.3 Subsanar

Un registro rechazado no se reenvía tal cual: la página **Facturas** lo pone en rojo con el código y el motivo de la AEAT. Se corrige el dato (casi siempre el nombre del titular en los ajustes, que tiene que coincidir con el del NIF en Hacienda) y se pulsa **Subsanar**: BarHub genera otro registro de la **misma factura** (mismo número y fecha) con el nombre del titular de ahora, nuevo en la cadena con su propia huella, y lo envía solo. El original no se toca.

| Lo que se subsana | Cómo va el registro nuevo |
| :--- | :--- |
| Alta rechazada | `Subsanacion=S`, `RechazoPrevio=X` (la factura no está en la AEAT) |
| Alta aceptada con errores | `Subsanacion=S` |
| Anulación rechazada | Otra anulación con `RechazoPrevio=S` |

Una anulación de una factura cuyas altas se rechazaron todas va con `SinRegistroPrevio=S`, y esa alta ya no hace falta subsanarla.

Lo que se rechaza, lo que no se puede enviar y los fallos seguidos salen en el log como error, y el SOC lo avisa (alerta `FacturasSinLlegarAHacienda`).

### 4.4 La declaración responsable

Quien fabrica un sistema de facturación firma una **declaración responsable** por cada versión (art. 13 del RD 1007/2023), que tiene que poder verse dentro del propio sistema y dársele al cliente al venderlo. En BarHub está en **Facturas → Declaración responsable** (`/empleado/facturas/declaracion`), con los datos del fabricante de la configuración (`APP_FACTURAS_FABRICANTE_*` y `APP_FACTURAS_DECLARACION_*`); la segunda copia, para entregar firmada, es [declaración responsable](declaracion-responsable.md). Cuando cambie la forma de facturar, se sube `SistemaInformatico.VERSION` y se firma otra.

### 4.5 Antes de encenderlo en un bar real

1. Probarlo en el entorno de **pruebas** de la AEAT con un certificado real (los registros de pruebas no tienen efectos): cobrar, devolver y anular, y comprobar en la página que todo queda **Enviada** y que el QR lleva a la factura en `prewww2`.
2. Firmar la declaración responsable de la versión.
3. En el bar: su certificado, `APP_FACTURAS_ENTORNO=real`, y encender **Facturas VERI\*FACTU** en los ajustes.

Fechas: el Real Decreto-ley 43/2026 deja el 6 de octubre de 2028 como fecha única para los obligados a usar un sistema así. Los programas que se venden tienen que cumplir el reglamento ya, con la declaración responsable de quien los fabrica.

## 5. Variables

| Variable | Para qué |
| :--- | :--- |
| `APP_FACTURAS_TIPO_IVA` | Tipo de IVA de las facturas, en %. 10 de serie |
| `APP_FACTURAS_ENTORNO` | `pruebas` de serie: el envío y el QR van a los servidores de pruebas de la AEAT. `real`, a los de verdad |
| `APP_FACTURAS_CERTIFICADO_CLAVE` | Clave del certificado `certificado.p12` del local |
| `APP_FACTURAS_ENVIO_URL` | Vacía: la del entorno. Solo para un certificado de sello (`www10`) |
| `APP_FACTURAS_FABRICANTE_NOMBRE`, `_NIF`, `_DIRECCION` | Quién fabrica BarHub: van en cada envío y en la declaración responsable. Iguales en todos los bares (`bar.sh alta` los copia del principal) |
| `APP_FACTURAS_DECLARACION_LUGAR`, `_FECHA` | Dónde y cuándo se firmó la declaración responsable de esta versión |
