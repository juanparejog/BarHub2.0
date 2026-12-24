<p align="center">
  <img src="img/logo.png" alt="BarHub 2.0" width="180">
</p>

<h1 align="center">BarHub 2.0 · Documentación</h1>

<p align="center">
  Mapa de la documentación del proyecto: qué documento cubre cada tema y dónde está.<br>
  La presentación general, la arquitectura y el arranque rápido están en el <a href="../README.md">README del repositorio</a>.
</p>

---

## Mapa de la documentación

### Uso de la aplicación

| Documento | Contenido |
| :--- | :--- |
| [Primeros pasos](primeros-pasos.md) | Instalación en local con Docker, datos de demostración, primer acceso de cada rol, prueba del QR en local y recuperación de la verificación en dos pasos |
| [Guía del cliente](producto/cliente.md) | Portada, carta (alérgenos, ingredientes, agotados), pedido en mesa por QR, para recoger o a domicilio, pago, seguimiento y cancelación, perfil, tema e idioma |
| [Guía del empleado](producto/empleado.md) | Acceso con verificación en dos pasos y turno, sala en lista o en plano, cuentas de las mesas, cobros en efectivo, comandas y pausa de pedidos, caja, stock, ingredientes y proveedores |
| [Guía del administrador](producto/admin.md) | Panel y tablas de gestión, ajustes y funciones del local, horario y tiempos de pedidos, plano del local, métricas, registro de jornada, auditoría y acciones protegidas |

### Desarrollo

| Documento | Contenido |
| :--- | :--- |
| [Backend](backend.md) | Stack, arquitectura en capas, referencia de la API REST con permisos, roles, ciclo de vida de los pedidos, avisos en tiempo real y calidad del código |
| [Frontend](frontend.md) | Configuración, rutas y guardas, pantallas por área, componentes compartidos, tiempo real en el navegador, estilos, accesibilidad e idiomas |
| [Base de datos](base-de-datos.md) | Diagrama de relaciones, tablas con sus campos, enumerados y decisiones de diseño |
| [Pruebas E2E](../e2e/README.md) | Tests de Playwright: qué cubre cada especificación, ejecución en local y en CI, y comparación visual |
| [`backend/`](../backend/README.md), [`frontend/`](../frontend/README.md) | Comandos de cada proyecto para desarrollar fuera de Docker |

### Despliegue y operación

| Documento | Contenido |
| :--- | :--- |
| [Infraestructura y despliegue](infraestructura.md) | Contenedores, variables de entorno, Caddy y HTTPS, acceso SSH, CI/CD y monitorización |
| [Varios bares en el mismo servidor](../infra/bares/README.md) | Una copia de BarHub por bar detrás de un Caddy común: alta, lista, actualizar, baja y copias de cada bar |
| [Correo](correo.md) | Cómo poner un SMTP de verdad (dominio propio, SPF, DKIM y DMARC) y probarlo desde los ajustes |
| [Facturas VERI\*FACTU](facturas-verifactu.md) | Cuándo se hace cada factura, qué lleva, la cadena de huellas, el envío a la AEAT y la [declaración responsable](declaracion-responsable.md) |
| [Pagos con tarjeta](pagos-stripe.md) | Cómo se cobra con Stripe, qué protege el cobro, pasar a cobrar de verdad con las claves de cada bar y condiciones de venta |
| [Copias de seguridad](../infra/copias/README.md) | Copia de la base de datos y de las imágenes, comprobación, restauración y temporizador de systemd |
| [Bastionado del servidor](../seguridad/hardening/README.md) | Script de endurecimiento de Linux: SSH, contraseñas, servicios, `auditd`, `aide` y cortafuegos |
| [`infra/`](../infra/README.md) | Contenido de la carpeta de infraestructura |

### Seguridad y calidad

| Documento | Contenido |
| :--- | :--- |
| [Seguridad](seguridad.md) | Prácticas aplicadas, autenticación y sesiones, modelo de amenazas, pruebas dinámicas y limitaciones conocidas |
| [SOC: detección y alertas](../seguridad/soc/README.md) | Recogida de logs, reglas de alerta, avisos, puesta en marcha y respuesta a cada alerta |
| [Auditorías](auditorias.md) | Resultados de Snyk, SonarQube y SonarCloud, Trivy y Dependabot, con su evolución |
| [Evidencias](evidencias/) | Resultados guardados de las pruebas de seguridad y de las pasadas finales |
| [`SECURITY.md`](../SECURITY.md) | Política de divulgación de vulnerabilidades |

### Estado del proyecto

| Documento | Contenido |
| :--- | :--- |
| [Hoja de ruta](hoja-de-ruta.md) | Lo incluido en cada versión y lo que falta antes de vender |
| [CHANGELOG](../CHANGELOG.md) | Registro de cambios por versión |
| [`LICENSE.md`](../LICENSE.md), [`NOTICE.md`](../NOTICE.md) | Licencia y aviso legal |

Las imágenes (logo, modelo entidad-relación y capturas de las guías y de las auditorías) están en [`img/`](img/).

---

## Visión general

```mermaid
flowchart LR
    subgraph Usuarios
        C[Cliente]
        E[Empleado]
        A[Admin]
    end

    subgraph Frontend
        F[Angular 22<br/>servido por Caddy]
    end

    subgraph Backend
        API[Spring Boot 4.2<br/>API REST + JWT]
    end

    DB[(MariaDB)]
    ST[Stripe]
    MAIL[Correo<br/>SMTP]

    C & E & A --> F
    F -- "HTTP/REST" --> API
    API -. "avisos en tiempo real (SSE)" .-> F
    API --> DB
    API --> ST
    API --> MAIL
```

## Roles y qué puede hacer cada uno

| Capacidad | Cliente | Empleado | Admin |
| :--- | :---: | :---: | :---: |
| Ver la carta y hacer pedidos (también sin cuenta) | Sí | Sí | Sí |
| Pagar con tarjeta (Stripe, con condiciones de venta) | Sí | Sí | Sí |
| Seguir sus pedidos y cancelarlos en los primeros minutos (también sin cuenta) | Sí | — | — |
| Perfil: datos, dirección, correo, contraseña, sesiones, verificación en dos pasos, descargar sus datos | Sí | Sí | Sí |
| Eliminar su cuenta | Sí | — | — |
| Sala (lista o plano), reservas y cuenta de cada mesa | — | Sí | Sí |
| Comandas, pausa de pedidos y cancelar pedidos con motivo | — | Sí | Sí |
| Registrar cobros en efectivo, abrir y cerrar caja | — | Sí | Sí |
| Stock, estado de los ingredientes y lista de la compra | — | Sí | Sí |
| Terminar su turno | — | Sí | Sí |
| Ajustes y funciones del local, plano del local | — | — | Sí |
| Productos, usuarios, pedidos y mesas; proveedores e ingredientes del catálogo | — | — | Sí |
| Métricas, registro de jornada y auditoría | — | — | Sí |

El personal (empleados y administrador) entra con verificación en dos pasos, salvo que el local la deje opcional. Lo que depende de una función del local (pantalla de cocina, caja, cuentas de cliente, stock, ingredientes y proveedores, mapa de mesas) solo aparece si el bar la tiene encendida.
