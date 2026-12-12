import { EstadoPago, EstadoPedido, TipoPedido } from '../../shared/estados';

/** Pedido tal y como lo deja PedidoService (public/services/pedido.ts) al leer el JSON del servidor. */
export interface Pedido {
  id: number;
  userId?: number;
  mesaId?: number;
  tipoPedido: TipoPedido;
  direccionEnvio?: string;
  telefonoContacto?: string;
  fecha: Date | string;
  estado: EstadoPedido;
  precioTotal: number;
  metodoPago?: string;
  estadoPago?: EstadoPago;
  /** Token del enlace de seguimiento: solo llega a quien hizo el pedido. */
  token_seguimiento?: string | null;
  /** Hasta cuándo puede cancelarlo el cliente; null si ya no puede. */
  cancelable_hasta?: string | null;
  motivo_cancelacion?: string | null;
  /** Hora a la que debería estar listo o llegar (hora de Madrid); null si el local no da estimación. */
  hora_estimada?: string | null;
  createdAt?: string;
  updatedAt?: string;
  detalles?: any[];
}
