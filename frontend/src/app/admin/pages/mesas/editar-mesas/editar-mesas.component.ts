import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, FormGroup } from "@angular/forms";
import { ActivatedRoute, Router } from "@angular/router";
import { switchMap } from "rxjs";
import { MesaService } from "../services/mesa";
import { Mesa } from "../interface/mesa";
import { ESTADOS_MESA_A_MANO, nombreEstado } from 'src/app/shared/estados';

@Component({
    selector: 'app-editar-mesa',
    templateUrl: './editar-mesa.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class EditarMesaComponent implements OnInit {

  /** Ocupada no se elige: la pone la cuenta de la mesa. */
  readonly estados = ESTADOS_MESA_A_MANO;
  readonly nombreEstado = nombreEstado;

  formulario: FormGroup = this.fb.group({
    id: [-1],
    codigoqr: [],
    estado: ['DISPONIBLE']
  });
  editar: boolean = false;

  constructor(
    private readonly activatedRoute: ActivatedRoute,
    private readonly fb: FormBuilder,
    private readonly router: Router,
    private readonly mesaService: MesaService,
  ) { }

  ngOnInit(): void {
    if (this.router.url.includes('editar')) {
      this.cargarMesa();
      this.editar = true;
    }
  }

  guardar() {
    if (this.formulario.get('id')?.value > 0) {
      this.editarMesa();
    } else {
      this.crearMesa();
    }
  }

  cargarMesa() {
    this.activatedRoute.params
      .pipe(
        switchMap(({ id }) => this.mesaService.getId(id)),
      )
      .subscribe({
        next: (mesa: Mesa) => {
          // Una mesa ocupada (con la cuenta abierta) se guarda como disponible: la ocupa su cuenta
          this.formulario.reset({ ...mesa, estado: mesa.estado === 'RESERVADA' ? 'RESERVADA' : 'DISPONIBLE' });
        },
        error: () => {
          void this.router.navigate(['/admin/gestionar-mesa']);
        }
      });
  }

  crearMesa() {
  
    const nuevaMesa: Mesa = {
      codigoqr: this.formulario.value.codigoqr,
      estado: this.formulario.value.estado
    };

    this.mesaService.post(nuevaMesa).subscribe({
      next: () => {
        void this.router.navigate(['/admin/gestionar-mesas']);
      },
      error: error => {
        console.error('Error al crear la mesa:', error);
      }
    });
  }

  editarMesa() {
    const datosMesa = this.formulario.getRawValue();
  
    this.mesaService.put(datosMesa).subscribe({
      next: () => {
        void this.router.navigate(['/admin/gestionar-mesas']);
      },
      error: (err) => {
        console.error('Error en la petición PUT:', err);
      }
    });
  }  
}