# Guía de uso del administrador

Esta guía cuenta lo que solo hace el administrador: dejar BarHub a la medida del bar (sus datos, su imagen, sus formas de pedir y las funciones que usa), mantener la carta, las mesas, los pedidos y el personal, dibujar el plano y mirar las métricas, la jornada y la auditoría. El administrador ve además todo lo del cliente ([guía del cliente](cliente.md)) y lo del personal ([guía del empleado](empleado.md)).

## Índice

1. [El menú Admin y el panel](#1-el-menú-admin-y-el-panel)
2. [Productos, mesas, pedidos y usuarios](#2-productos-mesas-pedidos-y-usuarios)
3. [Ajustes del local](#3-ajustes-del-local)
4. [Funciones del local](#4-funciones-del-local)
5. [Horario y tiempos de pedidos](#5-horario-y-tiempos-de-pedidos)
6. [Stock, ingredientes y proveedores](#6-stock-ingredientes-y-proveedores)
7. [Plano del local](#7-plano-del-local)
8. [Métricas](#8-métricas)
9. [Registro de jornada](#9-registro-de-jornada)
10. [Auditoría](#10-auditoría)
11. [Acciones protegidas](#11-acciones-protegidas)

---

## 1. El menú Admin y el panel

El menú **Admin** de la barra superior solo sale a los administradores:

| Opción | Para qué |
| :--- | :--- |
| **Panel de Gestión** | Las tablas de productos, mesas, pedidos, detalles de pedido y usuarios |
| **Métricas** | Ventas y productos por periodo |
| **Registro de jornada** | Entradas, salidas y horas del personal |
| **Auditoría** | Quién hizo qué, cuándo y desde dónde |
| **Plano del local** | El dibujo de la sala (solo con la función **Mapa de mesas**) |
| **Ajustes del local** | Los datos, la imagen, las formas de pedir y las funciones del bar |

> En una instalación nueva con datos de demostración (`APP_SEED_DEMO=true`), el usuario `admin` se crea con la contraseña de `APP_SEED_ADMIN_PASSWORD` (al menos 8 caracteres), que no está en el repositorio ([primeros pasos](../primeros-pasos.md)). En un bar de verdad, sin datos de demostración, lo crea `APP_ADMIN_INICIAL_CLAVE` (al menos 12 caracteres); al dar de alta un bar con `infra/bares/bar.sh alta`, el usuario `admin` lleva la contraseña que enseña el alta ([varios bares](../../infra/bares/README.md)). Como el resto del personal, el administrador entra con **verificación en dos pasos** (salvo que el local la deje opcional, ver **Acceso del personal** en los ajustes): la primera vez la configura con su app y guarda sus códigos de recuperación ([guía del empleado](empleado.md#11-verificación-en-dos-pasos)). Su sesión se cierra tras 15 minutos sin actividad y, como mucho, a las 8 horas.

El **Panel de Administración** enseña cuatro indicadores (**Pedidos Totales**, **Mesas Disponibles** sobre el total, **Caja Total** de lo ya cobrado y **Estado Sistema**) y cinco accesos: **Detalles de Pedido**, **Gestionar Mesas**, **Gestionar Pedidos**, **Gestionar Productos** y **Gestionar Usuarios**.

<p align="center">
  <img src="../img/productos/panel-admin.png" alt="Panel de administración" width="760">
</p>
<p align="center"><em>Panel de administración, con el menú completo del personal arriba.</em></p>

## 2. Productos, mesas, pedidos y usuarios

Todas las tablas funcionan igual: buscador, cabeceras que ordenan, páginas de 10, 25, 50 o 100 filas, el recuento de registros y **Volver** al panel. Lo que se puede hacer en cada una cambia:

| Tabla | Ver | Crear | Editar | Borrar |
| :--- | :-: | :-: | :-: | :-: |
| **Productos** | Sí | Sí | Sí | Sí |
| **Mesas** | Sí | Sí | Sí | Sí |
| **Usuarios** | Sí | Sí | Sí | Sí |
| **Pedidos** | Sí | No: se hacen desde la carta | Solo el estado, el cobro, la dirección y el teléfono | No: se cancelan |
| **Detalles de pedido** | Sí | No | No | No |

### 2.1. Productos

<p align="center">
  <img src="../img/productos/admin3.png" alt="Listado de productos" width="760">
</p>
<p align="center"><em>Listado de productos de la carta.</em></p>

La tabla enseña nombre, descripción, precio, tipo e imagen. El buscador filtra por nombre, descripción o tipo. **Nuevo** abre el formulario **Gestión de Producto**:

| Campo | Qué es |
| :--- | :--- |
| Nombre, descripción y precio | Lo que se ve en la carta. Un cambio de precio queda en la auditoría |
| Tipo | Bebida, entrante, tapa o postre |
| Traducciones | Nombre y descripción en portugués y en inglés. Opcionales: lo que se deje en blanco sale en español |
| Alérgenos | Casilla **Información de alérgenos revisada** y, al marcarla, los 14 alérgenos de declaración obligatoria con su icono. Sin marcar, la carta dice «Alérgenos: pregunta al personal» y el producto no sale a quien filtra por alérgenos. Marcada sin ninguno, la carta dice que no lleva ninguno de declaración obligatoria |
| Ingredientes | Opcionales, hasta 20, escritos en español (la carta los traduce para el cliente; la cocina los ve siempre así). **Se puede quitar** marca los que el cliente puede pedir sin ellos (la cebolla de la tortilla). Los nuevos se añaden solos a **Ingredientes** |
| Imagen | JPG, PNG o WebP de hasta 5 MB, arrastrándola o eligiéndola. El servidor comprueba que de verdad es una imagen |

<p align="center">
  <img src="../img/productos/admin4.png" alt="Formulario de alta de producto" width="620">
</p>
<p align="center"><em>Formulario de alta de producto, con las traducciones y la casilla de alérgenos.</em></p>

**Ver** enseña el producto con los iconos de sus alérgenos y **Editar Registro**; **Editar** carga los datos y la imagen actual; **Eliminar** pide confirmación.

<p align="center">
  <img src="../img/productos/admin5.png" alt="Detalle de producto" width="620">
  &nbsp;&nbsp;
  <img src="../img/productos/admin6.png" alt="Edición de producto" width="620">
</p>
<p align="center"><em>Detalle de un producto y edición de las croquetas: traducciones, alérgenos revisados (gluten, huevos y lácteos) e imagen actual.</em></p>

### 2.2. Mesas

**Nueva Mesa** y **Editar** piden el **número de la mesa** (el que ven los clientes y el camarero, «Mesa 7», del 1 al 999 y sin repetir; vacío, el siguiente libre) y el estado. Borrar una mesa la quita también del plano. El QR de cada mesa se ve y se renueva desde **Estado mesas** ([guía del empleado](empleado.md#24-el-qr-de-la-mesa)).

### 2.3. Pedidos y detalles

<p align="center">
  <img src="../img/productos/pedidos-admin.png" alt="Gestión de pedidos" width="760">
</p>
<p align="center"><em>Gestión de pedidos: uno para recoger, uno a domicilio y uno en mesa.</em></p>

**Gestionar Pedidos** se filtra por estado y se ordena por fecha o importe. Los pedidos no se crean ni se borran desde aquí: se hacen en la carta y, si no salen, se **cancelan** con su motivo, como en las comandas. **Editar** solo cambia el **estado** (volver atrás queda en la auditoría), el **cobro** (cobrarlo o anular el cobro de uno en efectivo), la **dirección de entrega** y el **teléfono de contacto**; los productos y el total no se tocan. Debajo está **Cancelar el pedido**, con su motivo y una nota opcional; si se pagó con tarjeta, el pago se devuelve.

**Detalles de Pedido** enseña las líneas de cada pedido, solo para consultar.

### 2.4. Usuarios y personal

La tabla de usuarios dice el rol de cada cuenta y si tiene activa la verificación en dos pasos.

<p align="center">
  <img src="../img/productos/usuarios.png" alt="Gestión de usuarios" width="760">
</p>
<p align="center"><em>Gestión de usuarios: el administrador, una clienta y una empleada.</em></p>

- **Alta de un empleado.** **Crear Nuevo** abre el formulario: usuario, correo, contraseña inicial, rol **EMPLEADO** y sus datos. Las cuentas que crea el administrador no necesitan confirmar el correo. En su primera entrada, el empleado configura su verificación en dos pasos (si el local la exige).
- **Restablecer la verificación en dos pasos.** Si un empleado pierde el móvil y los códigos de recuperación, el icono **Restablecer verificación en dos pasos** de su fila se la quita y cierra sus sesiones. En su próxima entrada la configura de nuevo. La del propio administrador no se puede quitar así ([primeros pasos](../primeros-pasos.md#6-si-se-pierde-la-verificación-en-dos-pasos)).
- **Cambiar la contraseña o los roles** de otro usuario cierra todas sus sesiones abiertas.

<p align="center">
  <img src="../img/productos/usuario-alta.png" alt="Alta de un empleado" width="760">
</p>
<p align="center"><em>Alta de una empleada con el rol EMPLEADO.</em></p>

> Borrar un producto, una mesa o un usuario es definitivo: conviene mirarlo antes con **Ver**.

## 3. Ajustes del local

**Admin → Ajustes del local** deja BarHub a la medida del bar. Arriba está **Pedidos ahora** (pausar y sumar minutos, que se guarda al momento, como en las comandas: [guía del empleado](empleado.md#41-pedidos-ahora-pausar-y-sumar-minutos)); el resto es un formulario que se guarda con **Guardar ajustes**. Cada cambio queda en la auditoría.

<p align="center">
  <img src="../img/productos/pedidos-ahora.png" alt="Pedidos ahora en los ajustes" width="760">
</p>
<p align="center"><em>Pedidos ahora, arriba de los ajustes.</em></p>

| Sección | Qué se pone |
| :--- | :--- |
| **Tu local** | Nombre y dirección (obligatorios), enlace de Google Maps, teléfono para reservas y correo de contacto. Salen en la portada, la carta (recogida), el contacto y el ticket |
| **Presentación y horario** | El texto de la portada y el horario, en español (obligatorios) y, si se quiere, en portugués e inglés; vacíos, sale el español. El horario es solo texto: el que limita los pedidos está en [Horario y tiempos de pedidos](#5-horario-y-tiempos-de-pedidos) |
| **Redes sociales** | Instagram, Facebook, TikTok y X. Las vacías no salen |
| **Pedidos y pagos** | Qué formas de pedir acepta (**Pedido en mesa con QR**, **Pedido para recoger**, **Pedido a domicilio**; al menos una), el **pedido mínimo a domicilio**, **A domicilio, no solo bebidas**, **Pago en efectivo** (sin él, solo tarjeta) y los **minutos para que el cliente cancele** (de 0 a 10; 2 de serie; con 0, solo cancela el personal) |
| **Horario y tiempos de pedidos** | Ver [el apartado 5](#5-horario-y-tiempos-de-pedidos) |
| **Funciones** | Ver [el apartado 4](#4-funciones-del-local) |
| **Imágenes** | Logo, tres fotos del carrusel y la foto del local, en JPG, PNG o WebP de hasta 5 MB. Se guardan al elegirlas (**Subir** / **Quitar**); las que no se suben se ven como en la demostración |
| **Colores** | Color principal y de acento (`#RRGGBB`; vacíos, los de serie). Si el texto blanco se va a leer mal sobre el principal (contraste menor de 4,5:1) o el acento apenas se distingue, lo avisa antes de guardar |
| **Aviso legal** | Titular o razón social y NIF o CIF, que salen en el aviso legal y en el ticket: la ley obliga a que la web diga quién está detrás |
| **Acceso del personal** | Debajo de los ajustes: **Exigir la verificación en dos pasos** (encendida de serie). Apagada, el administrador y los empleados entran solo con su contraseña; quien quiera la activa en **Mi perfil → Seguridad**, y a quien ya la tiene se le sigue pidiendo hasta que se la quite. Al volver a encenderla, quien no la tenga la configura la próxima vez que entre. Se guarda al momento, pide confirmar que eres tú y queda en la auditoría. Si la apagas, déjala puesta al menos en tu cuenta de administrador: con ella se ve y se cambia todo |
| **Correo** | Debajo de los ajustes: el servidor de correo que usa el bar, si es de verdad y si va cifrado. **Enviarme un correo de prueba** lo manda a tu correo y dice si el servidor lo ha aceptado. Si pone que se queda en Mailpit, los correos de verificación y de la clave no llegan a nadie: ver [la guía del correo](../correo.md) |

## 4. Funciones del local

La sección **Funciones** enciende o apaga las partes grandes de BarHub. Una función apagada no sale en el menú, su pantalla no abre aunque se escriba la dirección (se vuelve al inicio con un aviso) y el servidor la rechaza. Apagarla no borra nada: al encenderla, sus datos vuelven.

| Función | Apagada |
| :--- | :--- |
| **Pantalla de comandas en cocina o barra** | No hay pantalla de comandas: los pedidos se avanzan y se cancelan desde la sala (**Estado mesas**, [pedidos en curso](empleado.md#23-pedidos-en-curso-sin-pantalla-de-comandas)) |
| **Caja de BarHub** | El bar cobra con su TPV: no hay caja ni arqueo, y el ticket sale como resumen del pedido |
| **Cuentas de cliente** | No hay registro: los clientes piden sin cuenta y siguen su pedido por su enlace |
| **Cuenta de la mesa por comensal** | No se pide el nombre al pedir en mesa y la cuenta se cobra entera. Necesita **Pedido en mesa con QR**: sin él se apaga sola y no se puede encender |
| **Stock de productos** (apagada de serie) | Todo se puede pedir y no hay pantalla **Stock**; las unidades y los agotados se guardan para cuando se encienda |
| **Ingredientes y proveedores** (apagada de serie) | Los ingredientes son solo informativos y no hay pantallas **Ingredientes** ni **Proveedores**; su estado y los proveedores se guardan. Necesita **Stock de productos**: sin él se apaga sola y no se puede encender |
| **Mapa de mesas** (apagada de serie) | No hay **Plano del local** y el camarero ve las mesas en lista; el plano dibujado se guarda |
| **Facturas VERI\*FACTU** (apagada de serie) | No se hacen facturas: el ticket de BarHub es un ticket simplificado y las facturas las hace el TPV del bar. Encendida, cada pedido cobrado tiene su factura simplificada con número y QR, a nombre del titular y con el NIF del aviso legal ([facturas](../facturas-verifactu.md)). Necesita **Caja de BarHub**. Las facturas se envían solas a Hacienda con el certificado del local; antes de encenderla en un bar real, el certificado tiene que estar en el servidor y el envío probado (ver la guía) |
| **Carrusel de fotos en la portada** | La portada no enseña las fotos grandes |

Las tres apagadas de serie también empiezan apagadas en el bar de demostración, aunque sus datos de ejemplo (unidades, ingredientes, proveedores y plano) ya están cargados: basta con encenderlas para probarlas.

## 5. Horario y tiempos de pedidos

**Pedidos ahora** es para el momento (una pausa, minutos de más). Lo de siempre está en la sección **Horario y tiempos de pedidos**:

| Ajuste | Qué hace |
| :--- | :--- |
| **Limitar los pedidos a un horario** | Si se marca, los clientes solo piden dentro de las franjas de cada día (hasta dos: comida y cena; hora de Madrid). Un día sin franjas no se pide. **Copiar el lunes a todos los días** rellena la semana de una vez. Una franja que acaba después de medianoche (`20:00` a `01:00`) se escribe tal cual. Fuera de horario la carta se ve, pero no deja pedir y dice cuándo se abre. Sin marcar, se pide a cualquier hora |
| **Dejar de pedir para recoger y a domicilio antes del cierre** | Minutos antes del final de cada franja en los que ya no se pide para recoger ni a domicilio, para que dé tiempo a hacerlo (en mesa se sigue pidiendo). Con 30 y cierre a las 23:30, se puede pedir hasta las 23:00 |
| **Tiempo estimado** | Minutos que se tarda de normal en cada forma de pedir (para recoger 20 y a domicilio 40 de serie; en mesa 0, que es no dar hora). El cliente lo ve en la carta y, al pedir, la hora («Hora estimada: 21:40»), que también sale en su seguimiento y en la comanda |
| **Zona de reparto: códigos postales** | Los códigos postales a los que se lleva a domicilio, separados por comas. Vacía, a cualquiera. Con zona, el cliente tiene que poner el código postal y la carta le avisa si no llega |

Los gastos de envío no están todavía ([hoja de ruta](../hoja-de-ruta.md)).

## 6. Stock, ingredientes y proveedores

El día a día del stock, los ingredientes y la lista de la compra es del personal ([guía del empleado](empleado.md#6-stock)). El administrador, además:

- Escribe los **ingredientes** de cada producto en su ficha ([2.1](#21-productos)) y, en **Ingredientes**, añade, renombra (cambia en todos los productos) y borra los que ya no lleva ninguno.
- En **Proveedores**, da de alta a cada proveedor (nombre, WhatsApp, correo y notas, como los días de reparto o el pedido mínimo), lo cambia o lo borra (sus cosas se quedan sin proveedor).
- Elige a quién se le pide cada ingrediente (columna **Proveedor** de **Ingredientes**) y cada producto (la de **Stock**).

El bar de demostración trae tres proveedores de ejemplo, con correos de `example.com` que no llegan a nadie.

## 7. Plano del local

Con la función **Mapa de mesas** encendida, **Admin → Plano del local** dibuja el local para que el camarero vea cada mesa en su sitio ([sala en plano](empleado.md#25-sala-en-plano)).

<p align="center">
  <img src="../img/productos/editor-plano.png" alt="Editor del plano" width="760">
</p>
<p align="center"><em>Editor del plano con una mesa elegida y sus datos a la derecha.</em></p>

- **Zonas**: el local se divide en zonas con el nombre que se quiera (Planta 1, Planta 2, Terraza 1…, hasta 12), cada una en su pestaña. **+ Zona** crea una con el primer nombre libre de la lista; sin nada elegido, el panel de la derecha deja cambiar el nombre (escribiéndolo o con los nombres rápidos), si se dibuja como **Interior** o como **Terraza** (los nombres de exterior la ponen sola como terraza), su tamaño en casillas y su orden (**Antes** / **Después**). **Borrar esta zona** pide confirmación, quita sus elementos y deja sus mesas **sin colocar** (no las borra).
- **Mesas**: **+ Mesa** crea una mesa con el siguiente número libre en un hueco de la zona; cada mesa se dibuja con una silla por plaza. Para pasar una mesa a otra zona, se elige y se cambia su **Zona**: va al primer hueco libre de esa zona. Las mesas sin colocar salen en una lista para ponerlas en la zona que se está viendo. Cada mesa tiene número (del 1 al 999 y sin repetir), forma (cuadrada, redonda o alargada), ancho, alto, giro de 0 o 90° y plazas. **Quitar del plano** la deja sin colocar; para borrarla del todo, desde **Gestionar Mesas**.
- **Elementos fijos**: **+ Barra**, **+ Puerta**, **+ Pared** y **+ Columna**, solo para orientarse.
- **Mover**: se arrastran con el ratón o el dedo y se ajustan a la rejilla. Con el teclado: se elige una con el tabulador, las **flechas** la mueven una casilla, **R** la gira, **Supr** la quita del plano y **Esc** la suelta.
- **Guardar el plano** guarda todo a la vez y el camarero lo ve al momento. No deja guardar si dos cosas se montan, algo se sale de su zona o dos mesas tienen el mismo número, y dice qué falla. Si otro administrador lo ha guardado mientras tanto, avisa y ofrece recargarlo (se pierden los cambios propios). Cerrar o recargar la pestaña con cambios sin guardar pide confirmación.

El bar de demostración trae un plano con dos zonas, Sala y Terraza. Las mesas que ya existían antes de la 2.2 tienen el número de su id.

## 8. Métricas

**Métricas y Analítica** enseña cómo va el negocio en el periodo elegido arriba a la derecha: **Hoy**, **Esta semana**, **Este mes**, **Este año** o **Histórico**. Todas las pestañas comparten cuatro cifras: **ingresos totales**, **total pedidos**, **ticket promedio** y **producto estrella** (el más vendido).

| Pestaña | Qué enseña |
| :--- | :--- |
| **Finanzas e ingresos** | Gráfico de líneas **Dinero generado vs tiempo** |
| **Productos y ventas** | **Top productos más vendidos** y el **Ranking de productos vendidos** (posición, producto, categoría y unidades), filtrable por **Bebidas**, **Tapas**, **Entrantes** o **Postres** |
| **Modalidad de pedidos** | Reparto de los pedidos entre **A domicilio**, **A recoger** y **En mesa** |
| **Todas las métricas** | Los tres bloques juntos |

<p align="center">
  <img src="../img/productos/metrica1.png" alt="Finanzas e ingresos" width="760">
</p>
<p align="center"><em>Evolución de los ingresos.</em></p>

<p align="center">
  <img src="../img/productos/metricas2.png" alt="Productos y ventas" width="440">
  &nbsp;&nbsp;
  <img src="../img/productos/metricas3.png" alt="Modalidad de pedidos" width="440">
</p>
<p align="center"><em>Productos más vendidos (izquierda) y reparto por forma de pedir (derecha).</em></p>

## 9. Registro de jornada

**Admin → Registro de jornada** (`/admin/registro-jornada`) enseña las entradas y salidas del personal. El turno empieza al iniciar sesión y termina con **Terminar turno**; si no se pulsa, se cierra solo con la última actividad cuando ya no quedan sesiones abiertas.

<p align="center">
  <img src="../img/productos/registro-jornada.png" alt="Registro de jornada" width="760">
</p>
<p align="center"><em>Registro de jornada de los últimos 7 días, con el turno de la empleada en curso.</em></p>

- **Periodo:** **Hoy**, **Últimos 7 días**, **Últimos 30 días** o fechas a mano con **Consultar**.
- **Tarjetas:** el total de horas del periodo y una por persona con sus horas y su número de turnos.
- **Tabla:** cada turno con su fecha, entrada, salida, duración y estado (**En curso**, **Terminado** o **Cerrado sin fichar**), por páginas.

## 10. Auditoría

**Admin → Auditoría** (`/admin/auditoria`) es el registro de lo que pasa en las cuentas y en la gestión del bar: sirve para investigar («¿quién cambió los roles de este empleado?», «¿quién canceló este pedido?», «¿alguien está probando contraseñas?») y para demostrar lo que ocurrió. Las entradas no se pueden cambiar ni borrar desde la aplicación y se borran solas al año.

| Columna | Qué dice |
| :--- | :--- |
| **Fecha** | Día y hora, con segundos |
| **Usuario** | Quién lo hizo. En un inicio de sesión fallido, el nombre que se escribió, exista o no la cuenta. En una cuenta eliminada, `eliminado-<número>` |
| **Acción** | Ver la lista de abajo |
| **Resultado** | **Correcto**, **Rechazado** (contraseña o código incorrectos, sin permiso, datos no válidos, falta confirmar la identidad), **Bloqueado** (demasiados intentos) o **Error** |
| **IP** | Desde dónde |
| **Detalle** | Sobre quién o qué se actuó (`usuario 12 (ana)`), qué cambió (`roles: CLIENTE -> EMPLEADO`, el precio o las unidades de antes y de después) y la petición (`PUT /usuarios/12`). Nunca contraseñas, códigos ni enlaces |

Qué acciones se guardan:

- **Cuentas:** inicio de sesión y su segundo paso, cierre de sesión, confirmación de identidad, registro, cambios de contraseña y de correo, verificación en dos pasos (activar, desactivar, códigos nuevos, restablecer), sesiones cerradas, datos descargados y cuenta eliminada.
- **Personal:** usuarios creados, editados y borrados, y **acceso denegado** (alguien con sesión intentó algo que su rol no permite).
- **Caja y cobros:** apertura y cierre de caja, pedidos cobrados y cobros anulados, cuentas de mesa cobradas, cerradas y pasadas a otra mesa.
- **Pedidos:** cancelaciones (con su motivo) y pasos atrás en el estado.
- **Carta y bar:** cambios de precio, de los ajustes del local y del plano, y QR de mesa renovados.
- **Stock y compra:** ajustes de stock, cambios de ingredientes y proveedores, y compras recibidas.
- **Pedidos ahora:** pausas, reanudaciones y cambios del tiempo estimado.

Por defecto se ven los últimos 7 días, con los mismos rangos rápidos que el registro de jornada. Se filtra por fechas, por usuario (basta con una parte del nombre), por acción y por resultado; hay 50 entradas por página.

<p align="center">
  <img src="../img/productos/auditoria.png" alt="Registro de auditoría" width="760">
</p>
<p align="center"><em>Auditoría de una instalación recién estrenada: el administrador entra y configura su verificación en dos pasos, da de alta a una empleada, que hace lo mismo, una clienta se registra y la caja se abre y se cierra.</em></p>

## 11. Acciones protegidas

Algunas acciones piden **confirmar que eres tú** (el código de la app o, sin la verificación en dos pasos, la contraseña) si han pasado más de 5 minutos desde que se inició sesión o desde la última confirmación: crear y borrar usuarios, editar a otro usuario (sus datos, su contraseña o sus roles), restablecer la verificación en dos pasos de un empleado, y las acciones delicadas del propio perfil (cambiar el correo, descargar los datos, cambiar la verificación en dos pasos). Así, una sesión que se haya quedado abierta en otro ordenador no basta para hacerlas.
