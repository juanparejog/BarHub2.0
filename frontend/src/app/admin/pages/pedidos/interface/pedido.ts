import { Usuario } from '../../usuarios/interface/usuario';
import { Mesa } from '../../mesas/interface/mesa';
import { DetallesPedido } from '../../detalles_pedidos/interface/detalle';
import { EstadoPago, EstadoPedido, MotivoCancelacion, TipoPedido } from '../../../../shared/estados';

/** Pedido tal y como llega del servidor (PedidoDto), más el usuario y la mesa que añade el panel. */
export interface Pedido {
  id?: number;
  id_user?: number | null;
  id_mesa?: number | null;
  estado: EstadoPedido;
  estado_pago?: EstadoPago;
  fecha: string;

  total?: number;
  precio_total?: number;
  precioTotal?: number;

  tipo_pedido?: TipoPedido;
  direccion_envio?: string;
  telefono_contacto?: string;
  metodo_pago?: string;

  /** Si está cancelado: motivo, nota y cuándo. */
  motivo_cancelacion?: MotivoCancelacion | null;
  nota_cancelacion?: string | null;
  cancelado_en?: string | null;

  created_at?: string;
  updated_at?: string;
  usuario?: Usuario;
  mesa?: Mesa;
  detalles?: DetallesPedido[];
}
