# Declaración responsable de BarHub

Modelo de la declaración responsable del sistema informático de facturación (art. 13 del Reglamento aprobado por el RD 1007/2023 y Orden HAC/1177/2024), con la estructura de los ejemplos de la AEAT. Es la copia que se entrega **firmada** a cada cliente al venderle BarHub y la que se guarda fuera del sistema; la otra está dentro de la aplicación, en **Facturas → Declaración responsable**, con los mismos datos (los de `APP_FACTURAS_FABRICANTE_*` y `APP_FACTURAS_DECLARACION_*`). Ver [facturas VERI\*FACTU](facturas-verifactu.md#44-la-declaración-responsable).

Hay una por versión: cuando cambie la forma de facturar, se sube `SistemaInformatico.VERSION` en el backend, se firma otra y se guarda la anterior en el historial de abajo. Antes de firmar la primera, conviene que la revise un asesor fiscal: declarar que un sistema cumple cuando no lo hace se sanciona.

---

**Declaración responsable del sistema informático de facturación**

La persona productora del sistema informático de facturación que se describe a continuación declara, bajo su responsabilidad, lo siguiente:

| | |
| :--- | :--- |
| a) Nombre del sistema informático | BarHub |
| b) Código identificador del sistema | BH |
| c) Versión | 2.3.0 |
| d) Componentes y funciones | Aplicación web de gestión de bares y restaurantes: un servidor (Java y base de datos MariaDB) que se instala en un servidor propio de cada local, y un cliente web para el personal y la clientela. No necesita hardware específico. Hace facturas simplificadas de los pedidos cobrados, rectificativas de las devoluciones y anulaciones de los cobros deshechos; genera para cada una su registro de facturación encadenado con la huella del anterior, en la misma transacción que el cobro, y lo remite a la Agencia Tributaria. Cada instalación factura para un solo obligado tributario. |
| e) Solo puede funcionar como VERI\*FACTU | Sí |
| f) Lo pueden usar varios obligados tributarios | No |
| g) Tipos de firma | No aplica: al funcionar solo como VERI\*FACTU, los registros se remiten a la Agencia Tributaria con certificado electrónico cualificado y no se firman aparte. |
| h) Nombre y apellidos de la persona productora | ________________________ |
| i) NIF | ________________________ |
| j) Dirección postal completa | ________________________ |

k) Que este sistema informático, en la versión indicada, cumple con lo dispuesto en el artículo 29.2.j) de la Ley 58/2003, de 17 de diciembre, General Tributaria, en el Reglamento que establece los requisitos que deben adoptar los sistemas y programas informáticos o electrónicos que soporten los procesos de facturación de empresarios y profesionales, y la estandarización de formatos de los registros de facturación, aprobado por el Real Decreto 1007/2023, de 5 de diciembre, en la Orden HAC/1177/2024, de 17 de octubre, y en las especificaciones que la completan publicadas en la sede electrónica de la Agencia Tributaria.

l) Suscrita en ________________, a ____ de ______________ de ______.

Firma:

---

## Anexo: cómo cumple las especificaciones

- **Integridad e inalterabilidad.** Cada registro lleva la huella SHA-256 de sus datos y de la del anterior (formato de la AEAT); no se cambia ni se borra, y una corrección es siempre un registro nuevo. El registro se guarda en la misma transacción que el cobro: si no se puede generar, el cobro tampoco queda.
- **Trazabilidad.** Los registros se generan de uno en uno con la cadena bloqueada, con numeración correlativa por serie y una hora de generación que nunca va hacia atrás.
- **Remisión.** Se envían solos a la AEAT en el orden de la cadena, respetando el control de flujo del servicio, con reintentos ante caídas y subsanación de los rechazos.
- **Factura.** Cada factura lleva el QR tributario y la leyenda «VERI\*FACTU».
- **Comprobación.** El administrador puede recalcular la cadena entera desde la aplicación.

## Historial

| Versión | Fecha de la declaración |
| :--- | :--- |
| 2.3.0 | (pendiente de firmar) |
