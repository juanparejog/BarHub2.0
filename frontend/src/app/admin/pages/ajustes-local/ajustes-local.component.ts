import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { AjustesLocal, AjustesService, HuecoImagen, contraste, rutaImagen } from '../../../services/ajustes.service';
import { DialogService } from '../../../main/services/shared/services/dialog.service';

/** Patrones iguales a los del servidor, para avisar antes de enviar. El servidor vuelve a comprobarlo todo. */
const COLOR = /^#[0-9a-fA-F]{6}$/;
const TELEFONO = /^\+?[0-9 ]{9,19}$/;
const HTTPS = /^https:\/\/\S+$/;
/** Importe en euros con coma o punto y hasta dos decimales: 10, 10,5 o 10.50. */
const IMPORTE = /^\d{1,3}(?:[.,]\d{1,2})?$/;
const MINIMO_DOMICILIO_MAXIMO = 500;

/** El pedido mínimo escrito en el formulario, como número; vacío o 0 es no tener mínimo (null). */
export function leerImporte(texto: string): number | null {
  const valor = texto.trim();
  if (!valor) {
    return null;
  }
  const numero = Number(valor.replace(',', '.'));
  return numero > 0 ? numero : null;
}

/** Vacío, o un importe de 0 a 500 € con dos decimales como mucho (igual que el servidor). */
function minimoValido(control: AbstractControl<string>): ValidationErrors | null {
  const valor = control.value.trim();
  if (!valor) {
    return null;
  }
  return IMPORTE.test(valor) && Number(valor.replace(',', '.')) <= MINIMO_DOMICILIO_MAXIMO ? null : { importe: true };
}

/** Huecos de imagen del local, con su campo en los ajustes y la imagen de demostración que sustituyen. */
const HUECOS: ReadonlyArray<{ hueco: HuecoImagen; campo: keyof AjustesLocal; titulo: string; demo: string }> = [
  { hueco: 'logo', campo: 'logo', titulo: 'Logo', demo: 'assets/images/logo.png' },
  { hueco: 'carrusel1', campo: 'fotoCarrusel1', titulo: 'Carrusel, foto 1', demo: 'assets/images/tapas.jpg' },
  { hueco: 'carrusel2', campo: 'fotoCarrusel2', titulo: 'Carrusel, foto 2', demo: 'assets/images/barra.jpg' },
  { hueco: 'carrusel3', campo: 'fotoCarrusel3', titulo: 'Carrusel, foto 3', demo: 'assets/images/terraza.jpg' },
  { hueco: 'interior', campo: 'fotoInterior', titulo: 'Foto del local', demo: 'assets/images/laAvenida.jpg' }
];
const TAMANO_MAXIMO = 5 * 1024 * 1024;

/**
 * Los ajustes tal como los guarda el formulario: sin null (los campos vacíos son cadenas vacías). El
 * pedido mínimo va como texto, para escribirlo con coma.
 */
type ValoresFormulario = {
  [K in keyof AjustesLocal]-?: K extends 'domicilioMinimo' ? string : NonNullable<AjustesLocal[K]>
};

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
  private readonly destroyRef = inject(DestroyRef);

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
    domicilioMinimo: ['', minimoValido],
    domicilioExigeComida: [false],
    cancelacionClienteMinutos: [2, [Validators.required, Validators.min(0), Validators.max(10)]],
    cuentaPorComensal: [true],
    stockProductos: [false],
    ingredientesProveedores: [false],
    pagoEfectivo: [true],
    cajaActiva: [true],
    pantallaCocina: [true],
    cuentasCliente: [true],
    colorPrincipal: ['', Validators.pattern(COLOR)],
    colorAcento: ['', Validators.pattern(COLOR)],
    titular: ['', Validators.maxLength(120)],
    nif: ['', Validators.maxLength(12)]
  });

  readonly huecos = HUECOS;
  /** Ajustes leídos del servidor, para las imágenes (el formulario no las lleva). */
  ajustesActuales: AjustesLocal | null = null;
  /** Hueco que se está subiendo o quitando, y el error de la última subida. */
  imagenEnCurso: HuecoImagen | null = null;
  errorImagen = '';

  cargando = true;
  guardando = false;
  /** Lo que el servidor no ha aceptado, una frase por problema. */
  errores: string[] = [];
  errorCarga = '';

  ngOnInit(): void {
    // La cuenta por comensal necesita los pedidos en mesa, y los ingredientes, el stock: sin ellos,
    // apagadas y sin poder encenderlas
    this.formulario.controls.pedidoEnMesa.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.aplicarDependencias());
    this.formulario.controls.stockProductos.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.aplicarDependencias());
    this.ajustesService.leer().subscribe({
      next: ajustes => {
        this.ajustesActuales = ajustes;
        this.formulario.reset(this.aFormulario(ajustes));
        this.aplicarDependencias();
        this.cargando = false;
      },
      error: () => {
        this.errorCarga = 'No se pudieron cargar los ajustes. Recarga la página para intentarlo de nuevo.';
        this.cargando = false;
      }
    });
  }

  /** La imagen que se ve ahora en ese hueco: la del local o la de demostración. */
  imagen(campo: keyof AjustesLocal, demo: string): string {
    const nombre = this.ajustesActuales?.[campo];
    return typeof nombre === 'string' && nombre ? rutaImagen(nombre) : demo;
  }

  tieneImagen(campo: keyof AjustesLocal): boolean {
    return !!this.ajustesActuales?.[campo];
  }

  subirImagen(hueco: HuecoImagen, evento: Event): void {
    const entrada = evento.target as HTMLInputElement;
    const fichero = entrada.files?.[0];
    entrada.value = '';
    if (!fichero) {
      return;
    }
    this.errorImagen = '';
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(fichero.type) || fichero.size > TAMANO_MAXIMO) {
      this.errorImagen = 'La imagen tiene que ser jpg, png o webp, de hasta 5 MB.';
      return;
    }
    this.imagenEnCurso = hueco;
    this.ajustesService.subirImagen(hueco, fichero).subscribe({
      next: ajustes => this.imagenCambiada(ajustes, 'Imagen guardada.'),
      error: (error: HttpErrorResponse) => this.imagenFallida(error)
    });
  }

  quitarImagen(hueco: HuecoImagen): void {
    this.errorImagen = '';
    this.imagenEnCurso = hueco;
    this.ajustesService.quitarImagen(hueco).subscribe({
      next: ajustes => this.imagenCambiada(ajustes, 'Imagen quitada: se ve la de demostración.'),
      error: (error: HttpErrorResponse) => this.imagenFallida(error)
    });
  }

  private imagenCambiada(ajustes: AjustesLocal, mensaje: string): void {
    this.ajustesActuales = ajustes;
    this.imagenEnCurso = null;
    this.dialogService.mostrarToast(mensaje);
  }

  private imagenFallida(error: HttpErrorResponse): void {
    this.imagenEnCurso = null;
    this.errorImagen = error.status === 400 && error.error?.message
      ? error.error.message
      : 'No se pudo guardar la imagen. Inténtalo de nuevo.';
  }

  /** El color escrito si es un #rrggbb válido; si no, null. */
  colorValido(campo: 'colorPrincipal' | 'colorAcento'): string | null {
    const valor = this.formulario.controls[campo].value.trim();
    return COLOR.test(valor) ? valor : null;
  }

  /**
   * Avisos (no impiden guardar) si los colores elegidos se van a leer mal: el principal lleva texto
   * blanco encima y el de acento se usa sobre el principal.
   */
  get avisosColor(): string[] {
    const principal = this.colorValido('colorPrincipal');
    const acento = this.colorValido('colorAcento');
    const avisos: string[] = [];
    if (principal) {
      const valor = contraste(principal, '#ffffff');
      if (valor < 4.5) {
        avisos.push(`Con este color principal, el texto blanco de botones y cabeceras se lee mal `
          + `(contraste ${valor.toFixed(1).replace('.', ',')}:1; el mínimo es 4,5:1). Elige un tono más oscuro.`);
      }
    }
    if (acento) {
      const valor = contraste(acento, principal ?? '#0a2342');
      if (valor < 3) {
        avisos.push(`El color de acento apenas se distingue del principal `
          + `(contraste ${valor.toFixed(1).replace('.', ',')}:1). Elige uno más claro.`);
      }
    }
    return avisos;
  }

  /** Las funciones que necesitan otra (como en el servidor): sin lo que necesitan, apagadas y bloqueadas. */
  aplicarDependencias(): void {
    this.depende(this.formulario.controls.cuentaPorComensal, this.formulario.controls.pedidoEnMesa.value);
    this.depende(this.formulario.controls.ingredientesProveedores, this.formulario.controls.stockProductos.value);
  }

  /** Con lo que necesita encendido, se puede cambiar; sin ello, apagada y bloqueada. */
  private depende(funcion: AbstractControl<boolean | null>, requisito: boolean | null): void {
    if (requisito) {
      funcion.enable({ emitEvent: false });
    } else {
      funcion.setValue(false, { emitEvent: false });
      funcion.disable({ emitEvent: false });
    }
  }

  /** true si no hay ninguna forma de pedir marcada. */
  get sinFormaDePedir(): boolean {
    const v = this.formulario.getRawValue();
    return !v.pedidoEnMesa && !v.pedidoRecoger && !v.pedidoDomicilio;
  }

  invalido(campo: keyof AjustesLocalComponent['formulario']['controls']): boolean {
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
        this.ajustesActuales = guardados;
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

  /** Los null del servidor pasan a cadenas vacías en el formulario, y el pedido mínimo a texto con coma (10,00). */
  private aFormulario(a: AjustesLocal): ValoresFormulario {
    const valores = Object.fromEntries(Object.entries(a).map(([clave, valor]): [string, unknown] => [clave, valor ?? '']));
    valores['domicilioMinimo'] = a.domicilioMinimo == null ? '' : a.domicilioMinimo.toFixed(2).replace('.', ',');
    valores['domicilioExigeComida'] = !!a.domicilioExigeComida;
    valores['cancelacionClienteMinutos'] = a.cancelacionClienteMinutos ?? 2;
    valores['cuentaPorComensal'] = a.cuentaPorComensal !== false;
    valores['stockProductos'] = a.stockProductos === true;
    valores['ingredientesProveedores'] = a.ingredientesProveedores === true;
    return valores as ValoresFormulario;
  }

  /** Las cadenas vacías vuelven como null (el servidor las trata igual, pero así queda claro). */
  private deFormulario(): AjustesLocal {
    const valores = Object.entries(this.formulario.getRawValue())
      .map(([clave, valor]): [string, unknown] => [clave, typeof valor === 'string' && valor.trim() === '' ? null : valor]);
    const ajustes = Object.fromEntries(valores) as unknown as AjustesLocal;
    ajustes.domicilioMinimo = leerImporte(this.formulario.controls.domicilioMinimo.value);
    return ajustes;
  }
}
