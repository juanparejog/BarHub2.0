import { Component, OnInit, ChangeDetectionStrategy } from '@angular/core';
import { FormArray, FormBuilder, FormGroup } from "@angular/forms";
import { ActivatedRoute, Router } from "@angular/router";
import { switchMap } from "rxjs";
import { ProductoService } from "../services/producto";
import { Ingrediente, Producto } from "../interface/producto";
import { ALERGENOS } from "../../../../shared/alergenos/alergenos";

@Component({
    selector: 'app-editar-productos',
    templateUrl: './editar-producto.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class EditarProductoComponent implements OnInit {

  formulario: FormGroup = this.fb.group({
    id: [-1],
    nombre: [''],
    descripcion: [''],
    // Traducciones para la carta en portugués e inglés (opcionales)
    nombrePt: [''],
    nombreEn: [''],
    descripcionPt: [''],
    descripcionEn: [''],
    precio: [''],
    tipoProducto: [''],
    imagen: [''],
    // Si el bar ya ha indicado los alérgenos. Sin marcar, la carta dice que se pregunte al personal
    alergenosDeclarados: [false],
    alergenos: this.fb.group(Object.fromEntries(ALERGENOS.map(a => [a.codigo, false]))),
    // Ingredientes en español; los quitables se pueden pedir "sin" desde la carta
    ingredientes: this.fb.array<FormGroup>([])
  });

  /** Lo mismo que acepta el servidor. */
  readonly maxIngredientes = 20;
  readonly maxNombreIngrediente = 40;

  readonly listaAlergenos = ALERGENOS;

  editar: boolean = false;
  isDragging: boolean = false;
  archivoSeleccionado: File | null = null;
  previewUrl: string | ArrayBuffer | null = null;
  nombreArchivoRenombrado: string = '';

  constructor(
    private readonly activatedRoute: ActivatedRoute,
    private readonly fb: FormBuilder,
    private readonly router: Router,
    private readonly productoService: ProductoService,
  ) { }

  get ingredientes(): FormArray<FormGroup> {
    return this.formulario.get('ingredientes') as FormArray<FormGroup>;
  }

  /** Una fila más; sin ingrediente, en blanco y quitable. */
  anadirIngrediente(ingrediente?: Ingrediente): void {
    if (this.ingredientes.length < this.maxIngredientes) {
      this.ingredientes.push(this.fb.group({
        nombre: [ingrediente?.nombre ?? ''], quitable: [ingrediente?.quitable ?? true]
      }));
    }
  }

  quitarIngrediente(indice: number): void {
    this.ingredientes.removeAt(indice);
  }

  ngOnInit(): void {
    if (this.router.url.includes('editar')) {
      this.cargarProducto();
      this.editar = true;
    }
  }

  // --- Eventos Drag & Drop ---
  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = false;
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging = false;

    if (event.dataTransfer?.files && event.dataTransfer.files.length > 0) {
      const file = event.dataTransfer.files[0];
      this.procesarArchivo(file);
    }
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.procesarArchivo(input.files[0]);
    }
  }

  private procesarArchivo(file: File): void {
    if (!file.type.startsWith('image/')) {
      alert('Por favor, selecciona un archivo de imagen válido.');
      return;
    }

    this.archivoSeleccionado = file;
    this.actualizarNombreArchivo();

    // Generar vista previa local
    const reader = new FileReader();
    reader.onload = () => this.previewUrl = reader.result;
    reader.readAsDataURL(file);
  }

  // Genera un archivo con el nombre del producto (ej: "gambas.jpg")
  private obtenerArchivoRenombrado(): File | null {
    if (!this.archivoSeleccionado) return null;

    const nombreForm = this.formulario.get('nombre')?.value || 'producto';
    
    // Normaliza el texto: minúsculas, elimina tildes y espacios
    const nombreLimpio = nombreForm
      .toLowerCase()
      .trim()
      .normalize("NFD").replace(/[\u0300-\u036f]/g, "")
      .replace(/[^a-z0-9]/g, "-")
      .replace(/-+/g, "-");

    const extension = this.archivoSeleccionado.name.split('.').pop() || 'jpg';
    this.nombreArchivoRenombrado = `${nombreLimpio}.${extension}`;

    return new File([this.archivoSeleccionado], this.nombreArchivoRenombrado, {
      type: this.archivoSeleccionado.type
    });
  }

  private actualizarNombreArchivo(): void {
    if (this.archivoSeleccionado) {
      this.obtenerArchivoRenombrado();
    }
  }

  guardar(): void {
    if (this.formulario.get('id')?.value > 0) {
      this.editarProducto();
    } else {
      this.crearProducto();
    }
  }

  cargarProducto(): void {
    this.activatedRoute.params
      .pipe(
        switchMap(({ id }) => this.productoService.getId(id)),
      )
      .subscribe({
        next: (producto: Producto) => {
          const marcados = new Set(producto.alergenos ?? []);
          this.ingredientes.clear();
          (producto.ingredientes ?? []).forEach(ingrediente => this.anadirIngrediente(ingrediente));
          this.formulario.reset({
            ...producto,
            alergenosDeclarados: producto.alergenos != null,
            alergenos: Object.fromEntries(ALERGENOS.map(a => [a.codigo, marcados.has(a.codigo)]))
          });
          if (producto.imagen) {
            this.previewUrl = `assets/images/productos/${producto.imagen}`;
            this.nombreArchivoRenombrado = producto.imagen;
          }
        },
        error: () => {
          void this.router.navigate(['/admin/gestionar-producto']);
        }
      });
  }

  crearProducto(): void {
    const archivoFinal = this.obtenerArchivoRenombrado();
    const nombreImagenFinal = archivoFinal ? archivoFinal.name : this.formulario.value.imagen;

    const nuevoProducto: Producto = {
      ...this.datosDelFormulario(),
      id: undefined,
      imagen: nombreImagenFinal
    };

    this.productoService.post(nuevoProducto, archivoFinal).subscribe({
      next: (response) => {
        console.log('Producto creado con éxito:', response);
        void this.router.navigate(['/admin/gestionar-productos']);
      },
      error: (error) => console.error('Error al crear el producto:', error)
    });
  }

  editarProducto(): void {
    const archivoFinal = this.obtenerArchivoRenombrado();
    if (archivoFinal) {
      this.formulario.patchValue({ imagen: archivoFinal.name });
    }

    const datosProducto: Producto = this.datosDelFormulario();

    this.productoService.put(datosProducto, archivoFinal).subscribe({
      next: (response) => {
        console.log('Producto editado con éxito:', response);
        void this.router.navigate(['/admin/gestionar-productos']);
      },
      error: (err) => console.error('Error en la petición PUT:', err)
    });
  }

  /**
   * El producto tal como lo espera la API: los alérgenos como lista, o null si no se han indicado,
   * y los ingredientes sin las filas que se han dejado en blanco.
   */
  private datosDelFormulario(): Producto {
    const { alergenosDeclarados, alergenos, ingredientes, ...resto } = this.formulario.getRawValue();
    const marcados = ALERGENOS.map(a => a.codigo).filter(codigo => alergenos[codigo]);
    const conNombre = (ingredientes as Ingrediente[])
      .map(i => ({ nombre: (i.nombre ?? '').replace(/\s+/g, ' ').trim(), quitable: !!i.quitable }))
      .filter(i => i.nombre !== '');
    return { ...resto, alergenos: alergenosDeclarados ? marcados : null, ingredientes: conNombre };
  }
}
