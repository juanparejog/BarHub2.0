import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AjustesLocal, AjustesService } from '../../../services/ajustes.service';
import { DialogService } from '../../../main/services/shared/services/dialog.service';

/** Patrones iguales a los del servidor, para avisar antes de enviar. El servidor vuelve a comprobarlo todo. */
const COLOR = /^#[0-9a-fA-F]{6}$/;
const TELEFONO = /^\+?[0-9 ]{9,19}$/;
const HTTPS = /^https:\/\/\S+$/;

/** Los ajustes tal como los guarda el formulario: sin null (los campos vacíos son cadenas vacías). */
type ValoresFormulario = { [K in keyof AjustesLocal]: NonNullable<AjustesLocal[K]> };

/**
 * Ajustes del local: lo que el bar contesta en el formulario de alta (datos, textos en los tres
 * idiomas, redes, funciones, colores y aviso legal). Solo administradores.
 */
@Component({
  selector: 'app-ajustes-local',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './ajustes-local.component.html',
  styleUrls: ['./ajustes-local.component.css'],
  changeDetection: ChangeDetectionStrategy.Eager
})
export class AjustesLocalComponent implements OnInit {
  private readonly ajustesService = inject(AjustesService);
  private readonly dialogService = inject(DialogService);
  private readonly fb = inject(FormBuilder);

  readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(80)]],
    presentacionEs: ['', [Validators.required, Validators.maxLength(400)]],
    presentacionPt: ['', Validators.maxLength(400)],
    presentacionEn: ['', Validators.maxLength(400)],
    horarioEs: ['', [Validators.required, Validators.maxLength(120)]],
    horarioPt: ['', Validators.maxLength(120)],
    horarioEn: ['', Validators.maxLength(120)],
    direccion: ['', [Validators.required, Validators.maxLength(160)]],
    enlaceMaps: ['', [Validators.maxLength(300), Validators.pattern(HTTPS)]],
    telefono: ['', Validators.pattern(TELEFONO)],
    correo: ['', [Validators.email, Validators.maxLength(120)]],
    instagram: ['', [Validators.maxLength(300), Validators.pattern(HTTPS)]],
    facebook: ['', [Validators.maxLength(300), Validators.pattern(HTTPS)]],
    tiktok: ['', [Validators.maxLength(300), Validators.pattern(HTTPS)]],
    x: ['', [Validators.maxLength(300), Validators.pattern(HTTPS)]],
    carrusel: [true],
    pedidoEnMesa: [true],
    pedidoRecoger: [true],
    pedidoDomicilio: [true],
    pagoEfectivo: [true],
    cajaActiva: [true],
    pantallaCocina: [true],
    cuentasCliente: [true],
    colorPrincipal: ['', Validators.pattern(COLOR)],
    colorAcento: ['', Validators.pattern(COLOR)],
    titular: ['', Validators.maxLength(120)],
    nif: ['', Validators.maxLength(12)]
  });

  cargando = true;
  guardando = false;
  /** Lo que el servidor no ha aceptado, una frase por problema. */
  errores: string[] = [];
  errorCarga = '';

  ngOnInit(): void {
    this.ajustesService.leer().subscribe({
      next: ajustes => {
        this.formulario.reset(this.aFormulario(ajustes));
        this.cargando = false;
      },
      error: () => {
        this.errorCarga = 'No se pudieron cargar los ajustes. Recarga la página para intentarlo de nuevo.';
        this.cargando = false;
      }
    });
  }

  /** true si no hay ninguna forma de pedir marcada. */
  get sinFormaDePedir(): boolean {
    const v = this.formulario.getRawValue();
    return !v.pedidoEnMesa && !v.pedidoRecoger && !v.pedidoDomicilio;
  }

  invalido(campo: keyof AjustesLocal): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || control.dirty);
  }

  guardar(): void {
    this.errores = [];
    if (this.formulario.invalid || this.sinFormaDePedir) {
      this.formulario.markAllAsTouched();
      this.errores = ['Revisa los campos marcados en rojo y que haya al menos una forma de pedir.'];
      return;
    }
    this.guardando = true;
    this.ajustesService.guardar(this.deFormulario()).subscribe({
      next: guardados => {
        this.formulario.reset(this.aFormulario(guardados));
        this.guardando = false;
        this.dialogService.mostrarToast('Ajustes del local guardados.');
      },
      error: (error: HttpErrorResponse) => {
        this.guardando = false;
        const errores = error.status === 400 ? error.error?.errores : null;
        this.errores = Array.isArray(errores) && errores.length
          ? errores
          : ['No se pudieron guardar los ajustes. Inténtalo de nuevo.'];
      }
    });
  }

  /** Los null del servidor pasan a cadenas vacías en el formulario. */
  private aFormulario(a: AjustesLocal): ValoresFormulario {
    return Object.fromEntries(Object.entries(a).map(([clave, valor]): [string, unknown] => [clave, valor ?? ''])) as ValoresFormulario;
  }

  /** Las cadenas vacías vuelven como null (el servidor las trata igual, pero así queda claro). */
  private deFormulario(): AjustesLocal {
    const valores = Object.entries(this.formulario.getRawValue())
      .map(([clave, valor]): [string, unknown] => [clave, typeof valor === 'string' && valor.trim() === '' ? null : valor]);
    return Object.fromEntries(valores) as unknown as AjustesLocal;
  }
}
