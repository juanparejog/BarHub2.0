import { Pedido } from '../../pedidos/interface/pedido';
import { Producto } from '../../productos/interface/producto';

export interface DetallesPedido {
    id?: number;
    id_pedido: number;
    id_producto: number;   
    cantidad: number;
    precio_unitario: number;
    /** Ingredientes que el cliente pidió quitar (en español) y su nota. */
    sin?: string[];
    nota?: string | null;
    created_at?: string;
    updated_at?: string;

    pedido?: Pedido;
    producto?: Producto;
}