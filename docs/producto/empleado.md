# Guía de uso del empleado

Esta guía describe las vistas operativas disponibles para el personal del establecimiento. Los usuarios con rol de empleado acceden, además de a las vistas del cliente, a las secciones **Estado mesas**, **Pagos**, **Comandas** y **Caja**.

## Índice

1. [Entrada, turno y navegación](#1-entrada-turno-y-navegación)
2. [Estado de las mesas](#2-estado-de-las-mesas)
3. [Pagos en efectivo](#3-pagos-en-efectivo)
4. [Comandas](#4-comandas)
5. [Caja](#5-caja)
6. [Flujo de trabajo recomendado](#6-flujo-de-trabajo-recomendado)
7. [Desde el móvil](#7-desde-el-móvil)
8. [Stock](#8-stock)
9. [Ingredientes](#9-ingredientes)
10. [Proveedores y lista de la compra](#10-proveedores-y-lista-de-la-compra)

---

## 1. Entrada, turno y navegación

### 1.1. Verificación en dos pasos

El personal entra siempre con **verificación en dos pasos**. La primera vez, después de la contraseña, la pantalla pide configurarla: se instala una app de autenticación (Google Authenticator, Microsoft Authenticator o Aegis), se escanea el QR o se escribe la clave a mano, y se escribe el código de 6 dígitos que muestra la app.

<p align="center">
  <img src="../img/productos/dos-factores-activar.png" alt="Activar la verificación en dos pasos" width="620">
</p>
<p align="center"><em>Configuración de la verificación en dos pasos en la primera entrada (la clave es de una base de datos de prueba ya borrada).</em></p>

Después se muestran **10 códigos de recuperación**, que se descargan o se copian y no se vuelven a enseñar. Cada uno sirve una sola vez para entrar sin el móvil. Si se pierden el móvil y los códigos, el administrador restablece la verificación y hay que configurarla de nuevo.

<p align="center">
  <img src="../img/productos/codigos-recuperacion.png" alt="Códigos de recuperación" width="620">
</p>
<p align="center"><em>Códigos de recuperación (de una base de datos de prueba ya borrada).</em></p>

En las entradas siguientes basta con la contraseña y el código de la app. La sesión del personal se cierra sola tras 30 minutos sin actividad (con un aviso dos minutos antes) y, como mucho, a las 10 horas.

### 1.2. Turno

El **turno** empieza al iniciar sesión y termina con **Terminar turno**, en el menú del usuario (arriba a la derecha). Si no se pulsa, se cierra solo con la última actividad cuando ya no quedan sesiones abiertas. El administrador ve las horas de cada persona en el registro de jornada.

<p align="center">
  <img src="../img/productos/menu-empleado.png" alt="Menú del personal" width="760">
</p>
<p align="center"><em>Barra del personal y menú del usuario con «Terminar turno».</em></p>

### 1.3. Secciones

La barra superior muestra las secciones habituales del cliente (**Inicio**, **Carta**, **Sigue tu pedido**) y las específicas del personal.

| Sección | Función |
| :--- | :--- |
| **Estado mesas** | Consulta y cambio del estado de cada mesa; acceso a su código QR |
| **Pagos** | Cobro de los pedidos pendientes de pago en efectivo |
| **Comandas** | Gestión del estado de los pedidos en cocina y reparto |
| **Caja** | Apertura, seguimiento y cierre del turno de caja |
| **Stock** | Unidades y agotados de los productos (solo si el local lleva el stock) |
| **Ingredientes** | Qué ingredientes quedan, quedan pocos o se han agotado (solo si el local lleva los ingredientes) |
| **Proveedores** | La lista de la compra por proveedor, para enviarla por WhatsApp o correo y marcar lo recibido (con los ingredientes) |

## 2. Estado de las mesas

La vista **Gestión de Mesas y Sala** permite supervisar la ocupación del local. Se actualiza al momento: si otro compañero cambia una mesa, se ve en todas las pantallas abiertas sin recargar.

<p align="center">
  <img src="../img/productos/mesas.png" alt="Gestión de mesas" width="760">
</p>
<p align="center"><em>Gestión de mesas y sala.</em></p>

### 2.1. Indicadores

En la parte superior se muestran cuatro contadores: **total de mesas**, **disponibles**, **ocupadas** y **reservadas**.

### 2.2. Estado de la mesa

Cada mesa se presenta en una tarjeta con su número («Mesa 7»), su zona si el local tiene plano y el estado actual. Si tiene la cuenta abierta, dice desde hace cuánto y cuánto lleva, y avisa si tiene algo preparado sin servir:

| Estado | Uso |
| :--- | :--- |
| **Disponible** | La mesa está libre para nuevos clientes |
| **Ocupada** | La mesa tiene la cuenta abierta. No se pone a mano: la ocupa el primer pedido y queda libre al cerrar su cuenta |
| **Reservada** | La mesa está reservada. No admite pedidos (el cliente que escanea su QR ve «La mesa está reservada: avisa al camarero») hasta que se quita la reserva |

Para reservar, se pulsa **Reservada** y se escribe una nota opcional («García, 4 personas, 21:30»), que se ve en la tarjeta. **Disponible** quita la reserva. Una mesa con la cuenta abierta no se puede reservar.

Los empleados solo reservan o quitan la reserva; crear mesas, cambiar su código o borrarlas es cosa del administrador.

### 2.2.1. Cuenta de la mesa

**Ver cuenta**, en las mesas ocupadas, abre la cuenta: el total, lo cobrado y lo pendiente, y lo que se ha pedido. Si el local separa la cuenta por comensal (ajuste **Cuenta de la mesa por comensal**), sale agrupada por el nombre que puso cada cliente al pedir, con lo suyo y lo que le queda por pagar; lo pedido sin nombre sale aparte. Cada pedido dice si está **a la cuenta** o ya cobrado (con tarjeta al pedir, o desde aquí).

| Acción | Qué hace |
| :--- | :--- |
| **Cobrar … en efectivo** / **Con datáfono** (en cada comensal) | Cobra solo lo de ese comensal |
| **… en efectivo** / **… con datáfono** (abajo) | Cobra todo lo pendiente. El datáfono es el del local: en la caja cuenta como tarjeta |
| **A partes iguales entre N personas** | Calcula cuánto toca a cada uno (los céntimos que sobran, a los primeros). Solo calcula: el cobro se hace con los botones de arriba |
| **Cerrar la cuenta** | Pide confirmación y deja la mesa libre. Solo se puede con todo servido (o cancelado) y cobrado; si no, dice qué falta |
| **Pasar la cuenta** | Pasa la cuenta y sus pedidos a otra mesa libre, si los clientes se cambian de sitio |

La cuenta se actualiza sola cuando llega un pedido nuevo o la cobra otro empleado. Los pedidos cancelados salen aparte y no cuentan en el total.

### 2.2.2. Pedidos en curso (sin pantalla de cocina)

Si el local no usa la pantalla de comandas (ajuste **Pantalla de comandas en cocina o barra** desactivado), el menú no enseña **Comandas** y la sala muestra debajo de las mesas los **pedidos en curso**: en mesa, para recoger y a domicilio, del más antiguo al más nuevo, con lo que llevan. Cada uno tiene un botón por cada paso que le queda (por ejemplo **Preparado** y **Servido**; se puede saltar al último) y **Cancelar**, que pide el motivo y una nota opcional como en las comandas. Así el cliente ve su pedido avanzar en el seguimiento y la cuenta de la mesa se puede cerrar. La lista se actualiza sola.

### 2.3. Código QR

<p align="center">
  <img src="../img/productos/mesa-qr.png" alt="Código QR de una mesa" width="620">
</p>
<p align="center"><em>Código QR de una mesa, listo para descargar e imprimir.</em></p>

El botón **Ver QR de Mesa** muestra el código QR de cada mesa, que los clientes escanean para pedir desde la carta con la mesa ya elegida. Se dibuja en el propio navegador con la dirección de la web en la que se está (en local, `http://localhost`; en producción, el dominio real), y **Descargar para imprimir** lo guarda como imagen PNG. El botón **Refrescar Sala** actualiza la información.

### 2.4. Sala en plano

Si el local tiene encendido el **Mapa de mesas** y el administrador ha dibujado el plano, arriba sale **Plano / Lista**. En **Plano** se ve la sala en un tablero, con cuántas mesas hay ocupadas, libres y reservadas. **Mapa general** enseña todas las zonas a la vez (Planta 1, Terraza 1…) y cada zona tiene además su pestaña, con un número si alguna mesa tiene algo preparado sin servir. Cada mesa está en su sitio, con sus sillas y su color:

| Estado | Color | Qué enseña |
| :--- | :--- | :--- |
| **Libre** | Verde | «Libre» |
| **Reservada** | Ámbar | La nota de la reserva |
| **Ocupada** | Rojo | El tiempo que lleva abierta la cuenta (y el total, si la mesa es larga) |
| **Preparado sin servir** | — | Una marca naranja en la esquina de la mesa |

Debajo, **Libres**, **Ocupadas** y **Reservadas** resaltan solo las mesas de ese estado, y **−** / **+** alejan o acercan el plano.

Al tocar una mesa (o con el tabulador e Intro), a la derecha (abajo en el móvil) salen su zona, sus plazas, el tiempo y el total de la cuenta, y sus acciones: **Cobrar**, **Ver la cuenta**, **Añadir pedido** (abre la carta con la mesa elegida), **Reservar** (pide la nota) o **Quitar reserva**, **Cambiar de mesa** y **Ver el QR**. El plano se actualiza solo, como la lista. Las mesas que el administrador no ha colocado salen debajo, como botones.

**Lista** es la vista de tarjetas de siempre. La elegida se recuerda en ese navegador; en el móvil se empieza en la lista, que también es la que se usa con un lector de pantalla si se prefiere.

## 3. Pagos en efectivo

La vista **Cobros en Efectivo** reúne los pedidos que el cliente ha decidido abonar en efectivo y que continúan pendientes de cobro. La lista se actualiza sola: los pedidos nuevos aparecen al momento y, si otro compañero cobra el pedido que se tenía abierto, la ventana de cobro se cierra para no cobrarlo dos veces.

<p align="center">
  <img src="../img/productos/pagos1.png" alt="Cobros en efectivo" width="760">
</p>
<p align="center"><em>Listado de cuentas pendientes de cobro.</em></p>

En la cabecera se indican el **número de pedidos pendientes** y el **importe total por cobrar**. Cada línea muestra el número de pedido, la modalidad (mesa, a domicilio o para recoger), el importe y el botón **Cobrar**.

### 3.1. Registrar un cobro

1. Pulsar **Cobrar** en el pedido correspondiente.
2. Introducir el **efectivo recibido**. El botón **Exacto** completa el importe del pedido y los atajos de billetes (**+5€**, **+10€**, **+20€**, **+50€**) suman cantidades de forma rápida.
3. Comprobar el **cambio a devolver**, calculado automáticamente.
4. Pulsar **Confirmar y Registrar Pago**.

<p align="center">
  <img src="../img/productos/pagos2.png" alt="Ventana de cobro" width="760">
</p>
<p align="center"><em>Ventana de cobro: 11,50 € con 10 € de más entregados, 10,00 € de cambio.</em></p>

Al registrarlo, el pedido sale de la lista y queda pagado. Los pedidos pagados con tarjeta no aparecen aquí: se cobran en la web antes de crearse.

## 4. Comandas

La **Pantalla de Comandas (KDS)** permite controlar la cocina, la sala, las recogidas y el reparto. Los pedidos nuevos y los cambios de estado aparecen al momento, sin recargar la página. Si se corta la conexión, la pantalla sigue consultando cada 5 segundos y se vuelve a conectar sola.

<p align="center">
  <img src="../img/productos/comandas.png" alt="Pantalla de comandas" width="760">
</p>
<p align="center"><em>Pantalla de comandas con un pedido en mesa listo, uno a domicilio de camino y uno para recoger en cocina.</em></p>

### 4.0. Pedidos ahora: pausar y sumar minutos

Arriba de la pantalla, **Pedidos ahora** enseña cada forma de pedir que acepta el local (en mesa, para recoger, a domicilio) con su estado («Abierto», «En pausa hasta hoy a las 21:30», «Fuera de horario: abre mañana a las 13:00») y su tiempo estimado.

- **Pausar**: deja a los clientes sin poder pedir de esa forma, por ejemplo cuando no hay repartidor o la cocina va desbordada. Se escribe un motivo, que leen los clientes en la carta («Sin repartidor»), y, si se quiere, una hora de vuelta («21:30»): a esa hora se reanuda sola. Sin hora, sigue en pausa hasta que alguien pulse **Reanudar**.
- **+10 min / −10 min**: suma o quita minutos al tiempo estimado cuando hay jaleo (hasta 120 de más). Los nuevos pedidos guardan su hora con esos minutos; los que ya estaban no cambian. Los minutos de más se quedan hasta que alguien los quite.

El personal puede seguir metiendo pedidos aunque esté en pausa o fuera de horario. Cada pausa, reanudación y cambio de minutos queda en la auditoría. Lo mismo está en **Admin → Ajustes del local**.

### 4.1. Filtros

| Filtro | Contenido |
| :--- | :--- |
| **Todos** | Todas las comandas activas |
| **En cocina** | Pedidos en preparación |
| **Listos** | Pedidos preparados |
| **Para recoger** | Pedidos de recogida en tienda |
| **De camino** | Pedidos a domicilio en reparto |

### 4.2. Tarjeta de comanda

Cada comanda indica la modalidad y el número de pedido (por ejemplo, «Mesa 2 · #1» o «A Domicilio · #2»), el estado actual, la hora, para cuándo es («→ 21:40», si el local da tiempo estimado), el tipo de consumo, el importe total y el listado de productos con sus cantidades.

### 4.2.1. Aviso sonoro

El botón **Activar aviso sonoro** de la cabecera hace que suenen dos pitidos cortos cada vez que entra una comanda nueva. Al activarlo suena una vez de prueba. Cada persona lo activa en su navegador y se recuerda para la próxima vez; vuelve a pulsarse para quitarlo.

### 4.2.2. Imprimir comanda

**Imprimir comanda** abre el diálogo de impresión con un ticket pensado para una impresora térmica de 80 mm: número de pedido, modalidad y mesa o dirección, hora del pedido y de impresión, para cuándo es («PARA LAS 21:40»), productos con su cantidad, notas y los **alérgenos** de cada producto por su nombre. Si un producto aún no tiene los alérgenos indicados, el ticket pone «Alérgenos: sin indicar, consultar». En el diálogo hay que elegir la impresora de tickets, el papel de 80 mm y márgenes mínimos (o «Ninguno»).

### 4.3. Cambio de estado

Los botones situados en la parte inferior de la tarjeta permiten avanzar el pedido. Cada cambio se confirma con un aviso en la esquina superior derecha y se refleja al momento en el seguimiento del cliente.

| Modalidad | Estados disponibles |
| :--- | :--- |
| **En mesa** | En cocina, Listo, Servido |
| **Para recoger** | En cocina, Listo p/ Recoger, Entregado |
| **A domicilio** | En cocina, Listo, De camino, Entregado |

<p align="center">
  <img src="../img/productos/comandas-aviso.png" alt="Aviso de cambio de estado" width="760">
</p>
<p align="center"><em>El pedido para recoger pasa a «Listo p/ Recoger» y el aviso lo confirma.</em></p>

## 5. Caja

La sección **Control y Arqueo de Caja** gestiona los turnos de caja y el cuadre diario.

<p align="center">
  <img src="../img/productos/caja.png" alt="Control y arqueo de caja" width="760">
</p>
<p align="center"><em>Caja recién abierta con 150 € de fondo, el arqueo, y el historial de la semana con una caja cerrada a la que le faltaban 1,50 €.</em></p>

### 5.1. Apertura de caja

Con la caja cerrada se muestra el formulario de apertura:

| Campo | Descripción |
| :--- | :--- |
| **Fondo inicial (€)** | Importe base con el que se abre el turno. Obligatorio |
| **Observaciones de apertura** | Notas opcionales, por ejemplo, la composición del cambio |

Se confirma con **Abrir Caja Diaria**. Mientras la caja permanece abierta se registran las ventas del turno.

### 5.2. Cifras del turno

Con la caja abierta, cuatro cifras resumen el turno: el **fondo inicial**, las **ventas en efectivo**, las **ventas con tarjeta** y el **efectivo esperado en el cajón** (fondo más ventas en efectivo). Las ventas son las de los pedidos cobrados que se hicieron desde que se abrió la caja, y se actualizan al entrar o con **Actualizar**.

### 5.3. Cierre y arqueo

Se cuenta el dinero del cajón y se escribe en **Efectivo contado**. El **descuadre** se calcula al momento: en verde si cuadra, en rojo si falta y en ámbar si sobra. Las **observaciones de cierre** sirven para explicar el descuadre. **Cerrar Caja y Finalizar Turno** guarda el arqueo.

### 5.4. Historial de cajas y arqueos

El historial se consulta por **semana**, **mes**, **año** o **todo**, con las flechas para ir al periodo anterior o al siguiente. Encima de la tabla se muestran los totales del periodo: número de cajas, efectivo, tarjeta y descuadre. La tabla va por páginas y conserva el registro de cada turno:

| Columna | Descripción |
| :--- | :--- |
| Apertura / Cierre | Fecha, hora y usuario responsable |
| Fondo inicial | Importe de apertura |
| Ventas (ef. / tarj.) | Totales por método de pago |
| Efectivo real | Efectivo contado al cierre |
| Diferencia | Descuadre del turno (positivo o negativo) |
| Estado | Abierta o cerrada |

El botón **Actualizar** refresca la información mostrada.

## 6. Flujo de trabajo recomendado

```mermaid
flowchart LR
    A[Abrir caja] --> B[Atender pedidos<br/>en Comandas]
    B --> C[Actualizar estado<br/>de las mesas]
    C --> D[Cobrar pagos<br/>en efectivo]
    D --> E[Cerrar caja<br/>y revisar la diferencia]
```

## 7. Desde el móvil

Todas las vistas del personal funcionan en el móvil. En **Pagos**, la ventana de cobro se abre desde abajo y ocupa la pantalla, con el total, el cambio y los atajos de billetes a mano.

<p align="center">
  <img src="../img/productos/pagos-movil.png" alt="Cobro desde el móvil" width="300">
</p>
<p align="center"><em>Cobro de un pedido a domicilio desde el móvil.</em></p>

## 8. Stock

Si el local lleva el stock de sus productos (ajuste **Stock de productos**), el menú enseña **Stock**. Cada producto puede estar **Agotado** a mano (la tortilla del día) y, si se quiere, llevar la cuenta de sus **unidades** con un **mínimo** de aviso (las latas).

- Las unidades bajan solas con cada pedido y vuelven si se cancela. Sin unidades, o marcado como agotado, el producto sale en gris en la carta con «Agotado» y no se puede pedir; si alguien lo intenta, el pedido se rechaza con «Solo quedan 2 de …».
- **+ / −** suma o quita una unidad sin pisar lo que se vende mientras tanto. **Poner unidades** escribe las unidades y el mínimo; vacío es no llevar la cuenta o no tener aviso.
- El interruptor **Agotado** lo marca o lo quita al momento.
- **Solo bajo mínimo o agotados** deja lo que hay que reponer; el número dice cuántos son.

La lista se actualiza sola con cada pedido o ajuste de otro compañero. Cada cambio a mano queda en la auditoría con el antes y el después.

## 9. Ingredientes

Si el local lleva sus ingredientes (ajuste **Ingredientes y proveedores**), el menú enseña **Ingredientes**. Cada ingrediente sale una sola vez, con los productos que lo llevan, y está **Disponible**, **Queda poco** o **Agotado**: se marca con un toque, sin pesar nada.

- **Agotado, si no se puede quitar** (la patata de la tortilla): sus productos salen agotados en la carta y no se pueden pedir. En **Stock** sale el producto agotado con «Sin patata».
- **Agotado, si se puede quitar** (la cebolla): el producto se sigue pidiendo, pero sin ella. La ficha del cliente lo enseña tachado y la comanda dice «SIN CEBOLLA», igual que si el cliente la hubiera quitado.
- **Queda poco** no cambia nada en la carta: sirve para acordarse de pedirlo.
- **Solo queda poco o agotados** deja lo que hay que reponer; el número dice cuántos son.

Los ingredientes nuevos se añaden solos al escribirlos en la ficha de un producto. El administrador también puede añadirlos aquí, renombrarlos (el nombre cambia en todos los productos) y borrar los que ya no lleva ningún producto. La lista se actualiza sola con los cambios de otro compañero, y cada cambio queda en la auditoría.

## 10. Proveedores y lista de la compra

Con los ingredientes viene también **Proveedores**. Arriba está la **lista de la compra**: lo que hay que pedir, separado por proveedor.

- Sale cada ingrediente que **queda poco** o está **agotado** y cada producto con unidades que está **sin unidades** o **bajo mínimo**. En los productos ya viene puesta una cantidad (lo que falta para llegar al doble del mínimo); en los ingredientes se escribe lo que se quiera («2 kg», «una caja»). Lo que no se quiera pedir se desmarca.
- **Enviar por WhatsApp** abre WhatsApp con el mensaje escrito para ese proveedor, y **Enviar por correo** abre el correo con el asunto y la lista. Lo envías tú: BarHub no manda nada por su cuenta.
- Cuando llega el pedido, **Recibido** suma las unidades marcadas al stock y deja los ingredientes marcados en **Disponible**. Si algo no cuadra (un producto que no lleva la cuenta de unidades, por ejemplo), no cambia nada y lo dice.
- Lo que aún no tiene proveedor sale al final, en **Sin proveedor**: se puede marcar como recibido, pero para enviarlo hay que asignarle uno.

Debajo están los **proveedores**, con su WhatsApp, su correo, sus notas (días de reparto, pedido mínimo) y cuántas cosas se le piden. El administrador los da de alta, los cambia y los borra (sus cosas se quedan sin proveedor), y elige a quién se le pide cada ingrediente en **Ingredientes** y cada producto en **Stock** (columna **Proveedor**). Todo se actualiza solo con los cambios de otro compañero, y cada alta, cambio y recepción queda en la auditoría.
