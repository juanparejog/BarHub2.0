# Guía de uso del cliente

Esta guía cuenta BarHub desde el lado del cliente: la web del bar, la carta, cómo se pide en mesa, para recoger o a domicilio, cómo se paga, cómo se sigue y se cancela un pedido, y qué se puede hacer con una cuenta. Lo que se ve depende de lo que el bar tenga encendido en sus ajustes ([guía del administrador](admin.md#4-funciones-del-local)): si no hace repartos, por ejemplo, la carta no ofrece «A domicilio».

## Índice

1. [Con cuenta o sin ella](#1-con-cuenta-o-sin-ella)
2. [La portada del bar](#2-la-portada-del-bar)
3. [Registro e inicio de sesión](#3-registro-e-inicio-de-sesión)
4. [Hacer un pedido](#4-hacer-un-pedido)
5. [Confirmar y pagar](#5-confirmar-y-pagar)
6. [Seguimiento y cancelación](#6-seguimiento-y-cancelación)
7. [Mi perfil](#7-mi-perfil)
8. [Modo oscuro](#8-modo-oscuro)
9. [Idioma](#9-idioma)
10. [Desde el móvil](#10-desde-el-móvil)

---

## 1. Con cuenta o sin ella

Se puede pedir **sin registrarse**. La cuenta sirve para guardar los datos y seguir los pedidos desde cualquier navegador. Si el bar no usa cuentas de cliente, no salen «Registrarse» ni el formulario de registro, y todo el mundo pide sin cuenta.

| Qué | Sin cuenta | Con sesión iniciada |
| :--- | :---: | :---: |
| Ver la portada y la carta | Sí | Sí |
| Pedir en mesa, para recoger o a domicilio | Sí | Sí |
| Pagar con tarjeta o en efectivo | Sí | Sí |
| Seguir el pedido y cancelarlo en los primeros minutos | Sí, desde el mismo navegador y durante 24 horas | Sí, desde cualquier navegador |
| Rellenar el teléfono y la dirección con un botón | No | Sí |
| Perfil, foto, verificación en dos pasos y privacidad | No | Sí |

## 2. La portada del bar

La portada es la del bar que usa BarHub: su nombre y su logo, su presentación y su horario (en el idioma elegido), la dirección, el teléfono de reservas (se pulsa para llamar), sus redes sociales y, si el bar lo quiere, un carrusel de fotos. **Abrir en Google Maps** lleva a la ubicación del local; la portada no carga nada de Google hasta que se pulsa. Los colores de toda la web son los del bar.

<p align="center">
  <img src="../img/productos/inicio.png" alt="Portada del bar" width="760">
</p>
<p align="center"><em>Portada del bar de demostración.</em></p>

Desde la barra superior se va a **Inicio** y **Carta** y, si el bar usa cuentas, a **Iniciar sesión** y **Registrarse**; los botones de la portada llevan a los mismos sitios. Quien ha pedido desde ese navegador ve también **Sigue tu pedido**.

## 3. Registro e inicio de sesión

### 3.1. Registro

Para crear una cuenta se completan estos campos y se aceptan la Política de Privacidad y los Términos y Condiciones:

| Campo | Descripción |
| :--- | :--- |
| Nombre de usuario | Identificador único de la cuenta |
| Nombre y primer apellido | Datos personales básicos |
| Correo | Dirección de correo electrónico |
| Contraseña y repetición | Credencial de acceso, escrita dos veces para evitar errores |

<p align="center">
  <img src="../img/productos/registro.png" alt="Formulario de registro" width="260">
  &nbsp;&nbsp;&nbsp;
  <img src="../img/productos/login.png" alt="Formulario de inicio de sesión" width="260">
</p>
<p align="center"><em>Formularios de registro (izquierda) e inicio de sesión (derecha).</em></p>

Al registrarse llega un correo con un enlace para **confirmar la dirección**. Hasta abrirlo no se puede iniciar sesión; si el correo no llega, la pantalla de inicio de sesión permite pedir otro. El enlace caduca en 24 horas.

### 3.2. Inicio de sesión

Se escriben el **nombre de usuario** y la **contraseña**; el icono del campo de contraseña la muestra u oculta. Tras 5 intentos fallidos seguidos, la cuenta se bloquea 15 minutos.

Si el cliente ha activado la **verificación en dos pasos** en su perfil (para los clientes es opcional), después de la contraseña se pide el código de 6 dígitos de su app de autenticación. Sin el móvil, se entra con uno de los códigos de recuperación, que solo sirve una vez.

<p align="center">
  <img src="../img/productos/dos-factores.png" alt="Segundo paso del inicio de sesión" width="560">
</p>
<p align="center"><em>Segundo paso del inicio de sesión, con el código de la app.</em></p>

La sesión se cierra sola tras una hora sin actividad. Dos minutos antes aparece un aviso con **Seguir conectado**.

### 3.3. Recuperar la contraseña

Desde el inicio de sesión, **¿Has olvidado tu contraseña?** lleva a esta pantalla. Se escribe el correo de la cuenta y llega un enlace para elegir una contraseña nueva, que caduca en 30 minutos y solo vale una vez. La respuesta es la misma exista o no la cuenta, para no revelar qué correos están registrados. Al cambiar la contraseña se cierran todas las sesiones abiertas.

<p align="center">
  <img src="../img/productos/recuperar.png" alt="Recuperar la contraseña" width="560">
</p>
<p align="center"><em>Recuperar la contraseña.</em></p>

## 4. Hacer un pedido

Los pedidos se hacen desde la **Carta Digital**. Antes de añadir productos hay que elegir cómo se pide.

<p align="center">
  <img src="../img/productos/carta1.png" alt="Carta digital" width="760">
</p>
<p align="center"><em>Carta digital con las formas de pedir, el buscador y las categorías.</em></p>

### 4.1. Formas de pedir

| Forma | Qué se pide |
| :--- | :--- |
| **En Local / Mesa** | La mesa, que sale sola al escanear su QR |
| **Para Recoger** | Un teléfono de contacto para avisos |
| **A Domicilio** | La dirección de entrega, el código postal (obligatorio si el bar reparte solo en algunas zonas) y un teléfono de contacto |

Solo salen las formas de pedir que acepta el bar. Si ha puesto una en pausa (por ejemplo, porque no tiene repartidor) o está fuera de su horario de pedidos, su botón sale desactivado y la carta dice por qué y cuándo se vuelve a poder pedir («Ahora mismo no aceptamos pedidos a domicilio. Motivo: sin repartidor. Se puede pedir hoy a las 21:30.»). La carta se sigue viendo y lo vuelve a mirar sola cada minuto. Debajo dice cuánto se tarda más o menos en la forma elegida («Tiempo estimado: unos 40 min.»).

### 4.2. En mesa

Se pide en mesa **escaneando el código QR de la mesa**: abre la carta con la mesa ya elegida y lo indica con un aviso. El QR lleva un código propio de esa mesa que el servidor comprueba, así que no se puede pedir a nombre de otra mesa cambiando el número en la dirección. Sin QR, la carta pide escanearlo; el personal, en cambio, elige la mesa en el desplegable **Mesa asignada**.

Si la mesa está **reservada**, no admite pedidos hasta que el personal quita la reserva («La mesa está reservada: avisa al camarero.»).

<p align="center">
  <img src="../img/productos/carta2.png" alt="Mesa detectada por el QR" width="620">
</p>
<p align="center"><em>Mesa detectada al escanear su código QR.</em></p>

### 4.3. Para recoger

La recogida es en el propio local: la carta enseña su nombre y su dirección, con el mapa y el enlace a Google Maps. Hay que dejar un **teléfono de contacto para avisos**; con sesión iniciada, **Usar mi teléfono** lo rellena con el del perfil.

<p align="center">
  <img src="../img/productos/carta3.png" alt="Pedido para recoger" width="620">
</p>
<p align="center"><em>Para recoger: dirección del local y teléfono para avisos.</em></p>

### 4.4. A domicilio

Si el bar pone condiciones, la carta las dice al elegir «A Domicilio» («Pedido mínimo a domicilio: 10,00 €.», «Las bebidas, con algo de comer.») y, mientras el carrito no las cumple, dice cuánto falta y no deja seguir. Después se completa la dirección de entrega:

| Campo | Observaciones |
| :--- | :--- |
| Calle / Avenida / Vía | Obligatorio |
| Tipo de inmueble | Piso, casa unifamiliar o urbanización, cada uno con sus campos |
| Portal, planta y puerta | Obligatorios en un piso |
| Código postal | Cinco cifras. Si el bar reparte solo en algunos códigos postales, es obligatorio y la carta avisa al escribirlo si no llega a esa zona («No repartimos en el código postal 28001.»); con uno de fuera no deja seguir |
| Teléfono de contacto | Obligatorio |

Con sesión iniciada, **Usar mis datos** rellena la dirección y el teléfono del perfil. **Ver Ubicación en Google Maps** sirve para comprobar la dirección escrita.

<p align="center">
  <img src="../img/productos/carta4.png" alt="Pedido a domicilio" width="620">
</p>
<p align="center"><em>A domicilio: dirección de entrega.</em></p>

### 4.5. Elegir los productos

1. Buscar por nombre o descripción en **Buscar un plato o una bebida…** (sin preocuparse de las tildes) o elegir la categoría: **Todos**, **Bebidas**, **Entrantes**, **Tapas** o **Postres**. Con muchos productos, la carta va por páginas.
2. Ajustar la cantidad de cada producto con **+** y **−**. Cada producto enseña sus alérgenos con iconos (un círculo de color con un dibujo; al pasar el ratón sale el nombre, y un lector de pantalla lo lee). Si no lleva ninguno de declaración obligatoria lo dice, y si el bar aún no los ha indicado pone «Alérgenos: pregunta al personal».
3. Revisar el **total estimado** en la barra de abajo y pulsar **Confirmar Pedido**.

Lo que se ha **agotado** sale en gris con «Agotado» y no se puede añadir. La carta abierta lo va marcando sola (lo mira cada 30 segundos): si algo se acaba mientras el cliente elige, se entera antes de pedir.

<p align="center">
  <img src="../img/productos/carta5.png" alt="Productos y total estimado" width="620">
</p>
<p align="center"><em>Productos con sus alérgenos y la barra con el total estimado.</em></p>

### 4.6. Ficha del producto: ingredientes y nota

Si el bar ha puesto los ingredientes de un producto, **Ingredientes y nota** abre su ficha, con los ingredientes en el idioma elegido:

- Los que se pueden quitar llevan una casilla: se desmarca lo que no se quiere («sin cebolla»). Los demás solo se enseñan.
- **Nota para la cocina** (opcional, hasta 100 caracteres): «poco hecho», por ejemplo.
- Cada combinación va en su propia línea del pedido: una tortilla normal y otra sin cebolla son dos líneas. El precio no cambia.
- Si al bar se le ha acabado un ingrediente que se puede quitar, sale tachado con «(agotado)» y el plato llega sin él. Si se le ha acabado uno que no se puede quitar, el plato sale agotado en la carta.

La ficha recuerda que **quitar un ingrediente no evita las trazas**: con una alergia, hay que decírselo al personal.

<p align="center">
  <img src="../img/productos/ficha-producto-movil.png" alt="Ficha de la tortilla con sus ingredientes" width="300">
</p>
<p align="center"><em>Ficha de la tortilla: patata y huevo van siempre, la cebolla se puede quitar.</em></p>

### 4.7. Alergias e intolerancias

Encima de los productos, el desplegable **Alergias e intolerancias** muestra los 14 alérgenos de declaración obligatoria (Reglamento (UE) 1169/2011) con su icono y su nombre. Al marcar uno, queda tachado en rojo y la carta esconde los productos que lo llevan y también los que aún no tienen la información, y dice cuántos ha ocultado y por qué. **Quitar el filtro** los vuelve a mostrar. La elección se recuerda en el navegador. La información la indica el bar según su receta: con una alergia grave, conviene confirmarla con el personal.

<p align="center">
  <img src="../img/productos/carta-alergenos.png" alt="Filtro de alérgenos" width="760">
</p>
<p align="center"><em>Filtro de alérgenos: con el gluten marcado, la carta oculta los productos que lo llevan.</em></p>

## 5. Confirmar y pagar

La pantalla **Resumen del Pedido** reúne los datos de entrega, los productos (con lo que se ha quitado y la nota de cada uno), sus precios y el total.

<p align="center">
  <img src="../img/productos/confirmar_pedido.png" alt="Resumen del pedido" width="620">
</p>
<p align="center"><em>Resumen del pedido y forma de pago.</em></p>

### 5.1. Formas de pago

En un pedido en mesa, si el bar separa la cuenta por comensal, se pide además **Tu nombre para la cuenta** (opcional): así el camarero cobra a cada uno lo suyo. El navegador lo recuerda para el siguiente pedido.

| Forma | Qué pasa |
| :--- | :--- |
| **Efectivo / TPV en mesa** (en mesa: **A la cuenta: pago al final**) | Se paga al personal. En la mesa, los pedidos se suman a la cuenta de la mesa y se pagan al terminar, en efectivo o con el datáfono del local. No sale si el bar solo acepta tarjeta |
| **Tarjeta** (en mesa: **Pagar ahora con tarjeta**) | Pago con Stripe. Debajo de la tarjeta hay que marcar **He leído y acepto las condiciones de venta** (el enlace las abre en otra pestaña, en `/condiciones-venta`); sin marcarla no se cobra. En **modo de pruebas** no se cobra dinero real y la pantalla lo avisa con la tarjeta de prueba (4242 4242 4242 4242); con las claves reales del bar, se cobra de verdad. Los datos de la tarjeta van directos a Stripe. El pedido solo se crea cuando el pago se ha cobrado; si la tarjeta se rechaza, se ve el motivo y no se crea nada, y si el pedido no llega a hacerse (se cierra el navegador justo después de pagar), el pago se devuelve solo a los 20 minutos. Tras muchos intentos seguidos, pide esperar unos minutos o pagar en el local. Si el bar no tiene configurado el pago con tarjeta, sale desactivada |

Con tarjeta, el servidor vuelve a mirarlo todo después de cobrar: si justo en ese momento el bar ha pausado esa forma de pedir o alguien se ha llevado la última unidad de algo, el pedido no se hace y **el pago se devuelve solo**.

### 5.2. Finalizar

- **Confirmar y Finalizar Pedido** registra el pedido, lo manda al personal al momento y enseña el número, el total y, si el bar da un tiempo estimado, la **hora estimada** («Hora estimada: 21:40»: cuándo estará listo o, a domicilio, cuándo llegará). Mientras se sigue en la página, la hora se pone al día sola. **Seguir mi pedido** lleva al seguimiento y **Volver a la Carta**, a la carta.
- **Cancelar Pedido** descarta el pedido antes de hacerlo.
- **Volver a la Carta** permite cambiar lo elegido.

<p align="center">
  <img src="../img/productos/pedido-hecho.png" alt="Pedido realizado" width="620">
</p>
<p align="center"><em>Aviso de pedido realizado, con su número, el total y el botón para descargar el ticket.</em></p>

### 5.3. Ticket

El ticket no se descarga solo: el aviso de pedido realizado tiene el botón **Descargar ticket**, para quien lo quiera, y el aviso sigue abierto después de pulsarlo. Es un **ticket simplificado** en PDF con los datos del bar (nombre, titular, NIF, dirección y teléfono, según los haya puesto), el número de pedido (`BH-000123`), la fecha, la forma de pedir, los productos, el total con IVA incluido y la forma de pago. Si el bar cobra con su propio TPV en lugar de con la caja de BarHub, sale como **Resumen del pedido** («No válido como factura»): la factura la hace su TPV.

<p align="center">
  <img src="../img/productos/ticket.png" alt="Ticket simplificado" width="260">
</p>
<p align="center"><em>Ejemplo de ticket simplificado.</em></p>

## 6. Seguimiento y cancelación

**Sigue tu pedido** (la pantalla *Mis Pedidos*) enseña el estado de cada pedido. Los cambios los hace el personal y se ven al momento:

- **Con sesión iniciada** salen todos los pedidos de la cuenta, desde cualquier navegador, y se ponen al día en tiempo real.
- **Sin cuenta**, cada pedido trae su propio enlace de seguimiento, que se guarda en el navegador: ahí salen los pedidos de las últimas 24 horas hechos desde él, y se ponen al día cada 15 segundos. Sin ese enlace nadie más puede ver el pedido.

| Paso | En mesa | Para recoger | A domicilio |
| :-: | :--- | :--- | :--- |
| 1 | **Recibido** | **Recibido** | **Recibido** |
| 2 | **En cocina** | **En cocina** | **En cocina** |
| 3 | **Listo para servir** | **Listo para recoger** | **De camino** |
| 4 | **Entregado** | **Entregado** | **Entregado** |

<p align="center">
  <img src="../img/productos/seguimiento.png" alt="Seguimiento del pedido" width="560">
</p>
<p align="center"><em>Seguimiento de un pedido para recoger que ya está listo.</em></p>

Cada pedido dice su número, la forma de pedir (por ejemplo, «Para recoger en tienda»), la fecha, la hora estimada si el bar la da, el total y, en un desplegable, lo pedido. Los que están **En curso** salen arriba; debajo, los **Servidos, entregados y cancelados**.

**Cancelar.** Recién hecho, mientras la cocina no lo ha empezado y durante los minutos que da el bar (2 de serie), el pedido dice «¿Te has equivocado? Puedes cancelarlo hasta las 21:12.» con **Cancelar pedido**. Pasado ese tiempo, hay que pedírselo al personal. Si es el bar quien cancela un pedido (porque se ha agotado algo, por ejemplo), el seguimiento lo dice con el motivo. En los dos casos, si se pagó con tarjeta, el importe se devuelve.

## 7. Mi perfil

**Mi Perfil** tiene una cabecera y cinco pestañas. La cabecera muestra la foto (al pulsarla se cambia), el nombre, el rol, la fecha de alta y el estado de la cuenta: si el correo está verificado y si la verificación en dos pasos está activa. Cada pestaña tiene su propia dirección (`/perfil/datos`, `/perfil/direccion`, `/perfil/cuenta`, `/perfil/seguridad`, `/perfil/privacidad`) y su propio botón de guardar, así que un error en una no impide guardar otra. En el móvil, las pestañas van en una fila que se desliza.

<p align="center">
  <img src="../img/productos/perfil1.png" alt="Perfil: datos personales" width="760">
</p>
<p align="center"><em>Cabecera del perfil y pestaña Datos personales.</em></p>

| Pestaña | Contenido |
| :--- | :--- |
| **Datos personales** | Nombre y apellidos (**Guardar datos**). El usuario y el correo se muestran; **Cambiar** lleva a Cuenta y correo |
| **Dirección de entrega** | Teléfono, código postal, calle, tipo de inmueble (piso, urbanización o casa, cada uno con sus campos) e instrucciones para el repartidor (**Guardar dirección**) |
| **Cuenta y correo** | Nombre de usuario y correo, con si está verificado. **Cambiar el correo**: se escribe el nuevo y se pulsa **Enviar enlace**; llega un enlace al correo nuevo y un aviso al actual. La cuenta sigue con el correo actual hasta que se abre el enlace (caduca en 24 horas); mientras tanto se ve el cambio pendiente con **Cancelar el cambio** |
| **Seguridad** | Cambiar la contraseña (pide la actual y cierra las sesiones de otros navegadores); activar la verificación en dos pasos con una app de autenticación, generar códigos de recuperación nuevos o desactivarla (solo los clientes: para el personal es obligatoria); y las **sesiones abiertas** (navegador, IP, última actividad) con **Cerrar** y **Cerrar todas las demás** |
| **Privacidad** | **Descargar mis datos**: un archivo JSON con la cuenta, la dirección, los pedidos y las sesiones, sin la contraseña. **Eliminar mi cuenta** (solo clientes): se escribe el nombre de usuario para confirmar; se borran los datos personales y se cierran todas las sesiones, y los pedidos se conservan como registro de venta sin nada que identifique a la persona. No se puede deshacer, y llega un aviso al correo |

<p align="center">
  <img src="../img/productos/perfil-cuenta.png" alt="Perfil: cuenta y correo" width="760">
</p>
<p align="center"><em>Pestaña Cuenta y correo.</em></p>

<p align="center">
  <img src="../img/productos/perfil-seguridad.png" alt="Perfil: seguridad" width="760">
</p>
<p align="center"><em>Pestaña Seguridad: contraseña, verificación en dos pasos y sesiones abiertas.</em></p>

<p align="center">
  <img src="../img/productos/perfil-privacidad.png" alt="Perfil: privacidad" width="760">
</p>
<p align="center"><em>Pestaña Privacidad: descargar los datos y eliminar la cuenta.</em></p>

**Foto de perfil**: se pulsa la foto de la cabecera, se arrastra o elige el archivo y se guarda con **Guardar foto**. JPG, PNG o WebP, de hasta 5 MB; si el archivo no es una imagen de verdad, se rechaza.

<p align="center">
  <img src="../img/productos/perfil2.png" alt="Cambio de foto de perfil" width="620">
</p>
<p align="center"><em>Ventana para cambiar la foto de perfil.</em></p>

Cambiar el correo, descargar los datos, eliminar la cuenta, activar o desactivar la verificación en dos pasos y generar códigos nuevos son acciones protegidas: si han pasado más de 5 minutos desde que se inició sesión, se pide antes la contraseña (o el código de la app, si ya está activada).

Los datos de las dos primeras pestañas se usan en la carta con **Usar mi teléfono** y **Usar mis datos**.

## 8. Modo oscuro

El interruptor de la barra superior cambia entre el tema claro y el oscuro en toda la web.

<p align="center">
  <img src="../img/productos/modo_oscuro.png" alt="Modo oscuro" width="760">
</p>
<p align="center"><em>Modo oscuro.</em></p>

## 9. Idioma

Los tres botones redondos con la bandera de cada idioma, junto al del modo oscuro, pasan toda la parte del cliente (portada, carta, pedido, seguimiento, inicio de sesión, registro, perfil, contacto y textos legales) a **portugués** o **inglés** al momento, sin recargar. La primera visita sale siempre en español y en modo claro; lo que elija el visitante se recuerda en su navegador. Los precios salen con el formato de cada idioma y los alérgenos con su nombre oficial en cada uno.

Los nombres y descripciones de los productos y la presentación y el horario del bar salen en el idioma elegido cuando el bar los ha traducido; si no, en español. Los ingredientes habituales también se traducen. El ticket en PDF sale siempre en español, y las pantallas del personal y de la administración están solo en español.

<p align="center">
  <img src="../img/productos/carta-ingles.png" alt="Carta en inglés" width="760">
</p>
<p align="center"><em>La carta en inglés.</em></p>

## 10. Desde el móvil

La web se adapta al móvil: el menú se recoge en un botón y se vuelve a recoger solo al elegir una opción o al tocar fuera, la carta enseña los productos de uno en uno con sus alérgenos y el total estimado queda fijo abajo. Es la forma habitual de pedir en mesa, escaneando el QR.

<p align="center">
  <img src="../img/productos/carta-movil.png" alt="Carta en el móvil" width="300">
</p>
<p align="center"><em>La carta en el móvil.</em></p>
