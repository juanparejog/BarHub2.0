# Guía de uso del cliente

Esta guía describe cómo utilizar BarHub 2.0 desde la perspectiva del cliente: consultar la carta, realizar un pedido en mesa, para recoger o a domicilio, pagarlo, seguir su estado y gestionar el perfil personal.

## Índice

1. [Acceso a la plataforma](#1-acceso-a-la-plataforma)
2. [Pantalla de inicio](#2-pantalla-de-inicio)
3. [Registro e inicio de sesión](#3-registro-e-inicio-de-sesión)
4. [Realizar un pedido](#4-realizar-un-pedido)
5. [Resumen, pago y confirmación](#5-resumen-pago-y-confirmación)
6. [Seguimiento del pedido](#6-seguimiento-del-pedido)
7. [Perfil de usuario](#7-perfil-de-usuario)
8. [Modo oscuro](#8-modo-oscuro)
9. [Idioma](#9-idioma)
10. [Desde el móvil](#10-desde-el-móvil)

---

## 1. Acceso a la plataforma

La plataforma puede utilizarse **con o sin cuenta de usuario**. La diferencia reside en el seguimiento del pedido:

| Funcionalidad | Sin registrarse | Con sesión iniciada |
| :--- | :---: | :---: |
| Consultar la página de inicio y la carta | Sí | Sí |
| Realizar un pedido en mesa, para recoger o a domicilio | Sí | Sí |
| Pagar con tarjeta o en efectivo | Sí | Sí |
| Seguir el estado del pedido (se actualiza solo) | No | Sí |
| Guardar datos y dirección de entrega predeterminada | No | Sí |
| Personalizar el perfil y la foto | No | Sí |

## 2. Pantalla de inicio

La página de inicio presenta el establecimiento: un carrusel de imágenes de especialidades y espacios, la descripción del local, su ubicación, el horario de apertura, el teléfono de reservas y un mapa interactivo con el enlace a Google Maps.

<p align="center">
  <img src="../img/productos/inicio.png" alt="Pantalla de inicio" width="760">
</p>
<p align="center"><em>Pantalla de inicio de BarHub 2.0.</em></p>

Desde la barra superior se accede a **Inicio** y **Carta**, así como a las opciones **Iniciar sesión** y **Registrarse**. Los botones inferiores de la tarjeta principal (**Ver Carta Digital**, **Iniciar Sesión** y **Registrarse**) ofrecen los mismos accesos.

## 3. Registro e inicio de sesión

### 3.1. Registro

Para crear una cuenta se completan los siguientes campos y se aceptan la Política de Privacidad y los Términos y Condiciones:

| Campo | Descripción |
| :--- | :--- |
| Nombre de usuario | Identificador único de la cuenta |
| Nombre y primer apellido | Datos personales básicos |
| Correo | Dirección de correo electrónico |
| Contraseña y repetición | Credencial de acceso, introducida dos veces para evitar errores |

<p align="center">
  <img src="../img/productos/registro.png" alt="Formulario de registro" width="260">
  &nbsp;&nbsp;&nbsp;
  <img src="../img/productos/login.png" alt="Formulario de inicio de sesión" width="260">
</p>
<p align="center"><em>Formularios de registro (izquierda) e inicio de sesión (derecha).</em></p>

Al registrarse llega un correo con un enlace para **confirmar la dirección**. Hasta abrirlo no se puede iniciar sesión; si el correo no llega, la pantalla de inicio de sesión permite pedir otro. El enlace caduca en 24 horas.

### 3.2. Inicio de sesión

Se introducen el **nombre de usuario** y la **contraseña**. El icono situado en el campo de contraseña permite mostrarla u ocultarla. Tras 5 intentos fallidos seguidos, la cuenta se bloquea 15 minutos.

Si el cliente ha activado la **verificación en dos pasos** en su perfil (para los clientes es opcional), después de la contraseña se pide el código de 6 dígitos de su app de autenticación. Sin el móvil, se puede entrar con uno de los códigos de recuperación, que solo sirve una vez.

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

## 4. Realizar un pedido

Los pedidos se realizan desde la **Carta Digital**. Antes de añadir productos es necesario elegir la modalidad del pedido.

<p align="center">
  <img src="../img/productos/carta1.png" alt="Carta digital" width="760">
</p>
<p align="center"><em>Carta digital con la selección de modalidad, el buscador y las categorías de producto.</em></p>

### 4.1. Modalidades de pedido

| Modalidad | Información requerida |
| :--- | :--- |
| **En local / mesa** | Mesa asignada |
| **Para recoger** | Teléfono de contacto para avisos |
| **A domicilio** | Dirección de entrega, código postal (si el local reparte solo en algunas zonas) y teléfono de contacto |

Si el local ha puesto en pausa una forma de pedir (por ejemplo, porque no tiene repartidor) o está fuera de su horario de pedidos, su botón sale desactivado y la carta dice por qué y cuándo se vuelve a poder pedir («Ahora mismo no aceptamos pedidos a domicilio. Motivo: sin repartidor. Se puede pedir hoy a las 21:30.»). La carta se sigue viendo, pero no deja pedir de esa forma; se comprueba sola cada minuto. Debajo, la carta dice cuánto se tarda más o menos en la forma elegida («Tiempo estimado: unos 40 min.»).

### 4.2. Pedido en mesa

La mesa se asocia al pedido escaneando el **código QR** de la mesa, que abre la carta con la mesa ya elegida y lo indica con un aviso. El personal puede elegir la mesa en el desplegable **Mesa asignada**, que muestra el estado de cada mesa (disponible, ocupada o reservada). Una mesa reservada no admite pedidos hasta que el personal quita la reserva. Hasta que no se indica la mesa, la carta muestra un aviso y no permite añadir productos.

<p align="center">
  <img src="../img/productos/carta2.png" alt="Selección de mesa" width="620">
</p>
<p align="center"><em>Mesa detectada al escanear su código QR.</em></p>

### 4.3. Pedido para recoger

Se utiliza una única tienda de recogida (**BarHub Principal**), cuya dirección se muestra junto con un mapa. El cliente debe indicar un **teléfono de contacto para avisos**. Si ha iniciado sesión, el botón **Usar mi teléfono** rellena el campo con el dato guardado en el perfil.

<p align="center">
  <img src="../img/productos/carta3.png" alt="Pedido para recoger" width="620">
</p>
<p align="center"><em>Modalidad para recoger.</em></p>

### 4.4. Pedido a domicilio

Se completa la dirección de entrega:

| Campo | Observaciones |
| :--- | :--- |
| Calle / avenida / vía | Obligatorio |
| Tipo de inmueble | Piso / Departamento, Casa unifamiliar o Urbanización |
| Número de portal, planta y puerta | Obligatorios para pisos |
| Código postal | Cinco cifras. Si el local reparte solo en algunos códigos postales, es obligatorio y la carta avisa al escribirlo si no llega a esa zona; con uno de fuera no deja seguir |
| Teléfono de contacto | Obligatorio |

Con sesión iniciada, el botón **Usar mis datos** completa el formulario con la dirección y el teléfono del perfil. El botón **Ver Ubicación en Google Maps** permite comprobar la dirección introducida.

<p align="center">
  <img src="../img/productos/carta4.png" alt="Pedido a domicilio" width="620">
</p>
<p align="center"><em>Modalidad a domicilio.</em></p>

### 4.5. Selección de productos

1. Buscar el producto por su nombre o su descripción en **Buscar un plato o una bebida...** (no hace falta escribir las tildes) o elegir la categoría: **Todos**, **Bebidas**, **Entrantes**, **Tapas** o **Postres**. Con muchos productos, la carta se reparte en páginas.
2. Ajustar la cantidad de cada producto con los botones **+** y **−**. Cada producto muestra sus alérgenos con iconos (un círculo de color con un dibujo por alérgeno; al pasar el ratón sale el nombre, y un lector de pantalla lo lee). Si no lleva ninguno de declaración obligatoria lo dice, y si el bar aún no los ha indicado pone «Alérgenos: pregunta al personal».
3. Revisar el **total estimado** en la barra inferior.
4. Pulsar **Confirmar Pedido**.

<p align="center">
  <img src="../img/productos/carta5.png" alt="Selección de productos y total estimado" width="620">
</p>
<p align="center"><em>Productos con sus alérgenos y barra con el total estimado.</em></p>

**Alergias e intolerancias.** Encima de los productos, el desplegable **Alergias e intolerancias** muestra los 14 alérgenos de declaración obligatoria (Reglamento (UE) 1169/2011) con su icono y su nombre. Al marcar uno, queda tachado en rojo y la carta esconde los productos que lo llevan y también los que aún no tienen la información, e indica cuántos ha ocultado y por qué. **Quitar el filtro** los vuelve a mostrar. La elección se recuerda en el navegador para la próxima visita. La información la indica el bar según la receta: con una alergia grave, conviene confirmarla con el personal.

<p align="center">
  <img src="../img/productos/carta-alergenos.png" alt="Filtro de alérgenos" width="760">
</p>
<p align="center"><em>Filtro de alérgenos: con el gluten marcado, la carta oculta los 5 productos que lo llevan.</em></p>

## 5. Resumen, pago y confirmación

La pantalla **Resumen del Pedido** reúne los datos de entrega, la tabla de productos con cantidades, precios unitarios y subtotales, y el resumen de pago.

<p align="center">
  <img src="../img/productos/confirmar_pedido.png" alt="Resumen del pedido" width="620">
</p>
<p align="center"><em>Resumen del pedido y selección del método de pago.</em></p>

### 5.1. Métodos de pago

En un pedido en mesa, si el local separa la cuenta por comensal, la confirmación pide además **Tu nombre para la cuenta** (opcional): así el camarero puede cobrar a cada uno lo suyo. El navegador lo recuerda para el siguiente pedido.

| Método | Descripción |
| :--- | :--- |
| **Efectivo / TPV en mesa** (en mesa: **A la cuenta: pago al final**) | El pago se realiza al personal. El pedido queda pendiente de cobro hasta que un empleado lo registra. En la mesa, los pedidos se suman a la cuenta de la mesa y se pagan al terminar, en efectivo o con el datáfono del local |
| **Tarjeta de crédito** (en mesa: **Pagar ahora con tarjeta**) | Pago con tarjeta con Stripe en **modo de pruebas**: no se cobra dinero real y la pantalla lo avisa con la tarjeta de prueba que se puede usar (4242 4242 4242 4242). Los datos de la tarjeta van directos a Stripe. El pedido solo se crea cuando el pago se ha cobrado; si la tarjeta se rechaza, se ve el motivo y no se crea nada. Si el local no tiene configurado el pago con tarjeta, la opción aparece desactivada |

### 5.2. Finalización

- **Confirmar y Finalizar Pedido** registra el pedido, lo envía al personal al momento y muestra el número del pedido, el total y, si el local da un tiempo estimado, la hora estimada («Hora estimada: 21:40»: cuándo estará listo o, a domicilio, cuándo llegará). Si justo entonces el local ha pausado esa forma de pedir, el pedido no se hace y, si se pagó con tarjeta, el pago se devuelve solo. Desde ese aviso, **Seguir mi pedido** lleva al seguimiento y **Volver a la Carta**, a la carta.
- **Cancelar Pedido** descarta la operación.
- **Volver a la Carta** permite modificar la selección.

<p align="center">
  <img src="../img/productos/pedido-hecho.png" alt="Pedido realizado" width="620">
</p>
<p align="center"><em>Aviso de pedido realizado, con su número y el total.</em></p>

### 5.3. Ticket

Al finalizar se descarga un **ticket simplificado** en PDF con el número de pedido, la fecha, la modalidad, el detalle de productos, el total con IVA incluido y el método de pago.

<p align="center">
  <img src="../img/productos/ticket.png" alt="Ticket simplificado" width="260">
</p>
<p align="center"><em>Ejemplo de ticket simplificado.</em></p>

## 6. Seguimiento del pedido

Los usuarios con sesión iniciada disponen de la opción **Sigue tu pedido**, que muestra el estado de sus comandas. Los cambios de estado los realizan los empleados y se ven al momento, sin recargar la página. Solo llegan los avisos de los pedidos propios.

| Fase | En mesa | Para recoger | A domicilio |
| :--- | :--- | :--- | :--- |
| 1 | **Recibido**: el pedido está registrado | **Recibido** | **Recibido** |
| 2 | **En cocina**: se está preparando | **En cocina** | **En cocina** |
| 3 | **Listo para servir** | **Listo para recoger** | **De camino** |
| 4 | **Entregado** | **Entregado** | **Entregado** |

<p align="center">
  <img src="../img/productos/seguimiento.png" alt="Seguimiento del pedido" width="560">
</p>
<p align="center"><em>Seguimiento de un pedido para recoger que ya está listo.</em></p>

Cada pedido muestra su número, la modalidad (por ejemplo, «Para recoger en tienda»), la fecha, la hora estimada (si el local la da), el total y un desplegable con los artículos incluidos.

## 7. Perfil de usuario

La sección **Mi Perfil** se organiza en una cabecera y varias pestañas. La cabecera muestra la foto (al pulsarla se cambia), el nombre, el rol, la fecha de alta y el estado de la cuenta: si el correo está verificado y si la verificación en dos pasos está activa. Cada pestaña tiene su propia dirección (`/perfil/datos`, `/perfil/direccion`, `/perfil/cuenta`, `/perfil/seguridad`, `/perfil/privacidad`) y su propio botón de guardar, así que un error en una no impide guardar otra. En el móvil, las pestañas se muestran en una fila que se desliza.

<p align="center">
  <img src="../img/productos/perfil1.png" alt="Perfil: datos personales" width="760">
</p>
<p align="center"><em>Cabecera del perfil y pestaña Datos personales.</em></p>

| Pestaña | Contenido |
| :--- | :--- |
| **Datos personales** | Nombre y apellidos (se guardan con **Guardar datos**). El usuario y el correo se muestran; el enlace **Cambiar** lleva a la pestaña Cuenta y correo |
| **Dirección de entrega** | Teléfono, código postal, calle, tipo de inmueble (piso, urbanización o casa, cada uno con sus campos) e instrucciones para el repartidor (**Guardar dirección**) |
| **Cuenta y correo** | Nombre de usuario y correo, con si está verificado. **Cambiar el correo**: se escribe el nuevo y se pulsa **Enviar enlace**; llega un enlace al correo nuevo y un aviso al actual. La cuenta sigue con el correo actual hasta que se abre el enlace (caduca en 24 horas); mientras tanto se muestra el cambio pendiente con **Cancelar el cambio** |
| **Seguridad** | Cambiar la contraseña (pide la actual y cierra las sesiones abiertas en otros navegadores); activar la verificación en dos pasos con una app de autenticación, generar códigos de recuperación nuevos o desactivarla (solo los clientes: para el personal es obligatoria); y la lista de **sesiones abiertas** (navegador, IP, última actividad) con **Cerrar** y **Cerrar todas las demás** |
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

**Foto de perfil**: se pulsa la foto de la cabecera, se arrastra o elige el archivo y se guarda con **Guardar foto**. Formatos JPG, PNG o WebP, máximo 5 MB; si el archivo no es una imagen real, se rechaza.

<p align="center">
  <img src="../img/productos/perfil2.png" alt="Cambio de foto de perfil" width="620">
</p>
<p align="center"><em>Ventana para cambiar la foto de perfil.</em></p>

Cambiar el correo, descargar los datos, eliminar la cuenta, activar o desactivar la verificación en dos pasos y generar códigos nuevos son acciones protegidas: si han pasado más de 5 minutos desde que se inició sesión, se pide antes la contraseña (o el código de la app, si ya está activada).

Los datos de las dos primeras pestañas se reutilizan en los pedidos para recoger y a domicilio mediante los botones **Usar mi teléfono** y **Usar mis datos**.

## 8. Modo oscuro

El interruptor situado en la esquina superior derecha de la barra de navegación alterna entre el tema claro y el tema oscuro en toda la aplicación.

<p align="center">
  <img src="../img/productos/modo_oscuro.png" alt="Modo oscuro" width="760">
</p>
<p align="center"><em>Pantalla de inicio en modo oscuro.</em></p>

## 9. Idioma

Los tres botones redondos con la bandera de cada idioma, junto al del modo oscuro, cambian toda la parte del cliente (portada, carta, pedido, seguimiento, inicio de sesión, registro, perfil, contacto y textos legales) a **portugués** o **inglés** al momento, sin recargar. La primera visita sale siempre en español y en modo claro; lo que elija el visitante se recuerda en su navegador. Los precios se muestran con el formato de cada idioma y los alérgenos con su nombre oficial en cada uno.

Los nombres y descripciones de los productos salen en el idioma elegido cuando el bar los ha traducido; si no, en español. El ticket en PDF sale siempre en español. Las pantallas del personal y de la administración están solo en español.

<p align="center">
  <img src="../img/productos/carta-ingles.png" alt="Carta en inglés" width="760">
</p>
<p align="center"><em>La carta en inglés.</em></p>

## 10. Desde el móvil

La web se adapta al móvil: el menú se recoge en un botón, la carta muestra los productos de uno en uno con sus alérgenos y el total estimado queda fijo abajo. Es la forma habitual de pedir en mesa, escaneando el QR.

<p align="center">
  <img src="../img/productos/carta-movil.png" alt="Carta en el móvil" width="300">
</p>
<p align="center"><em>La carta en el móvil.</em></p>
