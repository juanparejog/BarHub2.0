# Backend

El backend de BarHub 2.0 expone una **API REST** securizada con JWT. Los cambios de comandas, mesas y pedidos llegan al frontend al momento por Server-Sent Events (`/eventos`); si la conexión se corta, el frontend vuelve a consultar cada 5 s.

## Índice

1. [Stack tecnológico](#1-stack-tecnológico)
2. [Arquitectura en capas](#2-arquitectura-en-capas)
3. [API REST](#3-api-rest)
4. [Roles y control de acceso](#4-roles-y-control-de-acceso)
5. [Ciclo de vida de un pedido](#5-ciclo-de-vida-de-un-pedido)
6. [Actualización de datos](#6-actualización-de-datos)
7. [Calidad del código](#7-calidad-del-código)

---

## 1. Stack tecnológico

| Componente | Tecnología | Notas |
| :--- | :--- | :--- |
| Lenguaje / framework | Java 21 + **Spring Boot 4.2.0** | Spring Framework 7, Spring Security 7, Hibernate 7, Tomcat 11 y Jackson 3. Migrado desde 3.5.16 en la 2.1 ([auditorias.md](auditorias.md)) |
| Build | Gradle | `./gradlew clean build -x test` |
| Base de datos | **MariaDB** | Modelo ER en [base-de-datos.md](base-de-datos.md) |
| Autenticación | **JWT** (`jjwt 0.13.0`, serialización con Gson) | Implementado en `JwtUtils.java` con el API moderno |
| Conector BBDD | `mariadb-java-client` 4.0.0 | TLS por defecto con el certificado del servidor verificado ([evidencia](evidencias/tls-mariadb-2026-11-20.md)) |
| JSON | Jackson 3 con `spring.jackson.use-jackson2-defaults` | La API acepta y devuelve el mismo JSON que con Spring Boot 3.5 |
| Actualización de datos | Server-Sent Events (`SseEmitter`) | Ver [sección 6](#6-actualización-de-datos) |
| Pagos | `stripe-java` 34.2.0 | Tarjeta con Stripe, en modo de pruebas de serie y real con las claves y el webhook de cada bar ([3.10](#310-pago-con-tarjeta--pagos)) |
| Correo | `spring-boot-starter-mail` | Confirmación, recuperación, cambio de correo y avisos; Mailpit en local |
| Fechas | `java.time` / `Instant` | Sustituye al obsoleto `new Date()`; solo `JwtUtils` lo convierte a `Date`, porque JJWT lo exige |
| Tests | JUnit 5, Spring Boot Test y Mockito | Más de 500 tests unitarios y de integración; cobertura con JaCoCo, que se envía a SonarCloud |

## 2. Arquitectura en capas

```mermaid
flowchart TB
    CL[Cliente HTTP] --> SEC[Filtro de seguridad JWT]
    SEC --> CTRL[Controladores REST]
    CTRL --> SRV[Servicios<br/>PedidoServiceImpl, ...]
    SRV --> REPO[Repositorios JPA]
    REPO --> DB[(MariaDB)]
```

| Capa | Responsabilidad |
| :--- | :--- |
| **Seguridad** | Valida el JWT y carga `UserDetailsImpl` con sus roles |
| **Controladores** | Reciben peticiones, validan entrada y devuelven respuestas HTTP estandarizadas |
| **Servicios** | Lógica de negocio. Métodos extensos desglosados en auxiliares privados cohesivos |
| **Repositorios** | Acceso a datos |
| **Modelo / `model/enums`** | Entidades y enumerados (estados, tipos de pedido, categorías) |

`spring.jpa.open-in-view` está desactivado: la sesión de Hibernate termina con la transacción del servicio, no con la petición. Por eso los controladores solo convierten a DTO lo que ya está cargado, y las relaciones perezosas que necesita la respuesta se piden en el repositorio con `@EntityGraph` (detalles y productos de los pedidos, roles de los usuarios) o se leen dentro de un método `@Transactional`. Si un endpoint nuevo recorre una relación sin cargarla, falla con `LazyInitializationException`; `CargaPerezosaIntegrationTest` lo comprueba sin transacción en el test, que ocultaría el fallo.

## 3. API REST

### 3.1. Autenticación y perfil · `/auth`, `/perfil`

Las rutas se muestran como las ve el backend. Desde fuera, Caddy las publica bajo el prefijo `/api` (por ejemplo, `/api/auth/login`).

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `POST` | `/auth/signup` | Registro de clientes: siempre con `ROLE_CLIENTE`, aunque se pidan otros roles. El personal lo da de alta el administrador (`POST /usuarios/`). `403` si el local no usa cuentas de cliente (ajustes del local) |
| `POST` | `/auth/login` | Inicio de sesión: token de acceso JWT (15 min) en el cuerpo y cookie `HttpOnly` de renovación; `403 EMAIL_NO_VERIFICADO` si falta confirmar el correo. Si la cuenta usa (o su rol exige) la verificación en dos pasos, responde `{requiere2fa, configurar, desafio}` sin token |
| `POST` | `/auth/2fa/verificar` | Segundo paso con el desafío y el código de la app o uno de recuperación; abre la sesión como el login (`401 CODIGO_INCORRECTO` o `DESAFIO_CADUCADO`) |
| `POST` | `/auth/2fa/configurar` | Para quien aún no la tiene: secreto nuevo (clave Base32 y URI `otpauth://` para el QR) |
| `POST` | `/auth/2fa/activar` | Activa la verificación con el primer código de la app, abre la sesión y devuelve los 10 códigos de recuperación |
| `GET` | `/perfil/seguridad` | Con sesión: correo verificado, estado de la verificación en dos pasos (activa, obligatoria, códigos restantes) y fecha de alta |
| `PUT` | `/perfil/password` | Cambia la propia contraseña con la actual y cierra las demás sesiones |
| `POST` | `/perfil/dos-factores/configurar`, `/perfil/dos-factores/activar` | Activa la verificación en dos pasos desde el perfil (activar exige reautenticación) |
| `POST` | `/perfil/dos-factores/codigos` | Genera 10 códigos de recuperación nuevos y anula los anteriores (reautenticación) |
| `DELETE` | `/perfil/dos-factores` | La desactiva, si su rol no la exige (reautenticación) |
| `GET` / `DELETE` | `/perfil/sesiones`, `/perfil/sesiones/{id}` | Sus sesiones abiertas; cerrar una o todas las demás |
| `POST` | `/perfil/correo` | Pide cambiar el correo: envía un enlace al nuevo y un aviso al actual; la cuenta no cambia hasta abrirlo (`202`; `409` si otra cuenta lo usa, `429` si pidió otro hace menos de un minuto; reautenticación) |
| `DELETE` | `/perfil/correo` | Cancela el cambio de correo pendiente: el enlace deja de valer |
| `GET` | `/perfil/mis-datos` | Descarga en JSON todo lo que se guarda de la cuenta (datos, dirección, pedidos, sesiones, registro de jornada y sus últimas 100 entradas de auditoría), sin contraseña ni secretos (reautenticación) |
| `DELETE` | `/perfil` | Elimina la cuenta de un cliente: la anonimiza, conserva sus pedidos sin datos personales y cierra sus sesiones (`400` para el personal; reautenticación) |
| `POST` | `/auth/reautenticar` | Con sesión: confirma de nuevo la identidad (código de la app o, sin 2FA, contraseña) para las acciones críticas de los 5 minutos siguientes; `400 CODIGO_INCORRECTO` si no vale |
| `POST` | `/auth/refresh` | Token de acceso nuevo a partir de la cookie, que se rota; `401` si la sesión está cerrada o caducada |
| `POST` | `/auth/logout` | Cierra la sesión en el servidor y borra la cookie (`204`) |
| `POST` | `/auth/verificar` | Confirma el correo con el token del enlace (`400` si no vale o ha caducado) |
| `POST` | `/auth/reenviar-verificacion` | Vuelve a enviar el correo de confirmación (respuesta genérica) |
| `POST` | `/auth/recuperar` | Envía el enlace para restablecer la contraseña (respuesta genérica) |
| `POST` | `/auth/restablecer` | Contraseña nueva con el token del enlace; cierra todas las sesiones de la cuenta |
| `POST` | `/auth/confirmar-cambio-correo` | Pone en la cuenta el correo nuevo con el token del enlace (ya verificado) y avisa al anterior (`400` si no vale, `409` si otra cuenta lo ha ocupado entretanto) |

### 3.2. Mesas · `/mesas`

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/mesas/`, `/mesas/{id}` | Listado de mesas, o una, con su número visible (`numero`) y su estado (`DISPONIBLE`, `OCUPADA`, `RESERVADA`), sin el token del QR. La nota de la reserva (`nota_reserva`) solo sale en el listado para el personal. Público |
| `GET` | `/mesas/{id}/qr` | Enlace del QR de la mesa: `{"mesa": id, "token": "…"}`. **Empleados y administradores** |
| `POST` | `/mesas/{id}/qr` | Token nuevo para el QR: el impreso deja de valer. Queda en la auditoría (`QR_MESA_RENOVADO`). **Solo administradores** |
| `POST` | `/mesas/` | Crea una mesa. Sin `numero`, recibe el siguiente libre; uno repetido o fuera del 1 al 999 da `400`. **Solo administradores** |
| `PUT` | `/mesas/{id}` | Actualiza una mesa (código, número y estado). Reservar una mesa con la cuenta abierta da `409`. **Solo administradores** |
| `DELETE` | `/mesas/{id}` | Elimina una mesa. **Solo administradores** |
| `PATCH` | `/mesas/{id}/estado` | Reserva la mesa o le quita la reserva (`{"estado": "RESERVADA", "nota": "García, 21:30"}`, nota de hasta 40 caracteres). `OCUPADA` da `400`; reservar una mesa con la cuenta abierta, `409`. **Empleados y administradores** |

El QR de cada mesa lleva su id y su token (`/carta?mesa=ID&t=TOKEN`). Un pedido en mesa de un cliente (o sin sesión) tiene que traer ese token en `token_mesa`; si no coincide, `400` («El QR de la mesa no es válido»). El personal puede pedir en cualquier mesa sin token.

**Estado de la mesa.** Solo se guardan `DISPONIBLE` y `RESERVADA`; `OCUPADA` se calcula: una mesa está ocupada mientras tiene su cuenta abierta. Una mesa reservada no admite pedidos (`400`, «La mesa está reservada: avisa al camarero») hasta que el personal quita la reserva. Al arrancar, las mesas que se pusieron ocupadas a mano antes de las cuentas pasan a disponibles (`EstadoMesasGuardado`).

**Número de la mesa.** Cada mesa tiene un `numero` único que es el que ven el personal y los clientes («Mesa 7»): lo usan la sala, la cuenta, la carta, las comandas (`numero_mesa` en `PedidoDto`) y la auditoría. Al arrancar, las mesas sin número reciben el de su id, o el siguiente libre si ya está cogido (`NumerosDeMesa`).

### 3.3. Plano del local · `/plano`

Función **Mapa de mesas** (`PlanoService`); apagada, `/plano` responde `409` con el motivo y el plano se guarda. El plano son las zonas (`zonas`: nombre único de hasta 30 caracteres, orden, tamaño en casillas, de 6×4 a 40×30, y `tipo`, `INTERIOR` o `TERRAZA`, que solo cambia cómo se dibuja y sin él es interior), los elementos fijos (`elementos_plano`: `BARRA`, `PUERTA`, `PARED` o `COLUMNA`, con zona, posición, tamaño y giro) y, en cada mesa, su zona, posición (`x`, `y`), tamaño (hasta 6 casillas por lado), `forma` (`CUADRADA`, `REDONDA` o `ALARGADA`), `giro` (0 o 90) y `plazas` (de 1 a 30). Una mesa sin zona está sin colocar.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/plano` | Personal | `{"version", "zonas": [{"id", "clave", "nombre", "orden", "ancho", "alto", "tipo"}], "elementos": [{"id", "zona", "tipo", "x", "y", "ancho", "alto", "giro"}], "mesas": [{"id", "numero", "codigoqr", "zona", "x", "y", "ancho", "alto", "forma", "giro", "plazas"}]}`. `zona` es la `clave` de su zona: el id en las guardadas y un texto cualquiera en las nuevas |
| `PUT` | `/plano` | Administradores | Guarda todo el plano a la vez, con la `version` que se leyó: si ha cambiado mientras tanto (la `version` es una huella del plano guardado), `409` y no se toca nada. Las zonas que no vienen se borran y sus mesas quedan sin colocar; los elementos se sustituyen por los que vienen; las mesas que vienen se colocan (y cambian de número si hace falta, también intercambiando dos) y las que no vienen no cambian. Una mesa con `id` `null` se crea con su número (o el siguiente libre), su token de QR y el código `M` + número. Comprueba que todo esté dentro de su zona, que nada se monte, que los números sean únicos y los límites (12 zonas, 300 elementos, 50 mesas nuevas de una vez); si no, `400` con el motivo. Auditoría `PLANO_GUARDADO` («2 zonas, 10 mesas colocadas y 3 elementos.») |

Cada cambio de una zona o un elemento manda el aviso `plano` por `/eventos/personal`; el de las mesas, `mesa`.

### 3.4. Cuentas de las mesas · `/cuentas`

El primer pedido en una mesa libre abre su cuenta y los siguientes se suman a ella (la mesa se bloquea al crear el pedido, para que dos pedidos a la vez no abran dos cuentas). Cada pedido en mesa puede llevar quién lo pide (`comensal`, hasta 30 caracteres, y `comensal_id`, el id aleatorio de su navegador): si el local separa la cuenta por comensal (ajuste `cuentaPorComensal`, sí por defecto), la cuenta se agrupa por comensal y se cobra por separado. El cliente elige al pedir si paga ya con tarjeta o a la cuenta, al final; lo de la cuenta lo cobra el camarero en efectivo o con el datáfono del local (en la caja cuenta como tarjeta, sin pago de Stripe). Todas las rutas, **empleados y administradores**:

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/cuentas/abiertas` | Las cuentas abiertas, con sus totales |
| `GET` | `/cuentas/{id}`, `/cuentas/mesa/{mesaId}` | Una cuenta, o la abierta de una mesa (`404` si no tiene): total, cobrado, pendiente, comensales (clave, nombre, total, pendiente y sus pedidos), pedidos con sus líneas y `noSePuedeCerrar` (lo que falta para cerrarla, o `null`) |
| `POST` | `/cuentas/{id}/cobrar` | Cobra lo pendiente (`{"metodo": "EFECTIVO"}` o `"DATAFONO"`), o solo lo de un comensal con su `comensal` (la clave). `409` si no queda nada. Auditoría `MESA_CUENTA_COBRADA` |
| `POST` | `/cuentas/{id}/cerrar` | Cierra la cuenta y la mesa queda libre. `409` si queda algo sin servir o sin cobrar. Auditoría `MESA_CUENTA_CERRADA` |
| `POST` | `/cuentas/{id}/mover` | Pasa la cuenta y sus pedidos a otra mesa (`{"mesa": 5}`). `409` si esa mesa está reservada o tiene su cuenta abierta. Auditoría `MESA_CUENTA_MOVIDA` |

Cancelar un pedido cobrado con el datáfono lo deja `DEVUELTO` y la respuesta dice cuánto devolver con el datáfono.

### 3.5. Stock de productos · `/stock`

Solo con la función **Stock de productos** encendida (`Funcion.STOCK_PRODUCTOS`, apagada por defecto); si no, todo responde `409` con el motivo y los pedidos no miran el stock. Cada producto tiene `agotado` (a mano), `stock` (unidades; `null` es no llevar la cuenta) y `stock_minimo` (aviso; `null`, sin aviso). Lo gestiona `StockService`:

- **Al crear un pedido**, después de comprobar todo lo demás (también el pago con tarjeta), se descuenta cada producto con una sola sentencia (`update ... where agotado = false and (stock is null or stock >= cantidad)`): dos pedidos a la vez no se llevan la última unidad. Si de algo no hay bastante, `400` con «Solo quedan 2 de Coca-Cola.» o ««Tortilla» está agotado.» y no se descuenta nada. Si ya estaba pagado con tarjeta, el pago se devuelve en Stripe y la respuesta es `409`. El pedido guarda `stock_descontado`.
- **Antes de cobrar con tarjeta** (`POST /pagos/intento`) se comprueba lo mismo sin descontar.
- **Al cancelar**, si se descontó, las unidades vuelven (aunque después se haya apagado la función).
- El producto se guarda con `@DynamicUpdate`: editarlo en el panel no pisa las unidades que un pedido acaba de descontar.

Todas las rutas, **empleados y administradores**:

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/stock` | Todos los productos por nombre: `agotado`, `unidades`, `minimo`, `bajoMinimo` y `sinExistencias` |
| `PUT` | `/stock/{id}` | Pone `unidades` y `minimo` (de 0 a 99.999, o `null`) y `agotado`. Auditoría `STOCK_AJUSTADO` con el antes y el después |
| `POST` | `/stock/{id}/sumar` | Suma o resta unidades (`{"cantidad": -1}`, hasta 1.000) sin pisar lo vendido mientras tanto; `400` si el producto no lleva la cuenta o se quedaría por debajo de 0. Auditoría `STOCK_AJUSTADO` |
| `PUT` | `/stock/{id}/proveedor` | Solo administradores, con **Ingredientes y proveedores** encendido: `{"proveedorId": 3}` (o `null`, a nadie). Auditoría `PROVEEDOR_ASIGNADO` (ver [3.7](#37-proveedores-y-lista-de-la-compra--proveedores)) |

Con **Ingredientes y proveedores** encendido, cada producto de `GET /stock` lleva además `proveedorId` y `proveedor` (su nombre), o `null`.

Cada cambio de stock (pedido, cancelación o ajuste) manda el aviso `producto` por `/eventos/personal`.

### 3.6. Ingredientes · `/ingredientes`

Los ingredientes están en su propia tabla (`ingredientes`), un nombre una sola vez, y cada producto apunta a los suyos. Al guardar un producto, `IngredienteService.enCatalogo` busca cada ingrediente por su nombre (sin distinguir mayúsculas) y añade los nuevos; dos que acaben siendo el mismo dan `400`. Al arrancar, `EsquemaIngredientes` pasa al catálogo los nombres que las bases anteriores guardaban en `producto_ingredientes.nombre` y quita esa columna.

Con la función **Ingredientes y proveedores** encendida (`Funcion.INGREDIENTES_PROVEEDORES`, apagada por defecto, que necesita **Stock de productos**), cada ingrediente está `DISPONIBLE`, `QUEDA_POCO` o `AGOTADO`:

- **Uno agotado que no se puede quitar** agota sus productos: salen con `agotado` en la carta y en `/productos/agotados`, y el pedido se rechaza con «Tortilla» no se puede pedir ahora: se ha acabado «Patata».» (`400`; también antes de cobrar con tarjeta, en `StockService`).
- **Uno agotado que se puede quitar** se quita solo: la línea se guarda con él en `sin` aunque el cliente no lo pida, y la comanda lo dice igual que si lo hubiera quitado.
- **Queda poco** no cambia nada en la carta: es para acordarse de pedirlo.

Apagada, los ingredientes son solo informativos: todo responde `409` con el motivo, los pedidos no miran su estado y el estado se guarda para cuando se encienda.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/ingredientes` | Personal | Todos por nombre, con `estado` y `productos` (los nombres de los productos que lo llevan) |
| `PUT` | `/ingredientes/{id}/estado` | Personal | `{"estado": "AGOTADO"}`. Auditoría `INGREDIENTE_ESTADO_CAMBIADO` con el antes y el después |
| `POST` | `/ingredientes` | Administradores | Añade uno (`{"nombre"}`, de 1 a 40 caracteres, sin comas); `400` si ya existe. Auditoría `INGREDIENTE_EDITADO` |
| `PUT` | `/ingredientes/{id}` | Administradores | Lo renombra en el catálogo y, con él, en todos sus productos; `400` si el nombre ya es de otro. Auditoría `INGREDIENTE_EDITADO` |
| `DELETE` | `/ingredientes/{id}` | Administradores | Lo borra si no lo lleva ningún producto (si no, `409`). Auditoría `INGREDIENTE_EDITADO` |
| `PUT` | `/ingredientes/{id}/proveedor` | Administradores | A quién se le pide: `{"proveedorId": 3}` (o `null`, a nadie); `404` si el proveedor no existe. Auditoría `PROVEEDOR_ASIGNADO` |

Cada ingrediente de `GET /ingredientes` lleva también `proveedorId` y `proveedor` (su nombre), o `null`. Cada cambio manda el aviso `ingrediente` por `/eventos/personal`.

### 3.7. Proveedores y lista de la compra · `/proveedores`

Dentro de la misma función, **Ingredientes y proveedores** (`ProveedorService`); apagada, o sin el stock, todo responde `409` con el motivo y los datos se guardan. Cada proveedor tiene `nombre` (de 1 a 60 caracteres, único sin distinguir mayúsculas), `telefono` de WhatsApp (se guarda solo con cifras y un `+` delante si lleva prefijo, de 9 a 15 cifras; `400` si no), `correo` y `notas` (días de reparto, pedido mínimo; hasta 300 caracteres), todos opcionales menos el nombre. Cada ingrediente y cada producto con unidades puede tener el suyo (`proveedor_id`).

La **lista de la compra** junta, por proveedor (por nombre y, al final, lo que no tiene proveedor), los ingredientes en `QUEDA_POCO` o `AGOTADO` y los productos que llevan la cuenta de unidades y están a 0 («Sin unidades») o en su mínimo o por debajo («Bajo mínimo»). En los productos propone `sugerido`: lo que falta para llegar al doble del mínimo, y al menos 1. El mensaje para el proveedor lo escribe el navegador con lo que marque el personal y lo abre en WhatsApp (`https://wa.me/<número>?text=...`) o en el programa de correo (`mailto:`): **el servidor no envía nada ni llama a ningún servicio de fuera**.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/proveedores` | Personal | Todos por nombre, con cuántos `ingredientes` y `productos` se le piden |
| `GET` | `/proveedores/lista-compra` | Personal | `[{ "proveedor": {...} \| null, "lineas": [{ "tipo": "INGREDIENTE" \| "PRODUCTO", "id", "nombre", "motivo", "unidades", "minimo", "sugerido" }] }]`; solo salen los proveedores con algo que pedir |
| `POST` | `/proveedores/recibir` | Personal | Ha llegado el pedido: `{"proveedorId", "productos": [{"id", "unidades"}], "ingredientes": [ids]}`. Suma las unidades (de 1 a 1.000 por producto, sin pisar lo vendido mientras tanto) y deja los ingredientes en `DISPONIBLE`. Primero lo comprueba todo: un producto que no lleva la cuenta de unidades, uno repetido o nada marcado dan `400` y no cambia nada. Responde `{"cambios": ["Coca-Cola +24", "Cebolla disponible"]}`. Auditoría `COMPRA_RECIBIDA` |
| `POST` | `/proveedores` | Administradores | Alta (`{"nombre", "telefono", "correo", "notas"}`; vacío es «sin»). Auditoría `PROVEEDOR_EDITADO` |
| `PUT` | `/proveedores/{id}` | Administradores | Cambia sus datos. Auditoría `PROVEEDOR_EDITADO` con el antes y el después |
| `DELETE` | `/proveedores/{id}` | Administradores | Lo borra; sus ingredientes y productos se quedan sin proveedor. Auditoría `PROVEEDOR_EDITADO` |

Cada alta, cambio o borrado manda el aviso `proveedor` por `/eventos/personal`; recibir manda los de `producto` e `ingrediente`.

### 3.8. Productos · `/productos`

El listado y la creación se sirven en `/productos/` (con barra final).

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/productos/`, `/productos/{id}` | Carta completa, o un producto, con su categoría (`BEBIDA`, `ENTRANTE`, `TAPA`, `POSTRE`) y `agotado` (solo con el stock encendido; las unidades no salen). Público |
| `GET` | `/productos/agotados` | Ids de lo que ahora no se puede pedir (agotado a mano, sin unidades o, con los ingredientes encendidos, sin un ingrediente que no se puede quitar); vacía con el stock apagado. Público: la carta abierta lo pide cada 30 s |
| `GET` | `/productos/ingredientes-agotados` | Nombres de los ingredientes agotados; vacía con los ingredientes apagados. Público: la carta abierta lo pide junto al anterior |
| `POST` | `/productos/` | Crea un producto (datos y, opcionalmente, imagen). **Solo administradores** |
| `PUT` | `/productos/{id}` | Actualiza un producto y, si se envía, su imagen. **Solo administradores** |
| `DELETE` | `/productos/{id}` | Elimina un producto y su imagen. **Solo administradores** |

Cada producto puede llevar `nombrePt`, `nombreEn`, `descripcionPt` y `descripcionEn` para la carta en portugués e inglés (hasta 100 y 500 caracteres; en blanco se guardan como `null` y la carta usa el español). Con `APP_SEED_DEMO=true`, `demo/demo-traducciones.sql` rellena en cada arranque los productos de demostración que aún no tienen ninguna traducción.

Cada producto lleva `alergenos`: la lista de los 14 de declaración obligatoria (`GLUTEN`, `CRUSTACEOS`, `HUEVOS`, `PESCADO`, `CACAHUETES`, `SOJA`, `LACTEOS`, `FRUTOS_DE_CASCARA`, `APIO`, `MOSTAZA`, `SESAMO`, `SULFITOS`, `ALTRAMUCES`, `MOLUSCOS`) que contiene, en ese orden, o `null` si el bar aún no los ha indicado. `[]` significa indicados y ninguno: no es lo mismo que `null`. Se guardan en `producto_alergenos` y en la columna `productos.alergenos_declarados`.

Cada producto lleva también `ingredientes`: una lista de `{ "nombre", "quitable" }` en el orden de la carta (hasta 20, de hasta 40 caracteres, sin comas ni repetidos), escritos por el bar en español y guardados en el catálogo de ingredientes (ver [3.6](#36-ingredientes--ingredientes)). Con los ingredientes encendidos, cada uno lleva además `agotado` (solo de lectura). Al pedir, cada línea puede llevar `sin` (los ingredientes que el cliente quita) y `nota` (hasta 100 caracteres). El servidor solo acepta quitar ingredientes quitables de ese producto (si no, `400`), los guarda con el nombre que les dio el bar y en su orden, y deja la nota en una sola línea; el precio no cambia.

### 3.9. Pedidos y comandas · `/pedidos`

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/pedidos`, `/pedidos/{id}` | Pedidos para sala, cocina y administración. **Empleados y administradores** |
| `POST` | `/pedidos` | Crea un pedido con su modalidad: `MESA`, `RECOGER` o `DOMICILIO`. Público: un pedido sin sesión queda sin usuario. El total lo calcula el servidor con los precios de la carta. `400` si el local no acepta esa forma de pedir o el pago en efectivo (ajustes del local), o si el código postal de un pedido a domicilio no es de la zona de reparto. `409` si esa forma de pedir está en pausa o fuera del horario de pedidos (ver [3.11](#311-pausa-horario-y-tiempo-estimado--pedidosdisponibilidad)). Guarda `hora_estimada` y, a domicilio, `codigo_postal` |
| `PUT` | `/pedidos/{id}` | Cambia solo lo que se envía: el paso (adelante a cualquiera de su tipo o uno atrás, ver [sección 5](#5-ciclo-de-vida-de-un-pedido)), el cobro en efectivo (cobrar o anular el cobro), la dirección o el teléfono. `400` con el motivo si el paso no es de su tipo, se vuelve más de uno, se pone `CANCELADO`, se toca el cobro de un pago con tarjeta o el pedido está cancelado. Volver un paso, cobrar y anular un cobro quedan en la auditoría. El total no se edita. **Empleados y administradores** |
| `POST` | `/pedidos/{id}/cancelar` | Cancela con `{motivo, nota}` (`AGOTADO`, `CLIENTE_SE_HA_IDO`, `ERROR_AL_PEDIR` u `OTRO`; nota de hasta 140 caracteres) en cualquier paso antes de entregarlo. Devuelve el pago con tarjeta en Stripe; uno en efectivo ya cobrado queda `DEVUELTO` y la respuesta trae `aviso` («Devuelve 12,50 € en efectivo al cliente»), también si Stripe no lo ha podido devolver. `409` si ya está entregado o cancelado. En la auditoría. **Empleados y administradores** |
| `GET` | `/pedidos/{id}/seguimiento?t=TOKEN` | El pedido para quien lo hizo, con el token de su enlace (o con su sesión), sin teléfono, dirección ni usuario. Sin token válido, `404`, como si no existiera. **Público** |
| `POST` | `/pedidos/{id}/seguimiento/cancelar` | Quien hizo el pedido lo cancela con `{token}` (o con su sesión) mientras está `PENDIENTE` y dentro de los minutos de los ajustes (`cancelacionClienteMinutos`, 2 por defecto). `409` pasado ese tiempo, `404` sin token válido. En la auditoría. **Público** |
| `GET` | `/pedidos/pendientes-efectivo` | Pedidos con pago en efectivo aún pendiente. **Empleados y administradores** |
| `GET` | `/pedidos/mis-pedidos` | Seguimiento de los pedidos del usuario con sesión, con el token de cada enlace y hasta cuándo puede cancelarlo (`cancelable_hasta`) |
| `GET`, `PUT`, `DELETE` | `/pedidos/disponibilidad`… | Pausa, horario y tiempo estimado de cada forma de pedir: ver [3.11](#311-pausa-horario-y-tiempo-estimado--pedidosdisponibilidad) |

Los pedidos no se borran ni se editan por partes: no hay `DELETE /pedidos/{id}` ni escritura en `/detalles_pedidos`, y la antigua `/seguimientos` (que creaba pedidos con el precio que llegara) ya no existe. La respuesta al crear un pedido lleva `token_seguimiento`, `cancelable_hasta` y `hora_estimada` (también el seguimiento y la lista de pedidos).

Con `metodo_pago` `TARJETA`, el pedido lleva `pago_id` (el pago ya cobrado en Stripe) y solo se crea si `VerificacionPago` lo da por bueno ([3.10](#310-pago-con-tarjeta--pagos)). El `estado_pago` que mande el cliente no cuenta nunca: en efectivo queda `PENDIENTE`.

### 3.10. Pago con tarjeta · `/pagos`

Stripe (PaymentIntents), en **modo de pruebas** de serie y en modo real con las claves de cada bar ([guía](pagos-stripe.md)). Los datos de la tarjeta van del navegador a Stripe, nunca a BarHub; el servidor crea el intento de pago y, al crear el pedido, comprueba el pago en Stripe con la clave secreta.

| Método | Ruta | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/pagos/configuracion` | Público | `{tarjeta, clavePublica, pruebas}`: si hay pago con tarjeta y la clave publicable para Stripe.js |
| `POST` | `/pagos/intento` | Público (con sesión si el pedido va a ir con ella) | Con `{detalles: [{id_producto, cantidad}], tipoPedido, codigoPostal}` (el tipo es opcional; con él se comprueban antes las reglas del local para ese tipo, como el mínimo a domicilio, la zona de reparto, la pausa y el horario, y no se cobra lo que no se va a poder pedir: `400` o `409`), crea el intento de pago por el total que calcula el servidor con los precios de la carta (el que mande el navegador se ignora) y responde `201` con `{id, clientSecret, importe}`. Hace falta `aceptaCondiciones: true` (la casilla de las condiciones de venta; sin ella, `400`, y la versión aceptada va en los metadatos del intento, `barhub_condiciones`). Más de 10 intentos en 10 minutos desde la misma IP o la misma cuenta, `429`. Sin claves de Stripe, `503` |
| `POST` | `/pagos/webhook` | Público, con la firma de Stripe | Avisos de Stripe (`payment_intent.succeeded`, `charge.refunded` y `charge.dispute.created`). Solo se leen con la cabecera `Stripe-Signature` válida y reciente (5 minutos) para el secreto `STRIPE_WEBHOOK_SECRET`: sin firma, con otra o antigua, `400`; sin secreto, `503`. Responde `200` aunque el aviso no sea de BarHub, para que Stripe no lo repita |

Al crear el pedido, `VerificacionPago` exige, por este orden: claves de Stripe (`503`), un `pago_id` con formato `pi_...` (`400`), que no lo use ya otro pedido (`409`; `pedidos.pago_id` es único), que exista en Stripe (`400`), que sea del mismo usuario (o de un anónimo, si el pedido es anónimo) (`403`), que esté cobrado (`succeeded`, si no `402`) y que sea por el mismo importe, en euros y para los mismos productos (`409`, y el pago **se devuelve** al momento). Usuario y productos van en los metadatos del intento (`barhub_usuario` y una huella SHA-256 del carrito), así que un pago no sirve para otro carrito del mismo importe ni para otra persona.

Las claves salen de `STRIPE_SECRET_KEY` y `STRIPE_PUBLISHABLE_KEY`, y el secreto de los avisos de `STRIPE_WEBHOOK_SECRET`. Con `app.pagos.solo-pruebas=true` (por defecto, `APP_PAGOS_SOLO_PRUEBAS`) solo se aceptan claves de pruebas: con unas reales, la tarjeta queda desactivada y se anota en el log. En modo real hacen falta las dos claves reales y el secreto del webhook (`whsec_...`); si falta alguna, la tarjeta queda desactivada. Sin claves, solo se puede pagar en efectivo.

**Pagos sin pedido.** Con el aviso `payment_intent.succeeded`, el pago se anota en `pagos_sin_pedido`. Si a los 20 minutos (`APP_PAGOS_SIN_PEDIDO_MINUTOS`, mínimo 5) sigue sin pedido (el cliente cerró el navegador justo después de pagar), `PagosSinPedido` lo devuelve en Stripe (revisa cada 5 minutos y reintenta las devoluciones que fallan, con un error en el log al tercer fallo) y ese pago ya no sirve para crear un pedido (`409`, «Este pago se devolvió porque el pedido no llegó a hacerse»). Las devoluciones llevan clave de idempotencia (`barhub-devolucion-<pago>`), así que reintentar no devuelve dos veces. Con `charge.refunded` por el importe entero (una devolución hecha desde el panel de Stripe), el pedido pagado pasa a `DEVUELTO`; una devolución parcial solo se anota en el log. Un contracargo (`charge.dispute.created`) se anota como error en el log para que el bar lo atienda en Stripe.

Si la forma de pedir se pausa (o se acaba su horario) mientras el cliente paga, el pedido no se crea: el pago se devuelve al momento y la respuesta es `409` con «El pago con tarjeta se ha devuelto». El personal no tiene pausa ni horario.

### 3.11. Pausa, horario y tiempo estimado · `/pedidos/disponibilidad`

`DisponibilidadPedidos` (paquete `ajustes`) dice, para cada forma de pedir, si ahora se puede pedir y cuánto se tarda. Se puede pedir si el local la acepta, no está en pausa y está dentro del horario de pedidos (hora de Madrid). La pausa y los minutos de más viven en la tabla `ritmo_pedidos`, una fila por forma de pedir; el horario, la zona de reparto y los minutos base, en los ajustes del local ([3.12](#312-ajustes-del-local--ajustes)). Todo vale para los clientes: el personal puede crear pedidos aunque esté en pausa o fuera de horario.

- **Pausa.** Con motivo (hasta 80 caracteres, lo ve el cliente) y, si se quiere, la hora de vuelta (`"21:30"`: la próxima vez que sean las 21:30). Llegada esa hora se reanuda sola, sin tarea programada: la pausa con la hora pasada ya no cuenta.
- **Horario de pedidos.** Por día de la semana, hasta dos franjas (`13:00-16:00` y `20:00-23:30`); una franja que acaba antes de empezar sigue al día siguiente. Sin horario, se puede pedir siempre. `cierreAntesMinutos` cierra la recogida y el domicilio ese tiempo antes del final de cada franja (para que dé tiempo a hacerlos); en mesa no.
- **Tiempo estimado.** Minutos base de cada forma (`minutosRecoger` 20 y `minutosDomicilio` 40 por defecto; `minutosMesa` 0, sin estimación) más los minutos de más que pone el personal cuando hay jaleo (de 0 a 120, de 10 en 10 en la web; se quedan hasta que alguien los quite). Cada pedido guarda su `hora_estimada` al crearse; cambiar los minutos después no la mueve.

Fuera de horario o en pausa, crear el pedido o el intento de pago da `409` con el motivo y cuándo se vuelve a poder pedir («Ahora mismo no aceptamos pedidos a domicilio: sin repartidor. Se puede volver a pedir a las 21:30.»).

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/pedidos/disponibilidad` | Público | Un estado por forma de pedir: `{tipo, admite, abierto, cerrado (DESACTIVADO, PAUSA, HORARIO o null), motivoPausa, pausaHasta, abre, minutos, minutosBase, minutosExtra}`. `abre` es cuándo se vuelve a poder pedir; `minutos`, el tiempo estimado (o `null`). La carta lo pide al abrirse y cada minuto |
| `PUT` | `/pedidos/disponibilidad/{tipo}/pausa` | Personal | Pausa con `{"motivo", "hasta"}` (los dos opcionales). `400` si la hora no es `HH:MM`, `404` si la forma de pedir no existe. Auditoría `PEDIDOS_PAUSADOS` |
| `DELETE` | `/pedidos/disponibilidad/{tipo}/pausa` | Personal | Reanuda. Auditoría `PEDIDOS_REANUDADOS` |
| `PUT` | `/pedidos/disponibilidad/{tipo}/minutos-extra` | Personal | `{"minutos": 10}`, de 0 a 120. Auditoría `TIEMPO_ESTIMADO_CAMBIADO` |

Cada cambio manda el aviso `ritmo` por `/eventos/personal`, para que la pantalla de comandas abierta en otro dispositivo lo vea.

### 3.12. Ajustes del local · `/ajustes`

Lo que cambia de un bar a otro y el bar contesta en el formulario de alta: nombre, presentación y horario (en español, y opcionalmente en portugués e inglés), dirección, enlace de Google Maps, teléfono, correo, redes sociales, carrusel de la portada, formas de pedir (en mesa, para recoger, a domicilio), condiciones de los pedidos a domicilio (pedido mínimo, no solo bebidas y zona de reparto por códigos postales), horario de pedidos y tiempo estimado de cada forma de pedir, pago en efectivo, caja, pantalla de cocina, cuentas de cliente, colores y datos del aviso legal (titular y NIF). Es una sola fila; mientras el administrador no guarda la suya, se devuelven los del bar de demostración. Todo es público, porque sale en la web del bar.

Al guardar se envían todos los campos. El servidor quita los espacios sobrantes, deja en `null` los vacíos y lo comprueba todo: longitudes, teléfono, correo, colores `#RRGGBB`, NIF de 9 caracteres, enlaces `https` solo de Google Maps y de cada red social (por su dominio, sin usuario ni puerto) al menos una forma de pedir, un pedido mínimo a domicilio de 0 a 500 € con dos decimales como mucho (0 es no tener mínimo), el horario de pedidos (los siete días, hasta dos franjas `HH:MM` por día que no se pisen y al menos una en la semana, o `null` para pedir siempre), los minutos antes del cierre (de 0 a 120), los minutos de cada forma de pedir (de 0 a 180) y la zona de reparto (hasta 100 códigos postales de cinco cifras; vacía es repartir en cualquiera). Si algo no vale, responde `400` con `errores`, una frase por problema, y no guarda nada. Cada cambio queda en la auditoría como `AJUSTES_CAMBIADOS`, con los campos que han cambiado (o la imagen subida o quitada).

Las imágenes del local se guardan en `app.upload.local` (`/data/uploads/local/` en Docker, volumen `uploads_local`) con el nombre del hueco y un sufijo aleatorio. La comprobación de las imágenes subidas es común a productos, fotos de perfil y fotos del local (`ImagenesSubidas`).

El servidor también los respeta (`ReglasDelLocal`), no solo la web: rechaza los pedidos de una forma que el local no acepta y en efectivo si solo acepta tarjeta (`400`), los pedidos a domicilio cuyos productos no llegan al mínimo o que son solo bebidas si el local lo pide (`400`, con los precios de la carta, no con los del navegador; y antes de cobrar, en el intento de pago), los pedidos a domicilio sin código postal o con uno fuera de la zona de reparto (`400`), los pedidos de clientes con la forma de pedir en pausa o fuera del horario de pedidos (`409`), el registro de clientes sin cuentas de cliente (`403`) y abrir la caja si el local cobra con su TPV (`409`). Cerrar una caja abierta se deja siempre.

**Funciones.** Las partes grandes de BarHub que el local enciende o apaga están en el enumerado `Funcion` (paquete `ajustes`): pantalla de cocina, caja de BarHub, cuentas de cliente, cuenta de la mesa por comensal, stock de productos, ingredientes y proveedores, y mapa de mesas. El carrusel de la portada es una casilla más de los ajustes, sin reglas en el servidor. Cada una sabe su casilla de los ajustes, el motivo que se da cuando está apagada y, si la tiene, lo que necesita encendido: la cuenta por comensal necesita el pedido en mesa y los ingredientes, el stock de productos, y los ajustes no se guardan con una función encendida sin lo que necesita (`400`). `ReglasDelLocal.activa(funcion)` la consulta. Apagada, el servidor la rechaza: abrir la caja (`409`), registrarse (`403`), cobrar a un comensal (`409`), la pantalla de stock, los ingredientes, los proveedores o el plano (`409`); sin cuenta por comensal, además, el nombre del comensal de los pedidos en mesa no se guarda. La pantalla de cocina no tiene rutas propias en el servidor (lee y cambia los pedidos como el resto del personal): sin ella, la web no la abre y la sala enseña los pedidos en curso para avanzarlos. Apagar una función no borra sus datos.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/ajustes` | Público | Ajustes del local |
| `PUT` | `/ajustes` | Admin | Guarda todos los ajustes salvo las imágenes; `400` con `errores` si alguno no es válido |
| `GET` | `/ajustes/acceso` | Admin | `{dosPasosObligatoria}`: si el personal tiene que usar la verificación en dos pasos. Va aparte porque los demás ajustes son públicos |
| `PUT` | `/ajustes/acceso` | Admin | La exige o la deja opcional (exige reautenticación y queda en la auditoría) |
| `POST` | `/ajustes/imagenes/{hueco}` | Admin | Sube la imagen de un hueco (`logo`, `carrusel1`, `carrusel2`, `carrusel3` o `interior`), en `multipart/form-data` con la parte `file`: jpg, png o webp de hasta 5 MB, comprobando la extensión, el tipo y la firma del fichero. Borra la anterior. `404` si el hueco no existe |
| `DELETE` | `/ajustes/imagenes/{hueco}` | Admin | Quita la imagen del hueco y borra el fichero; la web vuelve a la de demostración |

### 3.13. Caja y turnos · `/caja`

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/caja/actual` | Estado de la caja abierta |
| `GET` | `/caja/historial` | Histórico de turnos |
| `POST` | `/caja/abrir` | Abre turno registrando el monto inicial. `409` si el local no usa la caja de BarHub (cobra con su TPV) |
| `PUT` | `/caja/cerrar` | Cierra turno calculando ventas en efectivo y tarjeta, efectivo real y descuadre |

### 3.14. Registro de jornada · `/turnos`

El turno de un empleado empieza al iniciar sesión. Termina con «Terminar turno» o, si no lo pulsa, cuando ya no le queda ninguna sesión abierta: una tarea cada 5 minutos lo cierra con la hora de su última actividad real, no con la caducidad de la sesión.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/turnos/actual` | Empleado o admin | Su turno en curso, o `204` si no tiene |
| `POST` | `/turnos/terminar` | Empleado o admin | Registra la salida ahora; `409` si no hay turno abierto |
| `GET` | `/turnos?desde=AAAA-MM-DD&hasta=AAAA-MM-DD` | Admin | Turnos del rango (por defecto, los últimos 7 días; como mucho un año) |

### 3.15. Registro de auditoría · `/auditoria`

Los endpoints que cambian algo importante llevan `@Auditar(AccionAuditoria.X)`. Al terminar la petición, `AuditoriaInterceptor` guarda quién (de la sesión, o el nombre escrito en un login), la acción, el resultado según la respuesta (`2xx` correcto, `429` bloqueado, otros `4xx` rechazado, `5xx` error), la IP, la petición y, si el endpoint los añade con `Auditoria.objetivo()` y `Auditoria.detalle()`, sobre quién se actuó y qué cambió. Va antes que la reautenticación, así que también queda la acción que esta para. Los `403` de Spring Security por rol se anotan como `ACCESO_DENEGADO` (`AccesoDenegadoAuditado`). Cada entrada se guarda en su propia transacción y un fallo al guardarla no afecta a la respuesta. Se borran pasados `app.auditoria.dias` (365). Antes de guardarla, deja en el log la línea del SOC `evento=auditoria accion=... resultado=... ip=...`, sin usuario ni detalle ([seguridad.md](seguridad.md#5-soc-detección-y-alertas)); con Docker Compose el log va también en JSON a `/var/log/barhub/backend.log`.

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/auditoria?desde&hasta&usuario&accion&resultado&pagina&tamano` | Admin | Entradas del rango (por defecto, los últimos 7 días), de la más reciente a la más antigua, 50 por página (como mucho 100). `usuario` busca una parte del nombre sin distinguir mayúsculas |

### 3.16. Administración · `/usuarios`, `/roles`, `/detalles_pedidos`

| Método | Endpoint | Quién | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` / `POST` | `/usuarios/` | Admin | Listado de usuarios y alta (también del personal), con foto opcional (`multipart`) |
| `GET` / `PUT` | `/usuarios/{id}` | Admin, o el propio usuario | Datos de un usuario y su edición. Quien no es administrador solo ve y edita los suyos (`404` con cualquier otro id), y sus roles y su correo no cambian aunque los envíe: el correo se cambia con enlace (`/perfil/correo`) |
| `DELETE` | `/usuarios/{id}` | Admin | Baja de un usuario y de su foto |
| `DELETE` | `/usuarios/{id}/dos-factores` | Admin | Restablece la verificación en dos pasos de un empleado que ha perdido el móvil: la tendrá que configurar de nuevo |
| `GET` | `/roles/` | Admin | Roles disponibles |
| `GET` | `/detalles_pedidos/...` | Empleado o admin | Líneas de los pedidos, solo de lectura, también por pedido (`/detalles_pedidos/pedido/{pedidoId}`) |

### 3.17. Subida de imágenes (productos y perfiles)

| Control | Detalle |
| :--- | :--- |
| Extensión | Lista blanca: `jpg`, `jpeg`, `png`, `webp` |
| Tipo declarado | `Content-Type` de tipo `image/*` |
| Contenido real | Comprobación de la firma del archivo (magic bytes) |
| Tamaño | 5 MB por archivo y 6 MB por petición |
| Nombre | Generado por el servidor con sufijo aleatorio; nunca el del cliente |
| Ruta | Normalizada y comprobada dentro de la carpeta de destino |
| Sustitución y borrado | La imagen anterior se elimina solo tras guardar la nueva; también al borrar el registro |

### 3.18. Avisos en tiempo real · `/eventos`

| Método | Ruta | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/eventos/personal` | Empleados y administradores | Flujo `text/event-stream` con un aviso por cada cambio de un pedido, de sus líneas, de una mesa, del stock de un producto, de un ingrediente, de un proveedor, del plano del local (`plano`) o de la pausa y los minutos de más de una forma de pedir (`ritmo`) |
| `GET` | `/eventos/mis-pedidos` | Cualquier usuario con sesión | Solo los cambios de los pedidos de ese usuario |

Ver [Actualización de datos](#6-actualización-de-datos).

### 3.19. Avisos de la política de seguridad de contenido · `/csp-informe`

| Método | Ruta | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/csp-informe` | Público | El navegador avisa de lo que ha bloqueado la CSP de Caddy (`report-uri`). Se anota en el log con el prefijo `CSP:` (directiva, recurso bloqueado, página y fichero de origen). Lee como mucho 16 KB, recorta cada campo a 200 caracteres sin saltos de línea, anota como mucho 60 avisos por minuto y responde siempre `204` |

### 3.20. Facturas · `/facturas`

Con la función **Facturas VERI\*FACTU** encendida (`Funcion.FACTURAS`, necesita la caja, el titular y un NIF válido), `Facturacion` genera un registro de facturación cada vez que cambia el pago de un pedido: factura simplificada (`F2`, serie `T` del año) al cobrarlo, rectificativa por la diferencia (`R5`, serie `R`) al devolverlo y anulación al deshacer un cobro en efectivo. Va en la misma transacción que el cambio del pedido. Cada registro lleva la huella SHA-256 del anterior; se generan de uno en uno con la fila de `cadena_facturas` bloqueada. Un pedido de más de 3.000 € no lleva factura simplificada. `EnvioAeat` envía cada 30 s los registros pendientes al servicio VERI*FACTU (SOAP con el certificado del local, `ClienteAeatHttp`; mensaje en `MensajeAeat`), hasta 1.000 por envío y respetando la espera que marca la AEAT; sin respuesta, reintenta cada vez más espaciado. `SistemaInformatico` lleva el nombre, código y versión del sistema y los datos del fabricante. Detalle en [facturas-verifactu.md](facturas-verifactu.md).

| Método | Ruta | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/facturas?pagina=0` | Empleado, Admin | Libro de registros, del más nuevo al más antiguo, de 50 en 50: `{registros, hayMas}` |
| `GET` | `/facturas/{id}` | Empleado, Admin | Una factura o rectificativa para imprimir: emisor, número, líneas, base, tipo y cuota del IVA, total, si está anulada, la dirección del QR de la AEAT (`qr`) y la leyenda `VERI*FACTU` |
| `GET` | `/facturas/pedido/{id}` | Público con `?t=` del seguimiento (o la sesión de quien lo hizo); personal sin él | Las facturas del pedido (la factura y, si se devolvió, su rectificativa). Sin acceso, `404` como si no existiera |
| `GET` | `/facturas/cadena` | Admin | Recalcula todas las huellas: `{registros, correcta, error}`, con el primer registro que no cuadra |
| `GET` | `/facturas/envio` | Admin | Cómo va el envío a la AEAT (`envio`: si está activo o qué falta, entorno, pendientes, fallos seguidos, último envío y CSV, caducidad del certificado) y los registros que hay que subsanar (`porSubsanar`) |
| `POST` | `/facturas/{id}/subsanar` | Admin | Corrige un registro rechazado (o un alta aceptada con errores) con otro nuevo de la misma factura; `409` si no se puede (aceptado, ya corregido, factura anulada) |
| `GET` | `/facturas/sistema` | Empleado, Admin | Datos de la declaración responsable: sistema, código, versión, fabricante, lugar y fecha, y si está completa |

### 3.21. Correo · `/correo`

`CorreoService` envía los correos (verificación, recuperación de la clave, cambio de correo) por el SMTP de `spring.mail.*`. Al arrancar avisa en el registro si el correo se queda en Mailpit o en `localhost` mientras la dirección pública es de verdad, o si el SMTP va sin cifrar (`MAIL_STARTTLS` o `MAIL_SSL`). Las conexiones al SMTP esperan como mucho 10 s. Guía: [correo.md](correo.md).

| Método | Ruta | Acceso | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/correo/estado` | Admin | Servidor, puerto, remitente, si es un SMTP de verdad (no Mailpit ni `localhost`) y si va cifrado |
| `POST` | `/correo/prueba` | Admin | Envía un correo de prueba al correo del propio administrador y espera la respuesta del servidor: `200`, `502` con lo que ha dicho el servidor si no lo acepta, `429` si no han pasado 30 s desde la anterior |

## 4. Roles y control de acceso

Se definen en la tabla `roles` (relación N:M con `users` mediante `user_roles`):

| Rol | Descripción |
| :--- | :--- |
| `ROLE_CLIENTE` | Usuario final: carta, pedidos, seguimiento y perfil |
| `ROLE_EMPLEADO` | Personal: comandas, mesas y sus cuentas, efectivo, caja, pausa y minutos de los pedidos, stock, estado de los ingredientes, lista de la compra y su turno. Verificación en dos pasos obligatoria, salvo que el local la deje opcional |
| `ROLE_ADMIN` | Gerencia: gestión completa, ajustes del local, plano, proveedores, catálogo de ingredientes, QR nuevos de las mesas, métricas, registro de jornada y auditoría. Verificación en dos pasos obligatoria, salvo que el local la deje opcional |

`ROLE_USER` existe en el enumerado, pero no se asigna.

El acceso se aplica a dos niveles: **backend** (Spring Security con el JWT y los roles de `UserDetailsImpl`) y **frontend** (`auth.guard.ts` / `role.guard.ts`). El backend es la barrera real; los guardas del frontend solo mejoran la experiencia.

**Denegación por defecto.** `SecurityConfig` solo deja sin sesión `/auth/**`, la lectura de la carta, las mesas y los ajustes del local, crear un pedido, ver si ahora se puede pedir (`GET /pedidos/disponibilidad`), la configuración y el intento de pago (`/pagos/configuracion` y `/pagos/intento`), los avisos de Stripe (`POST /pagos/webhook`, que se protege con su firma), las facturas de un pedido (`GET /facturas/pedido/{id}`, con el enlace de su seguimiento) y los avisos de la CSP; cada una de las demás rutas lleva su rol, y cualquier ruta no declarada se rechaza (`anyRequest().denyAll()`). Las operaciones de escritura llevan además `@PreAuthorize` por rol. Los intentos de acceder a pedidos o perfiles ajenos reciben un `404` uniforme.

## 5. Ciclo de vida de un pedido

Los estados dependen de la modalidad. El personal los cambia desde la pantalla de comandas:

| Modalidad | Recorrido |
| :--- | :--- |
| `MESA` | `PENDIENTE` (en cocina) → `PREPARADO` (listo) → `SERVIDO` |
| `RECOGER` | `PENDIENTE` → `LISTO_PARA_RECOGER` → `SERVIDO` (entregado) |
| `DOMICILIO` | `PENDIENTE` → `PREPARADO` → `DE_CAMINO` → `SERVIDO` (entregado) |

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE: POST /pedidos
    PENDIENTE --> PREPARADO: mesa o domicilio
    PENDIENTE --> LISTO_PARA_RECOGER: para recoger
    PREPARADO --> DE_CAMINO: domicilio
    PREPARADO --> SERVIDO: mesa
    DE_CAMINO --> SERVIDO
    LISTO_PARA_RECOGER --> SERVIDO
    SERVIDO --> [*]
    PENDIENTE --> CANCELADO: con motivo
    PREPARADO --> CANCELADO
    DE_CAMINO --> CANCELADO
    LISTO_PARA_RECOGER --> CANCELADO
    CANCELADO --> [*]
```

Los pasos los comprueba el servidor (`PasosPedido`): se avanza a cualquiera de los siguientes de su tipo (un camarero puede servir sin marcar Preparado) y se vuelve uno atrás, que queda en la auditoría. `CANCELADO` solo se alcanza con `POST /pedidos/{id}/cancelar` (personal, en cualquier paso antes de entregarlo) o `/seguimiento/cancelar` (el cliente, mientras está `PENDIENTE` y en los primeros minutos), y de ahí no se sale.

El **pago** sigue un flujo independiente (`estado_pago`):

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> COMPLETADO: cobro confirmado
    PENDIENTE --> RECHAZADO: pago fallido
    COMPLETADO --> PENDIENTE: cobro en efectivo anulado
    COMPLETADO --> DEVUELTO: pedido cancelado
```

Los pagos en efectivo quedan `PENDIENTE` hasta que un empleado los registra (`/pedidos/pendientes-efectivo`) y alimentan el cuadre de `/caja/cerrar`. Los pagos con tarjeta nacen `COMPLETADO`, porque el pedido solo se crea cuando Stripe ha cobrado (ver [3.10](#310-pago-con-tarjeta--pagos)). Con las facturas encendidas, pasar a `COMPLETADO` hace la factura, de `COMPLETADO` a `DEVUELTO` la rectificativa y de `COMPLETADO` a `PENDIENTE` la anulación ([3.20](#320-facturas--facturas)).

## 6. Actualización de datos

Las pantallas con estado cambiante (comandas, sala y plano, cuentas, pagos en efectivo, stock, ingredientes, proveedores y el seguimiento del cliente con sesión) se actualizan con **Server-Sent Events** (paquete `tiemporeal`). El aviso solo dice qué ha cambiado (`event: pedido`, `mesa`, `producto`, `ingrediente`, `proveedor`, `plano` o `ritmo`, y `data: {"id": 42}`); la pantalla vuelve a pedir los datos por los endpoints de siempre, que son los que comprueban los permisos. La base de datos sigue siendo la única fuente de la verdad.

```mermaid
sequenceDiagram
    participant Cl as Cliente
    participant API as Backend
    participant DB as MariaDB
    participant St as Empleado/Cocina

    St->>API: GET /eventos/personal (queda abierta)
    Cl->>API: GET /eventos/mis-pedidos (queda abierta)
    Cl->>API: POST /pedidos
    API->>DB: guarda pedido y detalles (commit)
    API-->>St: event: pedido {"id": 42}
    St->>API: GET /pedidos
    St->>API: PUT /pedidos/{id} (preparado)
    API->>DB: actualiza estado (commit)
    API-->>Cl: event: pedido {"id": 42}
    Cl->>API: GET /pedidos/mis-pedidos
```

| Pieza | Detalle |
| :--- | :--- |
| Origen de los avisos | `AvisoDeCambios`, un `@EntityListeners` de JPA en `Pedido`, `DetallePedido`, `Mesa`, `Cuenta` (avisa como `mesa`), `Zona` y `ElementoPlano` (`plano`) y `RitmoPedidos` (`ritmo`), publica un `CambioEnTiempoReal` al guardar o borrar. Así sale de cualquier ruta que cambie esos datos, sin tocar cada servicio. Los avisos de `producto`, `ingrediente` y `proveedor` los publican `StockService`, `IngredienteService` y `ProveedorService`, porque el cambio no siempre toca una entidad con escucha (unidades descontadas en bloque, por ejemplo) |
| Envío | `EventosEnTiempoReal` lo recibe con `@TransactionalEventListener(phase = AFTER_COMMIT)`: un cambio que hace rollback no se avisa |
| Canales | `PERSONAL` recibe todo; `CLIENTE` solo los pedidos cuyo dueño es ese usuario |
| Sesión | Cada 25 s se manda un latido (comentario SSE, mantiene la conexión a través de proxies) y se comprueba que la sesión sigue abierta, sin contar como actividad. Al cerrar sesión (también desde otra), cambiar la contraseña, activar o quitar la verificación en dos pasos o eliminar la cuenta, el servidor corta la conexión al momento (evento `SesionRevocada`, tras confirmar la transacción); si la sesión caduca, la corta el siguiente latido |
| Duración y límites | Cada conexión dura como mucho `app.tiempo-real.duracion` (5 min) y el navegador se vuelve a conectar con su token del momento. 5 conexiones por usuario (se cierra la más antigua) y `app.tiempo-real.maximo-conexiones` (500) en total; por encima, `503` |
| Hilos | `SseEmitter` usa el modo asíncrono de Spring MVC: una conexión abierta no ocupa un hilo de Tomcat. `SecurityConfig` deja pasar los despachos `ASYNC` porque la petición ya se autorizó al abrirla |
| Caddy | `reverse_proxy` entrega cada aviso al momento con `text/event-stream`, y `encode` no comprime ese tipo (comprimido llegaría a trozos) |

Con una sola instancia del backend basta con la memoria; con varias réplicas haría falta repartir los avisos con un broker compartido (por ejemplo, Redis).

## 7. Calidad del código

Tras la auditoría de SonarQube de la 2.0 se aplicó este plan (detalle en [auditorias.md](auditorias.md)):

- Eliminado `e.printStackTrace()`; excepciones centralizadas con respuestas HTTP estandarizadas.
- `equals()` y `hashCode()` implementados juntos en `UserDetailsImpl`.
- `PedidoServiceImpl` refactorizado para reducir la complejidad cognitiva.
- Enumerados reubicados en `model/enums`.
- Migración de `new Date()` a `java.time` / `Instant`.
- Respuestas de error genéricas: el cliente no recibe detalles internos y la causa queda solo en el log del servidor.
- Validación de entrada con Bean Validation (`@Valid`) en los DTO, para rechazar datos incorrectos con un `400` en lugar de fallar al guardar.
- Denegación por defecto y `@PreAuthorize` en las operaciones de escritura (ver sección 4).
- Pruebas dinámicas de la API en ejecución, con sus resultados en [evidencias/](evidencias/seguridad-2026-12-06.md).

Desde la 2.1, SonarCloud analiza cada push en el CI y su Quality Gate exige, sobre el código nuevo, fiabilidad, seguridad y mantenibilidad A, un 80 % de cobertura y como mucho un 3 % de duplicación. Al cerrar la 2.1 lo supera con 0 incidencias abiertas ([revisión](auditorias.md#revisión-del-28-de-noviembre-de-2026-cierre-de-la-21)). La pasada final de todas las pruebas está en [evidencias/cierre-2.1-2026-11-28.md](evidencias/cierre-2.1-2026-11-28.md).
