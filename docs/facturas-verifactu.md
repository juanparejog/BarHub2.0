# Facturas VERI*FACTU

Cómo hace BarHub las facturas de cada venta con el registro que pide el Reglamento de sistemas de facturación (RD 1007/2023) y la Orden HAC/1177/2024, qué queda guardado y qué falta para enviarlas a la AEAT. La referencia de la API está en [backend](backend.md#320-facturas--facturas).

## 1. Cuándo se hace una factura

La función **Facturas VERI\*FACTU** se enciende en los ajustes del local (apagada de serie). Necesita la caja de BarHub, el titular y un NIF sin erratas (se comprueba la letra o el dígito de control). Si las facturas las hace el TPV del bar, se deja apagada.

| Qué pasa con el pedido | Qué registro se genera |
| :--- | :--- |
| Se cobra (con tarjeta al pedir, en efectivo o con el datáfono al cobrar, o al cobrar la cuenta de la mesa) | **Factura simplificada** (`F2`), serie `T` y el año: `T2026-000001` |
| Se cancela un pedido cobrado y se devuelve el dinero, o se devuelve entero desde el panel de Stripe | **Rectificativa** (`R5`) por la diferencia, serie `R`: `R2026-000001`, con los importes en negativo y la factura que corrige |
| Se deshace un cobro en efectivo apuntado por error | **Anulación** de la factura. Si se vuelve a cobrar, sale otra con otro número |

Una factura por pedido: la cuenta de una mesa con tres pedidos lleva tres facturas. Las facturas que ya existen siguen ahí aunque se apague la función, y sus rectificativas y anulaciones se siguen haciendo.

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

## 4. Lo que falta: el envío a la AEAT

Los registros se guardan con el estado de envío `PENDIENTE`. **Hasta que llegue el envío a la AEAT, no hay que encender las facturas en un bar real**: el QR lleva al servidor de pruebas de la AEAT (`APP_FACTURAS_ENTORNO=pruebas`) y allí no aparecerán, porque nadie las ha enviado. El envío, con su cola de reintentos, el certificado del bar y la declaración responsable del fabricante, es el siguiente paso.

Fechas: el Real Decreto-ley 43/2026 deja el 6 de octubre de 2028 como fecha única para los obligados a usar un sistema así. Los programas que se venden tienen que cumplir el reglamento ya, con la declaración responsable de quien los fabrica.

## 5. Variables

| Variable | Para qué |
| :--- | :--- |
| `APP_FACTURAS_TIPO_IVA` | Tipo de IVA de las facturas, en %. 10 de serie |
| `APP_FACTURAS_ENTORNO` | `pruebas` de serie: el QR lleva al servidor de pruebas de la AEAT (`prewww2.aeat.es`). `real`, a la sede (`www2.agenciatributaria.gob.es`) |
