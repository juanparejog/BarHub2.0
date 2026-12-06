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
  createdAt?: string;
  updatedAt?: string;
  detalles?: any[];
}
