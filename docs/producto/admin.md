# Guía de uso del administrador

Esta guía describe las funciones exclusivas del rol de administrador. Además de todas las vistas del cliente y del empleado, el administrador dispone del menú **Admin**, con el **Panel de Gestión**, las **Métricas**, el **Registro de jornada** y la **Auditoría**.

## Índice

1. [Acceso al menú de administración](#1-acceso-al-menú-de-administración)
2. [Panel de gestión](#2-panel-de-gestión)
3. [Gestión de productos](#3-gestión-de-productos)
4. [Gestión de pedidos, usuarios, mesas y detalles](#4-gestión-de-pedidos-usuarios-mesas-y-detalles)
5. [Métricas](#5-métricas)
6. [Registro de jornada](#6-registro-de-jornada)
7. [Auditoría](#7-auditoría)
8. [Acciones protegidas](#8-acciones-protegidas)
9. [Funciones del local](#9-funciones-del-local)
10. [Horario y tiempos de pedidos](#10-horario-y-tiempos-de-pedidos)
11. [Plano del local](#11-plano-del-local)

---

## 1. Acceso al menú de administración

El menú **Admin** aparece en la barra de navegación únicamente para los usuarios con rol de administrador. Al desplegarlo se ofrecen cuatro opciones.

<p align="center">
  <img src="../img/productos/admin1.png" alt="Menú de administración" width="760">
</p>
<p align="center"><em>Menú desplegable Admin.</em></p>

| Opción | Función |
| :--- | :--- |
| **Panel de Gestión** | Consulta y mantenimiento de los datos de la base de datos mediante tablas |
| **Métricas** | Estadísticas de negocio por periodo |
| **Registro de jornada** | Entradas, salidas y horas del personal |
| **Auditoría** | Quién hizo qué en la aplicación, cuándo y desde dónde |

> En una instalación nueva con datos de demostración (`APP_SEED_DEMO=true`), el usuario `admin` se crea con la contraseña definida en `APP_SEED_ADMIN_PASSWORD`. Esa contraseña no está en el repositorio. Como el resto del personal, el administrador entra siempre con **verificación en dos pasos**: la primera vez la configura con su app de autenticación y guarda sus códigos de recuperación (paso a paso en la [guía del empleado](empleado.md#11-verificación-en-dos-pasos)). Su sesión se cierra tras 15 minutos sin actividad y, como mucho, a las 8 horas.

## 2. Panel de gestión

El **Panel de Administración** es el punto de entrada a la gestión de datos. Muestra cuatro indicadores y cinco accesos a las tablas de gestión.

<p align="center">
  <img src="../img/productos/admin2.png" alt="Panel de administración" width="760">
</p>
<p align="center"><em>Panel de administración.</em></p>

### 2.1. Indicadores

| Indicador | Descripción |
| :--- | :--- |
| **Pedidos totales** | Número de pedidos registrados |
| **Mesas disponibles** | Mesas libres sobre el total |
| **Caja total** | Ventas de los pedidos ya cobrados |
| **Estado del sistema** | Situación operativa de la plataforma |

### 2.2. Tablas de gestión

| Acceso | Contenido |
| :--- | :--- |
| **Detalles de Pedido** | Líneas de cada pedido |
| **Gestionar Mesas** | Disposición y estado de las mesas |
| **Gestionar Pedidos** | Consulta y flujo de todos los pedidos realizados |
| **Gestionar Productos** | Catálogo de la carta |
| **Gestionar Usuarios** | Usuarios registrados, roles y permisos |

## 3. Gestión de productos

La gestión de productos se toma como ejemplo del funcionamiento común de todas las tablas del panel.

### 3.1. Listado

<p align="center">
  <img src="../img/productos/admin3.png" alt="Listado de productos" width="760">
</p>
<p align="center"><em>Listado de productos del catálogo.</em></p>

La tabla muestra nombre, descripción, precio, tipo e imagen de cada producto, junto con el recuento total de registros. Las tablas largas van por páginas, con el tamaño de página a elegir (10, 25, 50 o 100).

| Elemento | Función |
| :--- | :--- |
| **Buscador** | Filtra por nombre, descripción o tipo |
| **Cabeceras ordenables** | Ordenan la tabla por la columna seleccionada |
| **Nuevo** | Abre el formulario de alta |
| **Volver** | Regresa al panel de administración |

### 3.2. Acciones por registro

| Icono | Acción | Descripción |
| :--- | :--- | :--- |
| Ojo | **Ver** | Muestra el detalle de un único registro |
| Lápiz | **Editar** | Abre el formulario con los datos actuales |
| Papelera | **Eliminar** | Elimina el registro, previa confirmación |

### 3.3. Crear un producto

Se pulsa **Nuevo** y se completa el formulario **Gestión de Producto**:

| Campo | Descripción |
| :--- | :--- |
| Nombre | Denominación del producto |
| Descripción | Texto descriptivo |
| Precio | Importe unitario |
| Tipo | Categoría: bebida, entrante, tapa o postre |
| Traducciones | Nombre y descripción en portugués y en inglés para la carta en esos idiomas. Son opcionales: lo que se deje en blanco se muestra en español |
| Alérgenos | Casilla **Información de alérgenos revisada** y, al marcarla, los 14 alérgenos de declaración obligatoria, con su icono, para indicar los que lleva. Sin marcar, la carta dice «Alérgenos: pregunta al personal» y el producto no aparece a quien filtra por alérgenos. Marcada sin ningún alérgeno, la carta dice que no lleva ninguno de declaración obligatoria |
| Imagen | Archivo JPG, PNG o WebP de hasta 5 MB, arrastrándolo al recuadro o seleccionándolo manualmente. El servidor comprueba que realmente es una imagen |

<p align="center">
  <img src="../img/productos/admin4.png" alt="Formulario de alta de producto" width="620">
</p>
<p align="center"><em>Formulario de alta de producto, con las traducciones y la casilla de alérgenos.</em></p>

Los cambios se confirman con **Guardar**. El botón **Volver** descarta la operación.

### 3.4. Ver un producto

La vista de detalle muestra el registro seleccionado y ofrece el botón **Editar Registro**.

<p align="center">
  <img src="../img/productos/admin5.png" alt="Detalle de producto" width="620">
</p>
<p align="center"><em>Detalle de un producto, con los iconos de sus alérgenos.</em></p>

### 3.5. Editar un producto

El formulario de edición carga los datos existentes y la imagen actual. Se modifican los campos necesarios y se confirma con **Guardar**.

<p align="center">
  <img src="../img/productos/admin6.png" alt="Edición de producto" width="760">
</p>
<p align="center"><em>Edición de las croquetas: traducciones, alérgenos revisados (gluten, huevos y lácteos) e imagen actual.</em></p>

## 4. Gestión de pedidos, usuarios, mesas y detalles

Las tablas de **pedidos**, **usuarios**, **mesas** y **detalles de pedido** siguen el mismo patrón que la de productos: listado con buscador y ordenación, y las acciones **Ver**, **Editar** y **Eliminar** sobre cada registro, además de la creación de nuevos registros.

| Tabla | Uso principal |
| :--- | :--- |
| **Pedidos** | Consultar y corregir pedidos, estados y pagos. Se filtra por estado y se ordena por fecha o importe |
| **Detalles de pedido** | Revisar o ajustar las líneas de un pedido concreto |
| **Usuarios** | Gestionar cuentas, roles y permisos |
| **Mesas** | Mantener las mesas del establecimiento y su estado |

<p align="center">
  <img src="../img/productos/pedidos-admin.png" alt="Gestión de pedidos" width="760">
</p>
<p align="center"><em>Gestión de pedidos: uno para recoger, uno a domicilio y uno en mesa.</em></p>

### 4.1. Usuarios y personal

La tabla de usuarios indica el rol de cada cuenta y si tiene activa la verificación en dos pasos.

<p align="center">
  <img src="../img/productos/usuarios.png" alt="Gestión de usuarios" width="760">
</p>
<p align="center"><em>Gestión de usuarios: el administrador, una clienta y una empleada.</em></p>

- **Alta de un empleado.** **Crear Nuevo** abre el formulario: usuario, correo, contraseña inicial, rol **EMPLEADO** y sus datos. Las cuentas que crea el administrador no necesitan confirmar el correo. En su primera entrada, el empleado configura su verificación en dos pasos.
- **Restablecer la verificación en dos pasos.** Si un empleado pierde el móvil y los códigos de recuperación, el icono **Restablecer verificación en dos pasos** de su fila se la quita y cierra sus sesiones. En su próxima entrada la configura de nuevo. La del propio administrador no se puede quitar así.
- **Cambiar la contraseña o los roles** de otro usuario cierra todas sus sesiones abiertas.

<p align="center">
  <img src="../img/productos/usuario-alta.png" alt="Alta de un empleado" width="760">
</p>
<p align="center"><em>Alta de una empleada con el rol EMPLEADO.</em></p>

> Las operaciones de eliminación son definitivas. Se recomienda revisar el registro con la acción **Ver** antes de eliminarlo.

## 5. Métricas

El panel **Métricas y Analítica** presenta el rendimiento del negocio. La información se filtra por periodo y se organiza en cuatro pestañas.

### 5.1. Periodo de análisis

El selector superior derecho permite elegir el intervalo:

| Periodo | Ámbito |
| :--- | :--- |
| **Hoy** | Día en curso |
| **Esta semana** | Semana en curso |
| **Este mes** | Mes en curso |
| **Este año** | Año en curso |
| **Histórico** | Todos los datos registrados |

### 5.2. Indicadores generales

Todas las pestañas comparten cuatro indicadores:

| Indicador | Descripción |
| :--- | :--- |
| **Ingresos totales** | Dinero generado en el periodo |
| **Total pedidos** | Número de pedidos realizados |
| **Ticket promedio** | Importe medio por pedido |
| **Producto estrella** | Producto más vendido |

### 5.3. Finanzas e ingresos

Gráfico de líneas **Dinero generado vs tiempo**, que muestra la evolución de los ingresos en euros a lo largo del periodo seleccionado.

<p align="center">
  <img src="../img/productos/metrica1.png" alt="Métricas de finanzas e ingresos" width="760">
</p>
<p align="center"><em>Evolución de los ingresos.</em></p>

### 5.4. Productos y ventas

Incluye el gráfico de barras **Top productos más vendidos** y el **Ranking de productos vendidos**, con la posición, el producto, la categoría y las unidades vendidas. El ranking puede filtrarse por **Bebidas**, **Tapas**, **Entrantes** o **Postres**.

<p align="center">
  <img src="../img/productos/metricas2.png" alt="Métricas de productos y ventas" width="620">
</p>
<p align="center"><em>Productos más vendidos y ranking.</em></p>

### 5.5. Modalidad de pedidos

Gráfico circular que muestra la distribución de los pedidos entre **A domicilio**, **A recoger** y **En mesa**.

<p align="center">
  <img src="../img/productos/metricas3.png" alt="Métricas de modalidad de pedidos" width="620">
</p>
<p align="center"><em>Distribución de los pedidos por modalidad.</em></p>

La pestaña **Todas las métricas** reúne los tres bloques anteriores en una única vista.

## 6. Registro de jornada

**Admin → Registro de jornada** (`/admin/registro-jornada`) muestra las entradas y salidas del personal. El turno empieza al iniciar sesión y termina con **Terminar turno**; si el empleado no lo pulsa, se cierra solo con su última actividad cuando ya no le quedan sesiones abiertas.

<p align="center">
  <img src="../img/productos/registro-jornada.png" alt="Registro de jornada" width="760">
</p>
<p align="center"><em>Registro de jornada de los últimos 7 días, con el turno de la empleada en curso.</em></p>

- **Periodo:** rangos rápidos (**Hoy**, **Últimos 7 días**, **Últimos 30 días**) o fechas a mano con **Consultar**.
- **Tarjetas:** el total de horas del periodo y una tarjeta por persona con sus horas y su número de turnos.
- **Tabla:** cada turno con su fecha, entrada, salida, duración y estado (**En curso**, **Terminado** o **Cerrado sin fichar**), por páginas.

## 7. Auditoría

**Admin → Auditoría** (`/admin/auditoria`) muestra el registro de lo que pasa en la cuenta de cada usuario y en la gestión: sirve para investigar un problema («¿quién cambió los roles de este empleado?», «¿alguien está probando contraseñas?») y para demostrar lo que ocurrió. Las entradas no se pueden modificar ni borrar desde la aplicación y se borran solas al año.

| Columna | Contenido |
| :--- | :--- |
| **Fecha** | Día y hora, con segundos |
| **Usuario** | Quien hizo la acción. En un inicio de sesión fallido, el nombre que se escribió, exista o no la cuenta. En una cuenta eliminada, `eliminado-<número>` |
| **Acción** | Inicio de sesión y su segundo paso, cierre de sesión, confirmación de identidad, registro, cambios de contraseña y de correo, verificación en dos pasos, sesiones cerradas, datos descargados, cuenta eliminada, usuarios creados, editados y borrados, apertura y cierre de caja, y **acceso denegado** (alguien con sesión intentó algo que su rol no permite) |
| **Resultado** | **Correcto**, **Rechazado** (contraseña o código incorrectos, sin permiso, datos no válidos, falta confirmar la identidad), **Bloqueado** (demasiados intentos) o **Error** |
| **IP** | Desde dónde se hizo |
| **Detalle** | Sobre quién se actuó (por ejemplo, `usuario 12 (ana)`), qué cambió (por ejemplo, `roles: CLIENTE -> EMPLEADO`) y la petición (`PUT /usuarios/12`). Nunca contraseñas, códigos ni enlaces |

Por defecto se ven los últimos 7 días, con los mismos rangos rápidos que el registro de jornada. Se puede filtrar por fechas, por usuario (basta con una parte del nombre), por acción y por resultado; hay 50 entradas por página.

<p align="center">
  <img src="../img/productos/auditoria.png" alt="Registro de auditoría" width="760">
</p>
<p align="center"><em>Auditoría de una instalación recién estrenada: el administrador entra y configura su verificación en dos pasos, da de alta a una empleada, que hace lo mismo, una clienta se registra y la caja se abre y se cierra.</em></p>

## 8. Acciones protegidas

Algunas acciones piden **confirmar que eres tú** (el código de la app o, sin la verificación en dos pasos, la contraseña) si han pasado más de 5 minutos desde que se inició sesión o desde la última confirmación: crear y borrar usuarios, editar a otro usuario (sus datos, su contraseña o sus roles), restablecer la verificación en dos pasos de un empleado, y las acciones delicadas del propio perfil (cambiar el correo, descargar los datos, cambiar la verificación en dos pasos). Así, una sesión que se haya quedado abierta en otro ordenador no basta para hacerlas.

## 9. Funciones del local

En **Admin → Ajustes del local**, la sección **Funciones** enciende o apaga las partes grandes de BarHub. Una función apagada no sale en el menú, su pantalla no abre aunque se escriba la dirección (se vuelve al inicio con un aviso) y el servidor la rechaza. Apagarla no borra nada: al encenderla, sus datos vuelven.

| Función | Apagada |
| :--- | :--- |
| **Pantalla de comandas en cocina o barra** | No hay pantalla de comandas: los pedidos se avanzan y se cancelan desde la sala (**Estado mesas**, «Pedidos en curso») |
| **Caja de BarHub** | El local cobra con su TPV: no hay caja ni recuento, y el ticket sale como resumen del pedido |
| **Cuentas de cliente** | No hay registro: los clientes piden sin cuenta y siguen su pedido por su enlace |
| **Cuenta de la mesa por comensal** | No se pide el nombre al pedir en mesa y la cuenta se cobra entera. Necesita **Pedido en mesa con QR**: sin él se apaga sola y no se puede encender |
| **Stock de productos** (apagada por defecto) | Todo se puede pedir y no hay pantalla **Stock**; las unidades y los agotados se guardan para cuando se encienda. Encendida, ver la [guía del empleado](empleado.md#8-stock) |
| **Ingredientes y proveedores** (apagada por defecto) | Los ingredientes son solo informativos y no hay pantallas **Ingredientes** ni **Proveedores**; su estado, los proveedores y a quién se le pide cada cosa se guardan. Necesita **Stock de productos**: sin él se apaga sola y no se puede encender. Encendida, ver la guía del empleado: [Ingredientes](empleado.md#9-ingredientes) y [Proveedores y lista de la compra](empleado.md#10-proveedores-y-lista-de-la-compra). El administrador da de alta los proveedores y elige el de cada ingrediente y cada producto |
| **Mapa de mesas** (apagada por defecto) | No hay **Plano del local** y el camarero ve las mesas en lista; el plano dibujado se guarda. Encendida, ver [Plano del local](#11-plano-del-local) |
| **Carrusel de fotos en la portada** | La portada no enseña las fotos grandes |

Las formas de pedir y de pagar (en mesa, para recoger, a domicilio y sus condiciones, efectivo y los minutos para que el cliente cancele) están en la sección **Pedidos y pagos**.

## 10. Horario y tiempos de pedidos

En **Admin → Ajustes del local**, arriba, **Pedidos ahora** pausa cada forma de pedir y suma minutos al tiempo estimado, igual que en las comandas ([guía del empleado](empleado.md#40-pedidos-ahora-pausar-y-sumar-minutos)). Eso es para el momento; lo de siempre está en la sección **Horario y tiempos de pedidos** del formulario:

| Ajuste | Qué hace |
| :--- | :--- |
| **Limitar los pedidos a un horario** | Si se marca, los clientes solo piden dentro de las franjas de cada día (hasta dos: comida y cena; hora de Madrid). Un día sin franjas no se pide. **Copiar el lunes a todos los días** rellena la semana de una vez. Una franja que acaba después de medianoche (`20:00` a `01:00`) se escribe tal cual. Fuera de horario la carta se ve, pero no deja pedir y dice cuándo se abre. Sin marcar, se pide a cualquier hora. No cambia el horario de la portada, que es solo texto |
| **Dejar de pedir para recoger y a domicilio antes del cierre** | Minutos antes del final de cada franja en los que ya no se piden para recoger ni a domicilio, para que dé tiempo a hacerlos (en mesa se sigue pidiendo). 0, hasta el final |
| **Tiempo estimado** | Minutos que se tarda de normal en cada forma de pedir (para recoger 20 y a domicilio 40 de serie; en mesa 0, que es no dar hora). El cliente lo ve en la carta y, al pedir, la hora («para las 21:40»), que también sale en su seguimiento y en la comanda |
| **Zona de reparto** | Códigos postales a los que se lleva a domicilio, separados por comas o espacios. Vacía, a cualquiera. Con zona, el cliente tiene que poner el código postal y la carta le avisa si no llega |

Los gastos de envío no están todavía.

## 11. Plano del local

Con la función **Mapa de mesas** encendida, **Admin → Plano del local** dibuja el local para que el camarero vea cada mesa en su sitio ([guía del empleado](empleado.md#24-sala-en-plano)).

- **Zonas**: el local se divide en zonas con el nombre que se quiera (Planta 1, Planta 2, Terraza 1…, hasta 12), cada una en su pestaña. **+ Zona** crea una con el primer nombre libre de la lista; sin nada elegido, el panel de la derecha deja cambiar el nombre (escribiéndolo o con los nombres rápidos), si se dibuja como **Interior** o como **Terraza** (los nombres de exterior la ponen sola como terraza), su tamaño en casillas y su orden (**Antes** / **Después**). **Borrar esta zona** pide confirmación, quita sus elementos y deja sus mesas **sin colocar** (no las borra).
- **Mesas**: **+ Mesa** crea una mesa con el siguiente número libre en un hueco de la zona (y **+ Barra**, **+ Puerta**, **+ Pared** y **+ Columna**, los elementos fijos); cada mesa se dibuja con una silla por plaza. Para pasar una mesa a otra zona, se elige y se cambia su **Zona**: va al primer hueco libre de esa zona; las mesas sin colocar salen en una lista para ponerlas en la zona que se está viendo. Cada mesa tiene número (el que ven el camarero y los clientes, del 1 al 999 y sin repetir), forma (cuadrada, redonda o alargada), ancho, alto, giro de 0 o 90° y plazas. **Quitar del plano** la deja sin colocar; para borrarla del todo, desde **Mesas**.
- **Elementos fijos**: barra, puerta, pared y columna, solo para orientarse.
- **Mover**: se arrastran con el ratón o el dedo y se ajustan a la rejilla. Con el teclado: se elige una con el tabulador, las **flechas** la mueven una casilla, **R** la gira, **Supr** la quita del plano y **Esc** la suelta.
- **Guardar el plano** guarda todo a la vez y el camarero lo ve al momento. No deja guardar si dos cosas se montan, algo se sale de su zona o dos mesas tienen el mismo número, y dice qué falla. Si otro administrador lo ha guardado mientras tanto, avisa y ofrece recargarlo (se pierden los cambios propios). Cerrar o recargar la pestaña con cambios sin guardar pide confirmación.

El número de cada mesa también se cambia en **Mesas → Editar**. Las mesas que ya existían cuando se instaló esta versión tienen el número de su id.
