# Base de datos

Base de datos relacional **MariaDB** con el negocio del bar (usuarios y roles, mesas, carta, pedidos y caja); desde la 2.1, la seguridad de las cuentas (sesiones, enlaces del correo, verificación en dos pasos), el registro de jornada y el registro de auditoría; y, en la 2.2, los ajustes del local, las cuentas de las mesas, el stock, los ingredientes, los proveedores, la pausa de los pedidos y el plano del local.

<p align="center">
  <img src="img/modeloer.png" alt="Modelo entidad-relación de la versión 2.0" width="720">
</p>

La imagen es el modelo original de la 2.0. El diagrama de la sección 1 ya incluye las tablas de la 2.1 y la 2.2.

## Índice

1. [Diagrama de relaciones](#1-diagrama-de-relaciones)
2. [Tablas del negocio](#2-tablas-del-negocio)
3. [Tablas de cuentas y seguridad](#3-tablas-de-cuentas-y-seguridad)
4. [Relaciones y cardinalidad](#4-relaciones-y-cardinalidad)
5. [Enumerados](#5-enumerados)
6. [Decisiones de diseño y puntos a revisar](#6-decisiones-de-diseño-y-puntos-a-revisar)

---

## 1. Diagrama de relaciones

```mermaid
erDiagram
    users ||--o{ user_roles : tiene
    roles ||--o{ user_roles : asigna
    users |o--o{ pedidos : realiza
    mesas |o--o{ pedidos : recibe
    mesas ||--o{ cuentas : "abre"
    zonas |o--o{ mesas : coloca
    zonas ||--o{ elementos_plano : tiene
    cuentas |o--o{ pedidos : suma
    pedidos ||--|{ detalles_pedidos : contiene
    productos ||--o{ detalles_pedidos : "aparece en"
    productos ||--o{ producto_alergenos : lleva
    productos ||--o{ producto_ingredientes : tiene
    ingredientes ||--o{ producto_ingredientes : "aparece en"
    proveedores |o--o{ ingredientes : "se le pide"
    proveedores |o--o{ productos : "se le pide"
    users ||--o{ caja : "abre / cierra"
    users ||--o{ turnos : trabaja
    users ||--o{ sesiones : abre
    users ||--o{ tokens_correo : recibe
    users ||--o| segundo_factor : configura
    users ||--o{ codigos_recuperacion : guarda
    users |o--o{ auditoria : "aparece en"
    pedidos |o--o{ registros_facturacion : factura
```

`turnos`, `sesiones`, `tokens_correo`, `segundo_factor`, `codigos_recuperacion` y `auditoria` guardan el id del usuario (`id_user`) sin clave foránea: así una cuenta se anonimiza sin perder el historial, y el registro de auditoría conserva las entradas de cuentas que ya no existen.

## 2. Tablas del negocio

### `users` · Usuarios
Clientes, empleados y administradores.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `username` | `varchar(50)`, único | Nombre de usuario |
| `email` | `varchar(150)`, único | Correo electrónico |
| `email_verificado` | `bit` | Si ha abierto el enlace de confirmación |
| `password` | `varchar(60)` | Hash BCrypt de la contraseña |
| `nombre`, `apellido1`, `apellido2` | `varchar(50)` | Datos personales |
| `telefono` | `varchar(20)` | Contacto |
| `imagen` | `text` | Nombre del archivo de la foto de perfil (`usuario-{id}-{sufijo}.ext`) |
| `calle` | `varchar(150)` | Dirección |
| `casa_num`, `piso_num`, `portal_num` | `varchar(20)` | Dirección |
| `puerta` | `varchar(10)` | Dirección |
| `codigo_postal` | `varchar(10)` | Dirección |
| `urbanizacion_nombre` | `varchar(100)` | Dirección |
| `tipo_vivienda` | `tinyint` | Piso, urbanización o casa (por posición) |
| `instrucciones_entrega` | `text` | Notas para el repartidor |
| `eliminado_en` | `datetime(6)` | Cuándo se eliminó (anonimizó) la cuenta; `null` si está activa |
| `created_at`, `updated_at` | `datetime(6)` | Alta y última modificación |

### `roles` y `user_roles` · Roles

| Tabla | Campo | Tipo | Descripción |
| :--- | :--- | :--- | :--- |
| `roles` | `id` | `bigint` PK | Identificador |
| `roles` | `name` | `enum` | `ROLE_ADMIN`, `ROLE_EMPLEADO`, `ROLE_CLIENTE`, `ROLE_USER` |
| `roles` | `created_at`, `updated_at` | `datetime(6)` | Alta y última modificación |
| `user_roles` | `user_id`, `role_id` | `bigint` FK | Relación **N:M** entre `users` y `roles` |

`ROLE_USER` existe en el enumerado pero no se asigna: el registro siempre da `ROLE_CLIENTE`, y el personal lo da de alta el administrador.

### `mesas` · Mesas del local

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador; es lo que lleva el QR de la mesa |
| `codigoqr` | `varchar(255)`, único | Código de la mesa |
| `numero` | `int`, único | Número que ven el personal y los clientes («Mesa 7»), del 1 al 999. Las mesas sin número lo reciben al arrancar (`NumerosDeMesa`): el de su id o el siguiente libre |
| `token_qr` | `varchar(255)`, único | Token aleatorio del enlace del QR (`?mesa=ID&t=TOKEN`), que se comprueba en los pedidos en mesa de los clientes. Se crea con la mesa (y al arrancar para las que no lo tienen) y nunca sale en el JSON de la mesa ([seguridad.md](seguridad.md#3-modelo-de-amenazas-básico), amenaza 8) |
| `estado` | `enum` | Solo `DISPONIBLE` o `RESERVADA`. `OCUPADA` no se guarda: se calcula (la mesa tiene una cuenta abierta). Las mesas guardadas como `OCUPADA` pasan a `DISPONIBLE` al arrancar (`EstadoMesasGuardado`) |
| `nota_reserva` | `varchar(40)` | Nota de la reserva («García, 21:30»); solo la ve el personal. Se borra al quitar la reserva |
| `zona_id` | `bigint` FK → `zonas.id`, *nullable* | Zona del plano; sin zona, la mesa está sin colocar |
| `plano_x`, `plano_y` | `int` (`0`) | Casilla de su esquina de arriba a la izquierda, dentro de la zona |
| `plano_ancho`, `plano_alto` | `int` (`2`) | Tamaño en casillas, de 1 a 6 |
| `forma` | `enum` (`CUADRADA`) | Cómo se dibuja: `CUADRADA`, `REDONDA` o `ALARGADA` |
| `giro` | `int` (`0`) | 0 o 90 grados |
| `plazas` | `int` (`4`) | Comensales que caben, de 1 a 30 |
| `created_at`, `updated_at` | `datetime(6)` | Alta y última modificación |

### `zonas` y `elementos_plano` · Plano del local

Con la función **Mapa de mesas**. Se guardan todas a la vez desde el editor (`PUT /plano`).

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `zonas.id` | `bigint` PK | Identificador |
| `zonas.nombre` | `varchar(30)`, único | El que quiera el bar: Planta 1, Terraza 1… |
| `zonas.orden` | `int` | Orden de las pestañas |
| `zonas.ancho`, `zonas.alto` | `int` (`24` y `16`) | Tamaño en casillas, de 6×4 a 40×30 |
| `zonas.tipo` | `enum` (`INTERIOR`) | Cómo se dibuja: `INTERIOR` o `TERRAZA` |
| `elementos_plano.id` | `bigint` PK | Identificador |
| `elementos_plano.zona_id` | `bigint` FK → `zonas.id` | Su zona |
| `elementos_plano.tipo` | `enum` | `BARRA`, `PUERTA`, `PARED` o `COLUMNA` |
| `elementos_plano.x`, `y`, `ancho`, `alto`, `giro` | `int` | Posición y tamaño en casillas, y giro de 0 o 90 |

### `cuentas` · Cuentas de las mesas

La abre el primer pedido en una mesa libre y la cierra el personal cuando todo está servido (o cancelado) y cobrado. Mientras está abierta, la mesa está ocupada y los pedidos en ella se suman a esta cuenta.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `id_mesa` | `bigint` FK → `mesas.id` | Mesa de la cuenta (cambia si se pasa a otra mesa) |
| `abierta_en` | `datetime(6)` | Cuándo se abrió |
| `cerrada_en` | `datetime(6)` | Cuándo se cerró; `null` mientras está abierta |
| `cerrada_por` | `varchar(60)` | Usuario del personal que la cerró |

Índice `idx_cuentas_mesa_abierta` (`id_mesa`, `cerrada_en`) para buscar la cuenta abierta de una mesa.

### `productos` y `producto_alergenos` · Carta

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `nombre` | `varchar(255)`, único | Nombre en español |
| `descripcion` | `varchar(255)` | Descripción en español |
| `nombre_pt`, `nombre_en` | `varchar(100)` | Nombre en portugués e inglés; `null` si no se ha traducido (la carta usa el español) |
| `descripcion_pt`, `descripcion_en` | `varchar(500)` | Descripción en portugués e inglés |
| `precio` | `double` | Precio unitario |
| `tipo_producto` | `enum` | `BEBIDA`, `ENTRANTE`, `TAPA`, `POSTRE` |
| `imagen` | `varchar(255)` | Nombre del archivo de la imagen |
| `alergenos_declarados` | `bit` | Si el bar ya ha indicado sus alérgenos. Sin indicar, la carta dice que se pregunte al personal |
| `created_at`, `updated_at` | `datetime(6)` | Alta y última modificación |

`producto_alergenos` (`producto_id`, `alergeno` `varchar(30)`) guarda los alérgenos de cada producto, de los 14 de declaración obligatoria del Reglamento (UE) 1169/2011. Una lista vacía con `alergenos_declarados = 1` significa que no lleva ninguno.

`ingredientes` es el catálogo de ingredientes del local: `id`, `nombre` (`varchar(40)`, único, en español), `estado` (`varchar(20)`: `DISPONIBLE`, `QUEDA_POCO` o `AGOTADO`; solo cuenta con la función «Ingredientes y proveedores») y `created_at`, `updated_at`. Cada nombre está una vez: la cebolla de la tortilla y la del gazpacho son la misma fila. Con la función, `proveedor_id` (→ `proveedores`, *nullable*) dice a quién se le pide.

`proveedores` guarda a quién le compra el local, para la lista de la compra: `id`, `nombre` (`varchar(60)`, único), `telefono` (`varchar(20)`, *nullable*: el de WhatsApp, solo cifras y `+`), `correo` (`varchar(120)`, *nullable*), `notas` (`varchar(300)`, *nullable*: días de reparto, pedido mínimo) y `created_at`, `updated_at`. `ingredientes.proveedor_id` y `productos.proveedor_id` (*nullable*) apuntan a él; al borrar un proveedor se ponen a `null`. Solo cuentan con la función «Ingredientes y proveedores».

`producto_ingredientes` (`producto_id`, `orden`, `ingrediente_id` → `ingredientes`, `quitable` `bit`) guarda los ingredientes de cada producto en el orden en que salen en la carta. Si `quitable = 1`, el cliente puede pedir el producto sin ese ingrediente; los demás solo se muestran como información. Antes del catálogo guardaba el nombre en `producto_ingredientes.nombre`: al arrancar, `EsquemaIngredientes` pasa esos nombres al catálogo (sin repetir, sin distinguir mayúsculas) y quita la columna.

### `pedidos` · Pedidos y comandas

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `id_user` | `bigint` FK → `users.id`, *nullable* | Quién hizo el pedido; `null` si se hizo sin sesión |
| `id_mesa` | `bigint` FK → `mesas.id`, *nullable* | Mesa (solo pedidos en el local) |
| `id_cuenta` | `bigint` FK → `cuentas.id`, *nullable* | Cuenta de la mesa a la que se suma (solo pedidos en mesa; `null` en los anteriores a las cuentas) |
| `comensal` | `varchar(30)` | Quién de la mesa lo ha pedido, para la cuenta por comensal; `null` es lo de la mesa |
| `comensal_id` | `varchar(40)` | Id aleatorio del navegador de ese comensal, para no mezclar a dos con el mismo nombre. No sale en ningún JSON |
| `tipo_pedido` | `enum` | `MESA`, `RECOGER`, `DOMICILIO` |
| `estado` | `varchar(30)` | `PENDIENTE`, `PREPARADO`, `DE_CAMINO`, `LISTO_PARA_RECOGER`, `SERVIDO`, `CANCELADO`. Las bases creadas antes lo tenían como `enum`: `EsquemaEstadosPedido` lo pasa a `varchar` al arrancar |
| `estado_pago` | `varchar(20)` | `PENDIENTE`, `COMPLETADO`, `RECHAZADO`, `DEVUELTO` (cancelado después de cobrarlo). Igual que `estado` |
| `token_seguimiento` | `varchar(32)` | Token aleatorio del enlace de seguimiento de quien hizo el pedido; nunca sale en los listados del personal. `null` en los pedidos anteriores |
| `motivo_cancelacion` | `varchar(30)` | `AGOTADO`, `CLIENTE_SE_HA_IDO`, `ERROR_AL_PEDIR`, `CANCELADO_POR_EL_CLIENTE` u `OTRO` |
| `nota_cancelacion` | `varchar(140)` | Nota opcional de quien cancela |
| `cancelado_en`, `cancelado_por` | `datetime(6)`, `varchar(60)` | Cuándo y quién (usuario del personal o `cliente`) |
| `metodo_pago` | `varchar(255)` | `EFECTIVO` o `TARJETA`. Un pedido de la cuenta de una mesa cobrado con el datáfono del local queda como `tarjeta` sin `pago_id` |
| `pago_id` | `varchar(100)`, único | Id del pago en Stripe (`pi_...`) de los pedidos con tarjeta. Al ser único, un pago no sirve para dos pedidos |
| `pagado_en` | `datetime(6)` | Cuándo se cobró: con tarjeta, al crearse; en efectivo, al registrar el cobro. La caja reparte las ventas por esta hora. Nula mientras no está cobrado (y en los cobrados antes de la 2.1, que se reparten por `fecha`) |
| `precio_total` | `decimal(10,2)` | Total, calculado en el servidor con los precios de la carta |
| `fecha` | `datetime(6)` | Fecha y hora del pedido |
| `telefono_contacto` | `varchar(255)` | Teléfono de contacto |
| `direccion_envio` | `varchar(255)` | Destino (domicilio) |
| `codigo_postal` | `varchar(5)` | Código postal de la entrega a domicilio, comprobado con la zona de reparto del local; `null` en los demás y en los anteriores |
| `hora_estimada` | `datetime(6)` | Hora de Madrid a la que debería estar listo (recoger, mesa) o llegar (domicilio), calculada al crearlo con los minutos de su forma de pedir; `null` sin estimación |
| `created_at`, `updated_at` | `datetime(6)` | Alta y última modificación |

### `detalles_pedidos` · Líneas del pedido

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `id_pedido` | `bigint` FK → `pedidos.id` | Pedido |
| `id_producto` | `bigint` FK → `productos.id` | Producto |
| `cantidad` | `int` | Unidades |
| `precio_unitario` | `decimal(10,2)` | Precio en el momento del pedido |
| `sin_ingredientes` | `varchar(900)`, *nullable* | Ingredientes que el cliente pidió quitar, con el nombre que les dio el bar y separados por comas («Cebolla, Pimiento»). Solo los quitables del producto; el precio no cambia |
| `nota` | `varchar(100)`, *nullable* | Nota del cliente para la cocina («poco hecho»), en una sola línea |

### `ritmo_pedidos` · Pausa y minutos de más de cada forma de pedir

Una fila por forma de pedir, que se crea la primera vez que el personal la pausa o le suma minutos. Sin fila, no está en pausa y no tiene minutos de más.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `tipo` | `varchar(20)` PK | `MESA`, `RECOGER` o `DOMICILIO` |
| `pausado` | `bit` | Si los clientes no pueden pedir de esta forma |
| `motivo_pausa` | `varchar(80)` | Lo que lee el cliente («Sin repartidor»); `null` sin motivo |
| `pausa_hasta` | `datetime(6)` | Hora de Madrid a la que se reanuda sola; `null` hasta que la reanude el personal. Pasada, la pausa ya no cuenta |
| `minutos_extra` | `int` | Minutos que se suman al tiempo estimado cuando hay jaleo, de 0 a 120 |
| `cambiado_por`, `cambiado_en` | `varchar(60)`, `datetime(6)` | Quién y cuándo lo cambió por última vez (también en la auditoría) |

### `registros_facturacion` · Facturas y su registro VERI*FACTU

Un registro por factura simplificada (`F2`), rectificativa (`R5`) o anulación, en orden. No se cambia ni se borra: cada uno lleva la huella del anterior ([facturas-verifactu.md](facturas-verifactu.md)). Guarda `pedido_id` sin clave foránea y los datos del emisor y las líneas tal como se facturaron, aunque luego cambien los ajustes o la carta.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Orden en la cadena |
| `tipo_registro` | `varchar(10)` | `ALTA` (factura o rectificativa) o `ANULACION` |
| `nif_emisor`, `nombre_emisor` | `varchar(9)`, `varchar(120)` | Titular y NIF del local al hacer la factura |
| `num_serie` | `varchar(60)` | `T2026-000001` (facturas) o `R2026-000001` (rectificativas); en una anulación, el de la factura anulada |
| `fecha_expedicion` | `date` | Día de la factura (hora de Madrid) |
| `tipo_factura` | `varchar(2)` | `F2` o `R5`; nulo en una anulación |
| `base_imponible`, `tipo_iva`, `cuota_total`, `importe_total` | `decimal` | Desglose del IVA (incluido en los precios); en negativo en una rectificativa |
| `lineas` | `longtext` | Lo vendido: cantidad, descripción e importe por línea |
| `pedido_id` | `bigint` | Pedido facturado |
| `rectificada_num_serie`, `rectificada_fecha` | `varchar(60)`, `date` | En una rectificativa, la factura que corrige |
| `anterior_nif`, `anterior_num_serie`, `anterior_fecha`, `huella_anterior` | | El registro anterior de la cadena (nulos en el primero) |
| `huella` | `varchar(64)` | SHA-256 en mayúsculas de los datos del registro y la huella anterior |
| `fecha_hora_huso` | `varchar(25)` | Hora de generación con su huso, tal como entra en la huella |
| `creado_en` | `datetime(6)` | Cuándo se guardó |
| `subsanacion`, `rechazo_previo` | `bit`, `varchar(1)` | Alta que corrige otra rechazada o aceptada con errores, y la marca `RechazoPrevio` del envío (`X` o `S`) |
| `estado_envio` | `varchar(20)` | `PENDIENTE`, `ACEPTADO`, `ACEPTADO_CON_ERRORES` o `RECHAZADO` |
| `intentos_envio`, `enviado_en`, `csv` | `int`, `datetime(6)`, `varchar(30)` | Envíos fallidos sin respuesta, cuándo contestó la AEAT y el CSV del envío |
| `codigo_error`, `descripcion_error` | `int`, `varchar(1500)` | Lo que dijo la AEAT de un registro con errores o rechazado |

`cadena_facturas` (una fila) guarda el final de la cadena (último registro, su huella, número y fecha); se bloquea mientras se genera un registro, y el número de instalación que va en cada envío. `envio_aeat` (una fila) guarda cuándo se puede volver a enviar, los fallos seguidos con el último error y el último envío con su CSV. `contadores_facturas` guarda el último número de cada serie (`serie` PK, `ultimo`).

### `pagos_sin_pedido` · Pagos con tarjeta que esperan su pedido

Una fila por cada pago que Stripe avisa como cobrado (`payment_intent.succeeded`, con su firma). Si a los 20 minutos no hay ningún pedido con ese `pago_id`, se devuelve en Stripe y la fila queda como devuelta 90 días, para que el pago ya no sirva para pedir. Sin relación con `pedidos`: se busca por el id del pago.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `pago_id` | `varchar(100)` PK | Id del pago en Stripe (`pi_...`) |
| `cobrado_en` | `datetime(6)` | Cuándo llegó el aviso del cobro |
| `devuelto_en` | `datetime(6)`, *nullable* | Cuándo se devolvió; `null` mientras se espera al pedido |
| `fallos` | `int` | Devoluciones que Stripe no ha aceptado (se reintenta en cada revisión) |

### `caja` · Turnos de caja

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `estado` | `enum` | `ABIERTA`, `CERRADA` |
| `fecha_apertura`, `fecha_cierre` | `datetime(6)` | Apertura y cierre |
| `monto_inicial` | `decimal(10,2)` | Dinero en el cajón al abrir |
| `ventas_efectivo`, `ventas_tarjeta` | `decimal(10,2)` | Ventas del turno por método |
| `efectivo_real` | `decimal(10,2)` | Efectivo contado al cerrar |
| `diferencia` | `decimal(10,2)` | Descuadre (positivo si sobra) |
| `usuario_apertura_id`, `usuario_cierre_id` | `bigint` FK → `users.id` | Quién abrió y quién cerró |
| `observaciones` | `text` | Incidencias del turno |

### `turnos` · Registro de jornada

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `id_user` | `bigint` | Empleado o administrador |
| `username` | `varchar(50)` | Su nombre de usuario en ese momento |
| `entrada`, `salida` | `datetime(6)` | Inicio (al iniciar sesión) y fin del turno; `salida` es `null` mientras sigue abierto |
| `cierre` | `enum` | `TERMINADO` (pulsó «Terminar turno») o `AUTOMATICO` (cerrado con su última actividad, al no quedarle sesiones abiertas) |

### `ajustes_local` · Ajustes del local

Una sola fila (`id` 1) con lo que cambia de un bar a otro. Si no existe, la aplicación usa los valores del bar de demostración.

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Siempre 1 |
| `nombre` | `varchar(80)` | Nombre del local |
| `presentacion_es`, `presentacion_pt`, `presentacion_en` | `varchar(400)` | Texto de bienvenida; solo el español es obligatorio (si falta otro idioma, se muestra el español) |
| `horario_es`, `horario_pt`, `horario_en` | `varchar(120)` | Horario; igual que la presentación |
| `direccion` | `varchar(160)` | Dirección del local |
| `enlace_maps` | `varchar(300)` | Enlace `https` de Google Maps |
| `telefono`, `correo` | `varchar(20)`, `varchar(120)` | Contacto para reservas |
| `instagram`, `facebook`, `tiktok`, `x` | `varchar(300)` | Enlaces `https` a sus redes |
| `carrusel` | `bit` | Carrusel de fotos en la portada |
| `pedido_en_mesa`, `pedido_recoger`, `pedido_domicilio` | `bit` | Formas de pedir; al menos una |
| `domicilio_minimo` | `decimal(7,2)` | Lo que tienen que sumar los productos de un pedido a domicilio (sin gastos de envío), de 0 a 500 €; `null` sin mínimo |
| `cancelacion_cliente_minutos` | `int` | Minutos que tiene el cliente para cancelar su pedido mientras está pendiente, de 0 a 10 (2 por defecto; 0, solo el personal) |
| `cuenta_por_comensal` | `bit` | Si en la mesa cada cliente pone su nombre al pedir y la cuenta se separa por comensal (sí por defecto) |
| `domicilio_exige_comida` | `bit` | Con `1`, un pedido a domicilio no puede ser solo de bebidas (productos de tipo `BEBIDA`). Las filas que ya existían quedan en `0` |
| `codigos_postales` | `varchar(700)` | Zona de reparto: códigos postales de cinco cifras separados por comas, hasta 100; `null` reparte en cualquiera |
| `horario_pedidos` | `varchar(200)` | Horario de pedidos por día de la semana, de lunes a domingo separados por `\|`, con hasta dos franjas por día (`13:00-16:00,20:00-23:30\|...`); `null` se pide a cualquier hora |
| `cierre_antes_minutos` | `int` | Minutos antes del final de cada franja en los que ya no se pide para recoger ni a domicilio, de 0 a 120 (0 por defecto) |
| `minutos_mesa`, `minutos_recoger`, `minutos_domicilio` | `int` | Tiempo estimado de cada forma de pedir, de 0 a 180 (0 es sin estimación). Por defecto 0, 20 y 40; las filas que ya existían quedan en 0, 20 y 40 |
| `pago_efectivo` | `bit` | Con `0`, en la app solo se paga con tarjeta |
| `caja_activa` | `bit` | Con `0`, el bar cobra con su TPV y BarHub no muestra la caja |
| `pantalla_cocina` | `bit` | Pantalla de comandas en cocina o barra |
| `cuentas_cliente` | `bit` | Con `0`, los clientes piden sin cuenta |
| `ingredientes_proveedores` | `bit` | Catálogo de ingredientes con sus agotados, proveedores y lista de la compra (`0` por defecto; necesita `stock_productos`). Con `0`, los ingredientes son solo informativos |
| `mapa_mesas` | `bit` | Mapa de mesas: plano del local y sala en plano (`0` por defecto). Con `0`, las mesas se ven en lista y `/plano` responde `409` |
| `facturas` | `bit` | Facturas VERI*FACTU al cobrar cada pedido (`0` por defecto). Necesita `caja_activa`, `titular` y un `nif` válido |
| `dos_pasos_obligatoria` | `bit` | Si el personal tiene que usar la verificación en dos pasos (`1` por defecto, también en las filas que ya existían). No sale en `GET /ajustes`: se lee y se cambia con `/ajustes/acceso` |
| `color_principal`, `color_acento` | `varchar(7)` | `#rrggbb`, o `null` para los colores de serie |
| `titular`, `nif` | `varchar(120)`, `varchar(9)` | Para el aviso legal de la web del bar |
| `logo`, `foto_carrusel1`, `foto_carrusel2`, `foto_carrusel3`, `foto_interior` | `varchar(120)` | Nombre del fichero de cada imagen del local en `uploads_local`; `null` para usar la de demostración |
| `actualizado_en` | `datetime(6)` | Último cambio |

## 3. Tablas de cuentas y seguridad

Ninguna guarda un secreto en claro: de los tokens y los códigos solo se guarda su huella, y el secreto de la verificación en dos pasos va cifrado.

### `sesiones` · Sesiones abiertas

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `varchar(36)` PK | Identificador (UUID); va en el token de acceso como `sid` |
| `id_user` | `bigint` | Usuario |
| `token_hash`, `token_anterior_hash` | `varchar(64)` | SHA-256 del token de renovación actual y del anterior (para la rotación) |
| `rotado_en` | `datetime(6)` | Última rotación del token de renovación |
| `creada`, `ultima_actividad`, `caduca_en` | `datetime(6)` | Inicio, última actividad y caducidad absoluta |
| `inactividad_segundos` | `bigint` | Inactividad permitida, según el rol |
| `revocada_en`, `motivo_revocacion` | `datetime(6)`, `varchar(20)` | Cierre de la sesión y por qué (cierre de sesión, cambio de contraseña, cuenta eliminada...) |
| `reautenticada_en` | `datetime(6)` | Última vez que confirmó su identidad para una acción crítica |
| `ip`, `agente` | `varchar(45)`, `varchar(255)` | Desde dónde se abrió, para la lista de sesiones del perfil |

### `tokens_correo` · Enlaces enviados por correo

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `id_user` | `bigint` | Usuario |
| `tipo` | `varchar(20)` | `VERIFICACION`, `RECUPERACION` o `CAMBIO_CORREO` |
| `token_hash` | `varchar(64)` | SHA-256 del token del enlace |
| `creado`, `caduca_en`, `usado_en` | `datetime(6)` | Envío, caducidad (24 h la confirmación y el cambio de correo, 30 min la recuperación) y uso; un enlace solo vale una vez |
| `nuevo_email` | `varchar(150)` | El correo nuevo, en los cambios de correo |

### `segundo_factor` y `codigos_recuperacion` · Verificación en dos pasos

| Tabla | Campo | Tipo | Descripción |
| :--- | :--- | :--- | :--- |
| `segundo_factor` | `id_user` | `bigint` | Usuario |
| `segundo_factor` | `secreto_cifrado` | `varchar(200)` | Secreto TOTP cifrado con AES-256-GCM, con el id del usuario como dato autenticado: copiado a la fila de otro usuario no se descifra |
| `segundo_factor` | `activo`, `creado_en`, `activado_en` | `bit`, `datetime(6)` | Si está activa y desde cuándo |
| `segundo_factor` | `ultimo_paso` | `bigint` | Último paso de 30 s aceptado: un código no se puede usar dos veces |
| `codigos_recuperacion` | `id_user`, `huella` | `bigint`, `varchar(64)` | HMAC-SHA256 de cada código de recuperación, con la clave del servidor |
| `codigos_recuperacion` | `creado_en`, `usado_en` | `datetime(6)` | Generación y uso (cada código vale una vez) |

### `auditoria` · Registro de auditoría

| Campo | Tipo | Descripción |
| :--- | :--- | :--- |
| `id` | `bigint` PK | Identificador |
| `fecha` | `datetime(6)` | Cuándo |
| `id_user`, `usuario` | `bigint`, `varchar(50)` | Quién (o el nombre escrito en un login fallido) |
| `accion` | `varchar(40)` | Una de las 23 acciones de `AccionAuditoria` (inicio de sesión, cambio de contraseña, caja abierta, acceso denegado...) |
| `resultado` | `varchar(12)` | `CORRECTO`, `RECHAZADO`, `BLOQUEADO` o `ERROR` |
| `ip` | `varchar(45)` | IP del cliente |
| `objetivo` | `varchar(100)` | Sobre quién se actuó |
| `detalle` | `varchar(200)` | Qué cambió (nunca contraseñas, códigos ni tokens) |
| `peticion` | `varchar(160)` | Método y ruta |

Índices: `sesiones` por `token_hash` (único), `token_anterior_hash` e `id_user`; `tokens_correo` por `token_hash` (único) e `id_user`; `segundo_factor` por `id_user` (único: una configuración por usuario); `codigos_recuperacion` por `id_user` y `huella`; `turnos` por `id_user` y `entrada`; `auditoria` por `fecha`, `id_user` y `accion`.

## 4. Relaciones y cardinalidad

| Relación | Tipo | Detalle |
| :--- | :--- | :--- |
| `users` ↔ `roles` | N:M | Resuelta con `user_roles` |
| `users` → `pedidos` | 1:N | Un usuario hace muchos pedidos; un pedido sin sesión no tiene usuario |
| `mesas` → `pedidos` | 1:N | Una mesa acumula pedidos a lo largo del tiempo |
| `mesas` → `cuentas` | 1:N | Una cuenta cada vez que se sientan clientes; como mucho una abierta por mesa |
| `zonas` → `mesas`, `elementos_plano` | 1:N | Lo que hay dibujado en cada zona; una mesa sin zona está sin colocar |
| `cuentas` → `pedidos` | 1:N | Los pedidos de la cuenta de la mesa |
| `pedidos` ↔ `productos` | N:M | Resuelta con `detalles_pedidos` |
| `productos` → `producto_alergenos` | 1:N | Alérgenos de cada producto |
| `productos` → `producto_ingredientes` | 1:N | Ingredientes de cada producto, en orden |
| `ingredientes` → `producto_ingredientes` | 1:N | Los productos que llevan cada ingrediente del catálogo |
| `proveedores` → `ingredientes`, `productos` | 1:N | A quién se le pide cada ingrediente y cada producto (`proveedor_id`, opcional) |
| `users` → `caja` | 1:N | Quién abre y quién cierra cada caja |
| `users` → `turnos`, `sesiones`, `tokens_correo`, `codigos_recuperacion` | 1:N | Por `id_user`, sin clave foránea |
| `users` → `segundo_factor` | 1:1 | Por `id_user`, sin clave foránea |

## 5. Enumerados

Se guardan con su nombre (`@Enumerated(EnumType.STRING)`), salvo `users.tipo_vivienda`, que se guarda por posición.

| Campo | Valores |
| :--- | :--- |
| `roles.name` | `ROLE_ADMIN`, `ROLE_EMPLEADO`, `ROLE_CLIENTE`, `ROLE_USER` |
| `mesas.estado` | `DISPONIBLE`, `RESERVADA` (`OCUPADA` existe en la API, calculado por la cuenta) |
| `mesas.forma` | `CUADRADA`, `REDONDA`, `ALARGADA` |
| `elementos_plano.tipo` | `BARRA`, `PUERTA`, `PARED`, `COLUMNA` |
| `zonas.tipo` | `INTERIOR`, `TERRAZA` |
| `productos.tipo_producto` | `BEBIDA`, `ENTRANTE`, `TAPA`, `POSTRE` |
| `ingredientes.estado` | `DISPONIBLE`, `QUEDA_POCO`, `AGOTADO` |
| `producto_alergenos.alergeno` | `GLUTEN`, `CRUSTACEOS`, `HUEVOS`, `PESCADO`, `CACAHUETES`, `SOJA`, `LACTEOS`, `FRUTOS_DE_CASCARA`, `APIO`, `MOSTAZA`, `SESAMO`, `SULFITOS`, `ALTRAMUCES`, `MOLUSCOS` |
| `pedidos.tipo_pedido`, `ritmo_pedidos.tipo` | `MESA`, `RECOGER`, `DOMICILIO` |
| `pedidos.estado` | `PENDIENTE`, `PREPARADO`, `DE_CAMINO`, `LISTO_PARA_RECOGER`, `SERVIDO`, `CANCELADO` |
| `pedidos.estado_pago` | `PENDIENTE`, `COMPLETADO`, `RECHAZADO`, `DEVUELTO` |
| `pedidos.motivo_cancelacion` | `AGOTADO`, `CLIENTE_SE_HA_IDO`, `ERROR_AL_PEDIR`, `CANCELADO_POR_EL_CLIENTE`, `OTRO` |
| `pedidos.metodo_pago` | `EFECTIVO`, `TARJETA` (texto) |
| `caja.estado` | `ABIERTA`, `CERRADA` |
| `turnos.cierre` | `TERMINADO`, `AUTOMATICO` |
| `tokens_correo.tipo` | `VERIFICACION`, `RECUPERACION`, `CAMBIO_CORREO` |
| `auditoria.resultado` | `CORRECTO`, `RECHAZADO`, `BLOQUEADO`, `ERROR` |
| `users.tipo_vivienda` | `PISO` (0), `URBANIZACION` (1), `CASA` (2) |

## 6. Decisiones de diseño y puntos a revisar

| Tema | Situación | Posible mejora |
| :--- | :--- | :--- |
| Esquema | Lo crea y lo amplía Hibernate al arrancar (`ddl-auto: update`); los cambios que `update` no hace (como pasar `tokens_correo.tipo` o `pedidos.estado` de `ENUM` a `VARCHAR` en bases antiguas) los aplica el backend al arrancar. Ojo: en MariaDB, Hibernate crea los enumerados `@Enumerated(EnumType.STRING)` como columnas `enum` nativas, y `update` no les añade valores nuevos; por eso los enumerados que pueden crecer llevan `@JdbcTypeCode(SqlTypes.VARCHAR)` (`pedidos.estado`, `ingredientes.estado`, `ritmo_pedidos.tipo`), y añadir un valor a uno que se quede como `enum` necesita su propio cambio al arrancar | Migraciones versionadas con Flyway o Liquibase |
| Importes | `productos.precio` es `double`, mientras que `pedidos` y `detalles_pedidos` usan `decimal(10,2)` | Pasar `precio` a `decimal(10,2)` para evitar errores de redondeo |
| Borrado de cuentas | Eliminar una cuenta la anonimiza: borra los datos personales, la foto, la verificación en dos pasos y los enlaces pendientes, cierra las sesiones y conserva los pedidos sin dirección ni teléfono; sus entradas de auditoría se quedan sin nombre ni IP | Sin cambios |
| Borrado del resto | Los pedidos no se borran: se cancelan con su motivo (`CANCELADO`, `motivo_cancelacion`) y se conservan como registro de venta. Productos, mesas y usuarios se borran de forma definitiva | Borrado lógico de productos, para conservar su nombre en las métricas antiguas |
| Limpieza | Tres tareas programadas, de madrugada, borran las sesiones y los enlaces del correo que ya no sirven y las entradas de auditoría de más de un año (`app.auditoria.dias`); los pagos sin pedido ya devueltos se borran a los 90 días | Sin cambios |
| Imágenes | Se guardan en disco (volumen `uploads`); la tabla solo guarda el nombre | Almacenamiento de objetos si se escala a varias instancias |
| Datos iniciales | Con `APP_SEED_DEMO=true` (`backend/src/main/resources/demo/`): si no hay productos ni mesas, `demo-data.sql` carga 19 productos, 10 mesas y un plano con dos zonas (Sala y Terraza); en cada arranque, `demo-traducciones.sql` y `demo-alergenos.sql` completan los productos que aún no tienen traducciones ni alérgenos; si la carta no tiene ingredientes, `demo-ingredientes.sql` pone los de algunos productos (la tortilla con la cebolla quitable); y si no hay proveedores, `demo-proveedores.sql` da de alta tres de ejemplo (con correos de `example.com`) y pone unidades a algunas bebidas. Nada pisa lo que el bar ya haya cambiado. El administrador solo se crea si no existe ninguno, con la contraseña de `APP_SEED_ADMIN_PASSWORD` (al menos 8 caracteres) | Sin cambios |
| Conexión | Conector de MariaDB (`mariadb-java-client` 4.0.0) con TLS y el certificado del servidor verificado; el usuario de la aplicación tiene el TLS obligatorio ([evidencia](evidencias/tls-mariadb-2026-11-20.md)) | Sin cambios |
