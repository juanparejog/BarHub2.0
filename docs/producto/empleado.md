# Guía de uso del empleado

Esta guía cuenta el trabajo diario del personal del bar: la sala y las cuentas de las mesas, los cobros, las comandas, la caja, el stock, los ingredientes y la lista de la compra. El personal ve también todo lo del cliente ([guía del cliente](cliente.md)), y algunas secciones solo salen si el bar tiene encendida su función en los ajustes ([guía del administrador](admin.md#4-funciones-del-local)).

## Índice

1. [Entrada, turno y secciones](#1-entrada-turno-y-secciones)
2. [Sala y mesas](#2-sala-y-mesas)
3. [Cobros en efectivo](#3-cobros-en-efectivo)
4. [Comandas](#4-comandas)
5. [Caja](#5-caja)
6. [Stock](#6-stock)
7. [Ingredientes](#7-ingredientes)
8. [Proveedores y lista de la compra](#8-proveedores-y-lista-de-la-compra)
9. [Un turno de principio a fin](#9-un-turno-de-principio-a-fin)
10. [Desde el móvil](#10-desde-el-móvil)

---

## 1. Entrada, turno y secciones

### 1.1. Verificación en dos pasos

El personal entra con **verificación en dos pasos**, salvo que el administrador la haya dejado opcional en los ajustes del local; entonces basta la contraseña y quien quiera la activa en **Mi perfil → Seguridad**. La primera vez, después de la contraseña, la pantalla pide configurarla: se instala una app de autenticación (Google Authenticator, Microsoft Authenticator o Aegis), se escanea el QR o se escribe la clave a mano, y se escribe el código de 6 dígitos que muestra la app.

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

Además de **Inicio**, **Carta** y **Sigue tu pedido**, la barra superior enseña las secciones del personal:

| Sección | Para qué | Sale si el bar tiene encendido |
| :--- | :--- | :--- |
| **Estado mesas** | La sala: estado de cada mesa, reservas, cuentas y QR | Siempre |
| **Pagos** | Cobrar los pedidos que se pagan en efectivo | Siempre |
| **Comandas** | Llevar los pedidos de cocina, sala, recogida y reparto; pausar formas de pedir | Pantalla de comandas en cocina o barra |
| **Caja** | Abrir, seguir y cerrar la caja del turno | Caja de BarHub |
| **Stock** | Unidades y agotados de los productos | Stock de productos |
| **Ingredientes** | Qué ingredientes quedan, quedan pocos o se han agotado | Stock de productos e Ingredientes y proveedores |
| **Proveedores** | La lista de la compra por proveedor y lo recibido | Stock de productos e Ingredientes y proveedores |
| **Facturas** | Reimprimir la factura de un pedido cobrado (con su QR), ver las rectificativas y anulaciones, si cada una ha llegado a Hacienda y la declaración responsable del sistema | Facturas VERI*FACTU |

## 2. Sala y mesas

**Estado mesas** abre **Gestión de Mesas y Sala**. Se pone al día sola: si un compañero cambia una mesa o entra un pedido, se ve en todas las pantallas abiertas sin recargar. **Refrescar Sala** lo vuelve a cargar a mano. Si el bar tiene el plano dibujado, arriba sale **Plano / Lista** para elegir cómo verla ([2.5](#25-sala-en-plano)); la elegida se recuerda en ese navegador.

### 2.1. La lista de mesas

Arriba, cuatro contadores: **total de mesas**, **disponibles**, **ocupadas** y **reservadas**. Debajo, una tarjeta por mesa con su número («Mesa 7»), su zona si el bar tiene plano y su estado. Si tiene la cuenta abierta, dice desde hace cuánto y cuánto lleva, y avisa si tiene algo preparado sin servir.

<p align="center">
  <img src="../img/productos/mesas-lista-movil.png" alt="Lista de mesas en el móvil" width="300">
</p>
<p align="center"><em>La lista de mesas, con los contadores y la primera mesa con la cuenta abierta.</em></p>

| Estado | Qué significa |
| :--- | :--- |
| **Disponible** | Libre para nuevos clientes |
| **Ocupada** | Con la cuenta abierta. No se pone a mano: la ocupa el primer pedido y queda libre al cerrar su cuenta |
| **Reservada** | No admite pedidos (quien escanea su QR ve «La mesa está reservada: avisa al camarero.») hasta que se quita la reserva |

Para reservar se pulsa **Reservada** y se escribe una nota opcional («García, 4 personas, 21:30»), que se ve en la tarjeta. **Disponible** quita la reserva. Una mesa con la cuenta abierta no se puede reservar. El personal solo reserva o quita reservas: crear, cambiar o borrar mesas es cosa del administrador.

### 2.2. La cuenta de la mesa

**Ver cuenta**, en las mesas ocupadas, abre la cuenta: el total, lo cobrado, lo pendiente y lo que se ha pedido. Si el bar separa la cuenta por comensal (función **Cuenta de la mesa por comensal**), sale agrupada por el nombre que puso cada cliente al pedir, con lo suyo y lo que le queda; lo pedido sin nombre sale aparte. Cada pedido dice si está **a la cuenta** o ya cobrado (con tarjeta al pedir, o desde aquí).

| Botón | Qué hace |
| :--- | :--- |
| **Cobrar … en efectivo** / **Con datáfono** (en cada comensal) | Cobra solo lo de ese comensal |
| **… en efectivo** / **… con datáfono** (abajo) | Cobra todo lo pendiente. El datáfono es el del local: en la caja cuenta como tarjeta |
| **A partes iguales entre N personas** | Calcula cuánto toca a cada uno (los céntimos que sobran, a los primeros). Solo calcula: se cobra con los botones de arriba |
| **Cerrar la cuenta** | Pide confirmación y deja la mesa libre. Solo con todo servido (o cancelado) y cobrado; si no, dice qué falta |
| **Pasar la cuenta** | Lleva la cuenta y sus pedidos a otra mesa libre, si los clientes se cambian de sitio |

La cuenta se pone al día sola cuando llega un pedido nuevo o la cobra otro compañero. Los pedidos cancelados salen aparte y no cuentan en el total.

### 2.3. Pedidos en curso, sin pantalla de comandas

Si el bar no usa la pantalla de comandas, el menú no enseña **Comandas** y la sala muestra debajo de las mesas los **pedidos en curso** (en mesa, para recoger y a domicilio), del más antiguo al más nuevo, con lo que llevan. Cada uno tiene un botón por cada paso que le queda (por ejemplo **Preparado** y **Servido**; se puede saltar al último) y **Cancelar**, que pide el motivo como en las comandas ([4.7](#47-cancelar-un-pedido)). Así el cliente ve su pedido avanzar y la cuenta de la mesa se puede cerrar.

### 2.4. El QR de la mesa

**Ver QR de Mesa** (en el plano, **Ver el QR**) enseña el código QR que los clientes escanean para pedir con la mesa ya elegida. Se dibuja en el propio navegador con la dirección de la web en la que se está (en local, `http://localhost`; en producción, el dominio real), que sale escrita debajo, y **Descargar para imprimir** lo guarda como imagen PNG.

<p align="center">
  <img src="../img/productos/mesa-qr.png" alt="Código QR de una mesa" width="620">
</p>
<p align="center"><em>Código QR de una mesa, listo para descargar e imprimir.</em></p>

Cada QR lleva un código propio de su mesa: sin él no se puede pedir a nombre de esa mesa. Si alguien se ha llevado una foto del QR, el administrador pulsa **Generar un QR nuevo** y el impreso deja de valer; hay que imprimir el nuevo.

### 2.5. Sala en plano

Si el bar tiene encendido el **Mapa de mesas** y el administrador ha dibujado el plano ([guía del administrador](admin.md#7-plano-del-local)), **Plano** enseña la sala en un tablero, con cuántas mesas hay ocupadas, libres y reservadas. **Mapa general** enseña todas las zonas a la vez (Planta 1, Terraza 1…) y cada zona tiene además su pestaña, con un número si alguna mesa tiene algo preparado sin servir. Cada mesa está en su sitio, con sus sillas y su color:

| Estado | Color | Qué enseña |
| :--- | :--- | :--- |
| **Libre** | Verde | «Libre» |
| **Reservada** | Ámbar | La nota de la reserva |
| **Ocupada** | Rojo | El tiempo que lleva abierta la cuenta (y el total, si la mesa es larga) |
| **Preparado sin servir** | Naranja | Una marca en la esquina de la mesa |

<p align="center">
  <img src="../img/productos/sala-plano.png" alt="La sala en plano" width="760">
</p>
<p align="center"><em>Mapa general con la planta y la terraza, y el panel de la mesa 14 abierto.</em></p>

Debajo, **Libres**, **Ocupadas**, **Reservadas** y **Preparado sin servir** resaltan solo esas mesas (**Todas** las vuelve a enseñar), y **−** / **+** alejan o acercan el plano.

Al tocar una mesa (o con el tabulador e Intro), a la derecha (abajo en el móvil) salen su zona, sus plazas, el tiempo y el total de la cuenta, y sus acciones: **Cobrar**, **Ver la cuenta**, **Añadir pedido** (abre la carta con la mesa elegida), **Reservar** (pide la nota) o **Quitar reserva**, **Cambiar de mesa** y **Ver el QR**. Las mesas que el administrador no ha colocado salen debajo, como botones.

<p align="center">
  <img src="../img/productos/sala-plano-movil.png" alt="Panel de una mesa en el móvil" width="300">
</p>
<p align="center"><em>En el móvil, el panel de la mesa sale desde abajo.</em></p>

**Lista** es la vista de tarjetas. En el móvil se empieza en ella, y es también la más cómoda con un lector de pantalla.

## 3. Cobros en efectivo

**Pagos** abre **Cobros en Efectivo**: los pedidos que el cliente va a pagar en efectivo y que aún no se han cobrado. La lista se pone al día sola: los pedidos nuevos aparecen al momento y, si un compañero cobra el pedido que se tenía abierto, la ventana de cobro se cierra para no cobrarlo dos veces.

<p align="center">
  <img src="../img/productos/pagos1.png" alt="Cobros en efectivo" width="760">
</p>
<p align="center"><em>Pedidos pendientes de cobro.</em></p>

Arriba salen el **número de pedidos pendientes** y el **importe total por cobrar**. Cada línea dice el número de pedido, la forma de pedir (mesa, a domicilio o para recoger), el importe y **Cobrar**.

1. Pulsar **Cobrar** en el pedido.
2. Escribir el **efectivo recibido**. **Exacto** pone el importe justo y los atajos de billetes (**+5€**, **+10€**, **+20€**, **+50€**) suman de golpe.
3. Comprobar el **cambio a devolver**, que se calcula solo.
4. Pulsar **Confirmar y Registrar Pago**.

<p align="center">
  <img src="../img/productos/pagos2.png" alt="Ventana de cobro" width="760">
</p>
<p align="center"><em>Ventana de cobro: 11,50 € con 10 € de más entregados, 10,00 € de cambio.</em></p>

Al registrarlo, el pedido sale de la lista y queda pagado. Los pedidos pagados con tarjeta no salen aquí: se cobran en la web antes de crearse. Lo pedido a la cuenta de una mesa se cobra mejor desde su cuenta ([2.2](#22-la-cuenta-de-la-mesa)), que lo cobra todo de una vez.

## 4. Comandas

La **Pantalla de Comandas (KDS)** lleva la cocina, la sala, las recogidas y el reparto. Los pedidos nuevos y los cambios aparecen al momento, sin recargar. Si se corta la conexión, la pantalla sigue consultando cada 5 segundos y se vuelve a conectar sola.

<p align="center">
  <img src="../img/productos/comandas.png" alt="Pantalla de comandas" width="760">
</p>
<p align="center"><em>Pantalla de comandas: arriba, Pedidos ahora; debajo, las comandas, con una tortilla «SIN CEBOLLA» y «Poco hecha».</em></p>

### 4.1. Pedidos ahora: pausar y sumar minutos

Arriba, **Pedidos ahora** enseña cada forma de pedir que acepta el bar (en mesa, para recoger, a domicilio) con su estado («Abierto», «En pausa hasta hoy a las 21:30», «Fuera de horario: abre mañana a las 13:00») y su tiempo estimado.

- **Pausar**: deja a los clientes sin poder pedir de esa forma, por ejemplo cuando no hay repartidor o la cocina va desbordada. Se escribe un motivo, que leen los clientes en la carta («Sin repartidor»), y, si se quiere, una hora de vuelta («21:30»): a esa hora se reanuda sola. Sin hora, sigue en pausa hasta que alguien pulse **Reanudar**.
- **+10 min / −10 min**: suma o quita minutos al tiempo estimado cuando hay jaleo (hasta 120 de más). Los pedidos nuevos guardan su hora con esos minutos; los que ya estaban no cambian. Los minutos de más se quedan hasta que alguien los quite.

El personal puede seguir metiendo pedidos aunque esté en pausa o fuera de horario. Cada pausa, reanudación y cambio de minutos queda en la auditoría. Lo mismo está en **Admin → Ajustes del local**.

<p align="center">
  <img src="../img/productos/pedidos-ahora.png" alt="Pedidos ahora" width="760">
</p>
<p align="center"><em>Pedidos ahora, con los tiempos de recoger y domicilio.</em></p>

### 4.2. Filtros

| Filtro | Qué deja |
| :--- | :--- |
| **Todos** | Todas las comandas activas |
| **En Cocina** | Los pedidos que se están preparando |
| **Listos** | Los pedidos preparados |
| **Para Recoger** | Los de recogida que ya están listos |
| **De Camino** | Los pedidos a domicilio en reparto |

Cada filtro dice cuántas comandas tiene.

### 4.3. La comanda

Cada comanda dice la forma de pedir y el número («Mesa 2 · #1», «A Domicilio · #2»), el estado, la hora, para cuándo es («→ 21:40», si el bar da tiempo estimado), el comensal si lo puso, el importe y los productos con su cantidad. Lo que el cliente ha quitado sale en rojo («SIN CEBOLLA»), igual que su nota («Poco hecha»).

Una etiqueta dice si está **Cobrado** (con tarjeta o en efectivo) o **Sin cobrar** (a la cuenta de la mesa o para pagar en efectivo), para no entregar sin cobrar.

### 4.4. Aviso sonoro

**Activar aviso sonoro** hace que suenen dos pitidos cortos cada vez que entra una comanda nueva. Al activarlo suena una vez de prueba. Cada persona lo activa en su navegador y se recuerda para la próxima vez; se vuelve a pulsar para quitarlo.

### 4.5. Imprimir la comanda

**Imprimir comanda** abre el diálogo de impresión con un ticket pensado para una impresora térmica de 80 mm: número de pedido, forma de pedir y mesa o dirección, hora del pedido y de impresión, para cuándo es («PARA LAS 21:40»), productos con su cantidad, lo quitado («SIN CEBOLLA»), las notas, los **alérgenos** de cada producto por su nombre y si está cobrado o lo que hay que cobrar. Si un producto aún no tiene los alérgenos indicados, pone «Alérgenos: sin indicar, consultar». En el diálogo hay que elegir la impresora de tickets, el papel de 80 mm y márgenes mínimos (o «Ninguno»).

### 4.6. Cambiar el estado

Los botones de abajo de la comanda la hacen avanzar. Cada cambio se confirma con un aviso en la esquina y se ve al momento en el seguimiento del cliente.

| Forma de pedir | Botones |
| :--- | :--- |
| **En mesa** | En Cocina, Listo, Servido |
| **Para recoger** | En Cocina, Listo p/ Recoger, Entregado |
| **A domicilio** | En Cocina, Listo, De Camino, Entregado |

<p align="center">
  <img src="../img/productos/comandas-aviso.png" alt="Aviso de cambio de estado" width="760">
</p>
<p align="center"><em>El pedido para recoger pasa a «Listo p/ Recoger» y el aviso lo confirma.</em></p>

### 4.7. Cancelar un pedido

**Cancelar pedido**, debajo de cada comanda, pide el **motivo** (se ha agotado, el cliente se ha ido, error al pedir u otro) y una nota opcional. El pedido no se borra: queda cancelado con su motivo, el cliente lo ve en su seguimiento, las unidades vuelven al stock y, si se pagó con tarjeta, el pago se devuelve solo. Si Stripe no puede devolverlo, la pantalla avisa para hacerlo desde su panel. Cada cancelación queda en la auditoría.

## 5. Caja

**Caja** abre **Control y Arqueo de Caja**: la caja de cada turno y su cuadre. Sale si el bar cobra con la caja de BarHub; si cobra con su propio TPV, no hace falta.

<p align="center">
  <img src="../img/productos/caja.png" alt="Control y arqueo de caja" width="760">
</p>
<p align="center"><em>Caja recién abierta con 150 € de fondo, el arqueo y el historial de la semana, con una caja cerrada a la que le faltaban 1,50 €.</em></p>

### 5.1. Abrir la caja

| Campo | Qué es |
| :--- | :--- |
| **Fondo inicial (€)** | El dinero con el que se abre. Obligatorio |
| **Observaciones de apertura** | Notas opcionales, por ejemplo, cómo está repartido el cambio |

Se confirma con **Abrir Caja Diaria**. Mientras está abierta, cuenta las ventas del turno.

### 5.2. Cifras del turno

Con la caja abierta, cuatro cifras resumen el turno: el **fondo inicial**, las **ventas en efectivo**, las **ventas con tarjeta** (también las del datáfono) y el **efectivo esperado en el cajón** (fondo más ventas en efectivo). Las ventas son las de los pedidos cobrados desde que se abrió la caja, y se ponen al día al entrar o con **Actualizar**.

### 5.3. Cerrar y cuadrar

Se cuenta el dinero del cajón y se escribe en **Efectivo contado**. El **descuadre** sale al momento: en verde si cuadra, en rojo si falta y en ámbar si sobra. Las **observaciones de cierre** sirven para explicarlo. **Cerrar Caja y Finalizar Turno** guarda el arqueo.

### 5.4. Historial de cajas

El historial se mira por **semana**, **mes**, **año** o **todo**, con flechas para ir al periodo anterior o al siguiente. Encima salen los totales del periodo: número de cajas, efectivo, tarjeta y descuadre. La tabla va por páginas:

| Columna | Qué dice |
| :--- | :--- |
| Apertura / Cierre | Fecha, hora y quién |
| Fondo inicial | El dinero de apertura |
| Ventas (ef. / tarj.) | Totales por forma de pago |
| Efectivo real | Lo contado al cierre |
| Diferencia | El descuadre (positivo o negativo) |
| Estado | Abierta o cerrada |

## 6. Stock

Si el bar lleva el stock de sus productos (función **Stock de productos**), **Stock** enseña cada producto. Puede estar **Agotado** a mano (la tortilla del día) y, si se quiere, llevar la cuenta de sus **unidades** con un **mínimo** de aviso (las latas).

<p align="center">
  <img src="../img/productos/stock.png" alt="Stock" width="760">
</p>
<p align="center"><em>Stock: las bebidas llevan la cuenta de unidades con un mínimo de 12; el resto se marca como agotado a mano.</em></p>

- Las unidades bajan solas con cada pedido y vuelven si se cancela. Sin unidades, o marcado como agotado, el producto sale en gris en la carta con «Agotado» y no se puede pedir; si alguien lo intenta, el pedido se rechaza con «Solo quedan 2 de …».
- **+ / −** suma o quita una unidad sin pisar lo que se vende mientras tanto. **Poner unidades** escribe las unidades y el mínimo; vacío es no llevar la cuenta o no tener aviso.
- El interruptor **Agotado** lo marca o lo quita al momento.
- **Solo bajo mínimo o agotados** deja lo que hay que reponer; el número dice cuántos son.
- Con los ingredientes encendidos, la columna **Proveedor** dice a quién se le pide cada producto (la elige el administrador).

La lista se pone al día sola con cada pedido o ajuste de un compañero. Cada cambio a mano queda en la auditoría con el antes y el después.

## 7. Ingredientes

Si el bar lleva sus ingredientes (función **Ingredientes y proveedores**), **Ingredientes** enseña cada uno una sola vez, con los productos que lo llevan. Está **Disponible**, **Queda poco** o **Agotado**: se marca con un toque, sin pesar nada.

<p align="center">
  <img src="../img/productos/ingredientes.png" alt="Ingredientes" width="760">
</p>
<p align="center"><em>Ingredientes con los productos que los llevan, su estado y su proveedor.</em></p>

- **Agotado, si no se puede quitar** (la patata de la tortilla): sus productos salen agotados en la carta y no se pueden pedir. En **Stock** sale el producto agotado con «Sin patata».
- **Agotado, si se puede quitar** (la cebolla): el producto se sigue pidiendo, pero sin ella. La ficha del cliente lo enseña tachado y la comanda dice «SIN CEBOLLA», igual que si el cliente la hubiera quitado.
- **Queda poco** no cambia nada en la carta: sirve para acordarse de pedirlo.
- **Solo queda poco o agotados** deja lo que hay que reponer; el número dice cuántos son.

Los ingredientes nuevos se añaden solos al escribirlos en la ficha de un producto. El administrador también puede añadirlos aquí, renombrarlos (el nombre cambia en todos los productos), borrar los que ya no lleva ningún producto y elegir su proveedor. La lista se pone al día sola con los cambios de un compañero, y cada cambio queda en la auditoría.

## 8. Proveedores y lista de la compra

Con los ingredientes viene también **Proveedores**. Arriba está la **lista de la compra**: lo que hay que pedir, separado por proveedor.

<p align="center">
  <img src="../img/productos/proveedores.png" alt="Proveedores y lista de la compra" width="760">
</p>
<p align="center"><em>Lista de la compra (un producto bajo mínimo y un ingrediente que queda poco) y los proveedores del bar de demostración.</em></p>

- Sale cada ingrediente que **queda poco** o está **agotado** y cada producto con unidades que está **sin unidades** o **bajo mínimo**. En los productos ya viene puesta una cantidad (lo que falta para llegar al doble del mínimo); en los ingredientes se escribe lo que se quiera («2 kg», «una caja»). Lo que no se quiera pedir se desmarca.
- **Enviar por WhatsApp** abre WhatsApp con el mensaje escrito para ese proveedor, y **Enviar por correo** abre el correo con el asunto y la lista; cada botón sale si el proveedor tiene ese dato. Lo envía la persona: BarHub no manda nada por su cuenta.
- Cuando llega el pedido, **Recibido** suma las unidades marcadas al stock y deja los ingredientes marcados en **Disponible**. Si algo no cuadra (un producto que no lleva la cuenta de unidades, por ejemplo), no cambia nada y lo dice.
- Lo que aún no tiene proveedor sale al final, en **Sin proveedor**: se puede marcar como recibido, pero para enviarlo hay que asignarle uno.

Debajo están los **proveedores**, con su WhatsApp, su correo, sus notas (días de reparto, pedido mínimo) y cuántas cosas se le piden. El administrador los da de alta, los cambia y los borra (sus cosas se quedan sin proveedor). Todo se pone al día solo con los cambios de un compañero, y cada alta, cambio y recepción queda en la auditoría.

## 9. Un turno de principio a fin

```mermaid
flowchart LR
    A[Abrir la caja] --> B[Atender las comandas<br/>y pausar si hace falta]
    B --> C[Llevar la sala:<br/>reservas y cuentas]
    C --> D[Cobrar y cerrar<br/>las cuentas]
    D --> E[Marcar lo agotado<br/>y enviar la compra]
    E --> F[Cerrar la caja<br/>y terminar el turno]
```

## 10. Desde el móvil

Todas las pantallas del personal funcionan en el móvil. En **Pagos**, la ventana de cobro se abre desde abajo y ocupa la pantalla, con el total, el cambio y los atajos de billetes a mano; en la sala, el panel de la mesa también sale desde abajo.

<p align="center">
  <img src="../img/productos/pagos-movil.png" alt="Cobro desde el móvil" width="300">
</p>
<p align="center"><em>Cobro de un pedido a domicilio desde el móvil.</em></p>
