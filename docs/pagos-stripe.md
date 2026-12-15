# Pagos con tarjeta (Stripe)

Cómo se cobra con tarjeta en BarHub, qué hace falta para pasar del modo de pruebas a cobrar de verdad y qué hacer con las devoluciones y los contracargos. La referencia de la API está en [backend](backend.md#310-pago-con-tarjeta--pagos).

## 1. Cómo funciona

1. El navegador pide un **intento de pago** (`POST /api/pagos/intento`) con los productos. El servidor calcula el importe con los precios de la carta, comprueba las reglas del local (pausa, horario, mínimo, zona de reparto, stock) y crea el intento en Stripe. El cliente tiene que haber marcado que acepta las [condiciones de venta](#4-condiciones-de-venta).
2. El cliente escribe la tarjeta en el formulario de Stripe (un iframe: la tarjeta nunca pasa por BarHub) y Stripe la cobra, con la autenticación del banco (3-D Secure) cuando toca.
3. El navegador crea el pedido con el id del pago. El servidor lo comprueba en Stripe (cobrado, del mismo cliente, por el mismo importe y para los mismos productos) antes de darlo por pagado.
4. Stripe avisa al servidor de cada cobro, devolución y contracargo con un **aviso firmado** (webhook, `POST /api/pagos/webhook`).

**Cada bar tiene su propia cuenta de Stripe**, a su nombre y con su cuenta bancaria. El dinero va directamente del cliente al bar: BarHub no lo toca ni cobra comisión por él. Con [varios bares en el servidor](../infra/bares/README.md), cada bar lleva sus claves en su `.env`.

## 2. Lo que protege el cobro

| Riesgo | Qué hace BarHub |
| :--- | :--- |
| El cliente cierra la página después de pagar y antes de que se cree el pedido | El aviso `payment_intent.succeeded` anota el pago. Si a los 20 minutos (`APP_PAGOS_SIN_PEDIDO_MINUTOS`) sigue sin pedido, **se devuelve solo** y ese pago ya no vale para crear un pedido. El log lo dice (`Pago con tarjeta pi_... sin pedido: devuelto al cliente`) |
| Alguien usa la carta para probar tarjetas robadas | Como mucho 10 intentos de pago por IP y por cuenta cada 10 minutos (`APP_PAGOS_INTENTOS_MAXIMO`); después, `429`. Stripe Radar también bloquea los cobros sospechosos |
| Un aviso falso o repetido | Solo se acepta con la firma HMAC del secreto del local (`STRIPE_WEBHOOK_SECRET`) y si tiene menos de 5 minutos. Todo lo que hace un aviso se puede repetir sin cambiar el resultado |
| Una devolución hecha a mano desde el panel de Stripe | El aviso `charge.refunded` pasa el pedido a pago devuelto, y la caja deja de contarlo. Si se devuelve solo una parte, el pedido sigue como pagado y queda en el log |
| Un contracargo (el cliente reclama al banco) | El aviso `charge.dispute.created` deja un error en el log con el pago y el pedido, y la alerta `ProblemaConUnPago` del SOC avisa (también si una devolución no sale). El SOC solo vigila el bar principal: en los demás, Stripe avisa por correo al dueño de la cuenta y el log se ve con `bar.sh NOMBRE logs backend`. Hay que responder desde el panel de Stripe con el ticket y la comanda antes de la fecha que marca Stripe |
| Devolver dos veces el mismo pago | Cada devolución lleva una clave de idempotencia (`barhub-devolucion-pi_...`): si se repite, Stripe no devuelve otra vez |

## 3. Pasar a cobrar de verdad

Se hace por bar, con el dueño del bar delante, porque la cuenta de Stripe es suya.

1. **Cuenta de Stripe del bar.** El dueño la crea en stripe.com con sus datos (autónomo o sociedad, NIF, cuenta bancaria) y la activa. Stripe le pide verificar su identidad.
2. **Probar en modo de pruebas.** En el `.env` del bar pon las claves de pruebas (`sk_test_...` y `pk_test_...`), crea el webhook de pruebas (paso 4, con el panel en modo de pruebas) y haz un pedido con la tarjeta `4242 4242 4242 4242`. Prueba también la tarjeta `4000 0025 0000 3155`, que pide 3-D Secure.
3. **Claves reales.** En el panel, con el modo de pruebas quitado: Desarrolladores → Claves de API. Copia la publicable (`pk_live_...`) y la secreta (`sk_live_...`) a `STRIPE_PUBLISHABLE_KEY` y `STRIPE_SECRET_KEY`. Mejor una clave restringida (`rk_live_...`) con permiso de escritura solo en *PaymentIntents* y *Refunds*.
4. **Webhook.** Desarrolladores → Webhooks → Añadir destino: la URL es `https://dominio-del-bar/api/pagos/webhook` y los eventos, `payment_intent.succeeded`, `charge.refunded` y `charge.dispute.created`. Copia el secreto de firma (`whsec_...`) a `STRIPE_WEBHOOK_SECRET`. Cada modo (pruebas y real) tiene su propio webhook y su propio secreto.
5. **Quitar el candado de pruebas.** `APP_PAGOS_SOLO_PRUEBAS=false` en el `.env`.
6. **Arrancar.** `infra/bares/bar.sh NOMBRE up -d` (o `docker compose up -d` en el principal). El log del backend tiene que decir `Pago con tarjeta activado con Stripe (modo real, con avisos firmados)`. Si dice `desactivado`, el motivo viene detrás (por ejemplo, que falta el secreto del webhook: en el modo real es obligatorio).
7. **Primer cobro real.** Un pedido de 1 € con tu tarjeta, devuélvelo cancelándolo desde las comandas y comprueba en el panel de Stripe que se ha devuelto. En Desarrolladores → Webhooks, los avisos tienen que salir entregados (`200`).

Para volver a las pruebas basta con poner las claves de pruebas: el aviso amarillo de la tarjeta de prueba vuelve a salir solo.

## 4. Condiciones de venta

La página `/condiciones-venta` (enlazada en el pie de todas las páginas) se rellena con los ajustes del local: quién vende (el titular y el NIF de los ajustes, no BarHub), precios con IVA, formas de pago, cancelación (con los minutos que da el local), devoluciones, por qué no hay derecho de desistimiento en comida preparada y cómo reclamar. Está en los tres idiomas.

Para pagar con tarjeta, el cliente marca «He leído y acepto las condiciones de venta»; sin eso el servidor no crea el intento (`400`), y la versión aceptada queda en los metadatos del pago en Stripe (`barhub_condiciones`). Con las demás formas de pago, la pantalla dice que al hacer el pedido se aceptan.

Antes del primer bar de verdad, conviene que un abogado revise el texto, y el bar tiene que rellenar en los ajustes su titular, su NIF, su dirección y un correo o un teléfono.

## 5. Variables

| Variable | Para qué |
| :--- | :--- |
| `STRIPE_SECRET_KEY`, `STRIPE_PUBLISHABLE_KEY` | Claves de la cuenta del bar. Sin ellas, solo efectivo. Una de pruebas y otra real juntas no valen |
| `STRIPE_WEBHOOK_SECRET` | Secreto de firma del webhook (`whsec_...`). Sin él no se aceptan avisos; en el modo real, la tarjeta queda desactivada |
| `APP_PAGOS_SOLO_PRUEBAS` | `true` de serie: con claves reales, la tarjeta queda desactivada. `false` para cobrar de verdad |
| `APP_PAGOS_SIN_PEDIDO_MINUTOS` | Minutos que se espera al pedido de un pago cobrado antes de devolverlo (20 de serie, 5 como poco) |
| `APP_PAGOS_INTENTOS_MAXIMO` | Intentos de pago por IP y por cuenta cada 10 minutos (10 de serie) |

## 6. Probar los avisos en local

Con la [CLI de Stripe](https://docs.stripe.com/stripe-cli), los avisos de la cuenta de pruebas llegan a la web local:

```bash
stripe listen --forward-to http://localhost/api/pagos/webhook
# Escribe "Ready! Your webhook signing secret is whsec_...": ese valor va a STRIPE_WEBHOOK_SECRET
stripe trigger payment_intent.succeeded
```

El aviso de un pago creado con `stripe trigger` no tiene pedido: a los 20 minutos el log dice que se ha devuelto.
