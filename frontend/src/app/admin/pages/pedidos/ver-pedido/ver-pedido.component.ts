import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { switchMap } from 'rxjs';
import { ActivatedRoute } from '@angular/router';
import { UsuarioService } from "../../usuarios/services/usuario";
import { MesaService } from "../../mesas/services/mesa";
import { Pedido } from '../interface/pedido';
import { PedidoService } from '../services/pedido';
import {
  TipoPedido, claseEstado, claseEstadoPago, nombreEstado, nombreEstadoPago, tipoDePedido
} from 'src/app/shared/estados';

@Component({
    selector: 'app-ver-pedido',
    templateUrl: './ver-pedido.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class VerPedidoComponent implements OnInit {
  users: any[] = [];
  mesas: any[] = [];
  pedido!: Pedido;

  readonly nombreEstado = nombreEstado;
  readonly nombreEstadoPago = nombreEstadoPago;
  readonly claseEstado = claseEstado;
  readonly claseEstadoPago = claseEstadoPago;
  readonly tipoDePedido = tipoDePedido;
  readonly ICONO_TIPO: Record<TipoPedido, string> = {
    MESA: 'bi-card-list',
    RECOGER: 'bi-bag-fill',
    DOMICILIO: 'bi-scooter'
  };

  constructor(
    private readonly pedidoService: PedidoService,
    private readonly usuarioService: UsuarioService,
    private readonly mesaService: MesaService,
    private readonly activatedRoute: ActivatedRoute,
  ) { }

  ngOnInit(): void {
    this.usuarioService.get().subscribe(data => this.users = data);
    this.mesaService.get().subscribe(data => this.mesas = data);
    
    this.cargarPedido();
  }
  
  cargarPedido() {
    this.activatedRoute.params
      .pipe(
        switchMap(({ id }) => {
          return this.pedidoService.getId(id);
        }),
      )
      .subscribe({
        next: pedido => this.pedido = pedido,
        error: error => {
          console.error('Error al cargar el pedido:', error);
        }
      });
  }   

  getUserName(id_user: number | null | undefined): string {
    // Pedido hecho sin iniciar sesión
    if (id_user === null || id_user === undefined) return 'Sin cuenta';
    const user = this.users.find(u => u.id === id_user);
    return user ? (user.nombre || user.username) : id_user.toString();
  }
  
  getMesaCodigo(id_mesa: number | null | undefined): string {
    if (id_mesa === null || id_mesa === undefined) return 'Sin Mesa';
    const mesa = this.mesas.find(m => m.id === id_mesa);
    return mesa ? mesa.codigoqr : `Mesa #${id_mesa}`;
  }
}