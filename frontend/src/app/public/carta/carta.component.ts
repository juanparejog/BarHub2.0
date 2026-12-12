import { IMAGEN_PRODUCTO_POR_DEFECTO, ponerImagenPorDefecto } from '../../shared/imagen-por-defecto';
import { Component, OnInit, OnDestroy, ChangeDetectionStrategy } from '@angular/core';
import { EMPTY, Subscription, catchError, forkJoin, of, switchMap, timer } from 'rxjs';
import { ActivatedRoute, Router } from '@angular/router';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { AuthService } from '../../auth/auth.service';
import { MesaService } from '../../admin/pages/mesas/services/mesa';
import { ProductoService } from '../../admin/pages/productos/services/producto';
import { UsuarioService } from '../../admin/pages/usuarios/services/usuario';
import { Mesa } from '../../admin/pages/mesas/interface/mesa';
import { Producto } from '../../admin/pages/productos/interface/producto';
import { Usuario } from '../../admin/pages/usuarios/interface/usuario';
import { ALERGENOS, aptoSin, nombreAlergeno, textoAlergenos } from '../../shared/alergenos/alergenos';
import { IdiomaService } from '../../shared/i18n/idioma.service';
import { descripcionDe, nombreDe } from '../../shared/i18n/producto-idioma';
import { traducirIngrediente } from '../../shared/i18n/ingredientes';
import { paginar } from '../../shared/paginador/paginar';
import { AjustesLocal, AjustesService } from '../../services/ajustes.service';
import { funcionActiva } from '../../shared/funciones';
import { condicionesDomicilio, motivoDomicilio, textoMotivoDomicilio } from '../../shared/reglas-domicilio';
import { DisponibilidadService, type EstadoPedidos } from '../../services/disponibilidad.service';
import { enZonaDeReparto, porTipo, textoCierre } from '../../shared/disponibilidad';

/** Alérgenos que el visitante quiere evitar, recordados en su navegador. */
const CLAVE_ALERGENOS = 'barhub.alergenosExcluidos';

export type TipoPedido = 'MESA' | 'DOMICILIO' | 'RECOGER';

/** Orden en que se ofrecen las formas de pedir. */
const MODALIDADES: readonly TipoPedido[] = ['MESA', 'RECOGER', 'DOMICILIO'];
export type TipoVivienda = 'piso' | 'casa' | 'urbanizacion';

/** Hasta cuántos caracteres puede tener la nota de un producto (lo mismo que acepta el servidor). */
export const NOTA_MAXIMA = 100;

/**
 * Una línea del pedido. El mismo producto puede ir en varias líneas si cambia lo que se le quita o
 * la nota (una tortilla normal y otra sin cebolla).
 */
export interface ProductoSeleccionado {
  producto: Producto;
  cantidad: number;
  /** Ingredientes quitados, con el nombre que les dio el bar (en español). */
  sin: string[];
  nota: string;
}

/** Misma línea: mismo producto, mismos ingredientes quitados y misma nota. */
function mismaLinea(linea: ProductoSeleccionado, producto: Producto, sin: readonly string[], nota: string): boolean {
  return linea.producto.id === producto.id && linea.nota === nota
    && linea.sin.length === sin.length && linea.sin.every(nombre => sin.includes(nombre));
}

/** Cada cuánto mira la carta abierta qué se ha agotado (solo si el local lleva el stock). */
export const REVISAR_AGOTADOS_MS = 30_000;

/** Cada cuánto mira la carta abierta si se puede pedir de cada forma (pausas, horario y tiempo estimado). */
export const REVISAR_DISPONIBILIDAD_MS = 60_000;

@Component({
    selector: 'app-carta',
    templateUrl: './carta.component.html',
    styleUrls: ['./carta.component.css', './carta-productos.css', './carta-movil-oscuro.css', './carta-alergenos.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class CartaComponent implements OnInit, OnDestroy {
  public isLoggedIn = false;
  mesas: Mesa[] = [];
  productos: Producto[] = [];
  /** Ids de lo agotado ahora (stock del local): sale en gris y no se puede añadir. */
  agotados = new Set<number>();
  /**
   * Nombres (en español) de los ingredientes agotados, si el local los lleva. Los quitables se quitan
   * solos del pedido; los que no se pueden quitar ya agotan el producto (llega en {@link agotados}).
   */
  ingredientesAgotados = new Set<string>();
  private vigilancia: Subscription | null = null;
  private vigilanciaDisponibilidad: Subscription | null = null;
  /**
   * Si ahora se puede pedir de cada forma (pausa, horario) y cuánto se tarda. Vacío mientras llega o si
   * falla: entonces se deja pedir y el servidor tiene la última palabra.
   */
  estadosPedidos: Partial<Record<TipoPedido, EstadoPedidos>> = {};
  private disponibilidadCargada = false;
  productosSeleccionados: ProductoSeleccionado[] = [];
  
  tipoPedido: TipoPedido = 'MESA';
  idMesa: number | null = null;
  /** La mesa llega por el QR antes que la lista de mesas: el aviso espera a tener su número. */
  private avisoQrPendiente = false;
  mesaBloqueadaPorQr = false;
  /** Token del QR de la mesa (?t=): sin el, un cliente no puede pedir en mesa. */
  tokenMesa: string | null = null;
  /** El personal elige la mesa a mano; un cliente, solo escaneando su QR. */
  esPersonal = false;

  /** Ajustes del local (formas de pedir y direccion de recogida): null mientras llegan. */
  ajustes: AjustesLocal | null = null;

  calle = '';
  tipoVivienda: TipoVivienda = 'piso';
  
  portalNum = '';
  pisoNum = '';
  puerta = '';

  casaNum = '';
  urbanizacionNombre = '';

  codigoPostal = '';
  telefonoContacto = '';

  categoriaSeleccionada = 'todos';

  /** Búsqueda por nombre o descripción (en el idioma elegido y en español), sin tener en cuenta las tildes. */
  busqueda = '';
  /** Página de la carta (la primera es la 1) y productos por página. */
  pagina = 1;
  tamano = 24;

  readonly alergenos = ALERGENOS;

  /** Texto de los alérgenos de un producto, en el idioma elegido. */
  textoAlergenos(alergenos: readonly string[] | null | undefined): string {
    return textoAlergenos(alergenos, this.idiomas.idioma());
  }

  /** Nombre del producto en el idioma elegido (si el bar lo ha traducido; si no, en español). */
  nombreProducto(producto: Producto): string {
    return nombreDe(producto, this.idiomas.idioma());
  }

  descripcionProducto(producto: Producto): string {
    return descripcionDe(producto, this.idiomas.idioma());
  }

  nombreAlergeno(codigo: string): string {
    return nombreAlergeno(codigo, this.idiomas.idioma());
  }

  /** Ingrediente en el idioma de la carta (el bar lo escribe en español). */
  nombreIngrediente(nombre: string): string {
    return traducirIngrediente(nombre, this.idiomas.idioma());
  }

  // ---------- Ficha del producto: ingredientes que se pueden quitar y nota ----------

  readonly notaMaxima = NOTA_MAXIMA;
  /** Producto con la ficha abierta (null: cerrada). */
  productoAbierto: Producto | null = null;
  /** Ingredientes quitados en la ficha abierta. */
  quitados = new Set<string>();
  notaProducto = '';

  /** Lo que tenía el foco al abrir la ficha, para devolvérselo al cerrarla. */
  private focoAntesDeLaFicha: HTMLElement | null = null;

  abrirProducto(producto: Producto): void {
    this.focoAntesDeLaFicha = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.productoAbierto = producto;
    this.quitados = new Set<string>();
    this.notaProducto = '';
    // El foco pasa a la ficha, para que el teclado y el lector de pantalla empiecen en ella
    setTimeout(() => document.querySelector<HTMLElement>('.ficha-producto')?.focus());
  }

  cerrarProducto(): void {
    this.productoAbierto = null;
    this.focoAntesDeLaFicha?.focus();
    this.focoAntesDeLaFicha = null;
  }

  /**
   * Un clic fuera de la ficha (en el fondo) la cierra. Es un método y no una expresión en la
   * plantilla porque, si el manejador de un evento devuelve false, Angular cancela la acción del
   * navegador: un clic en una casilla de la ficha no la marcaría.
   */
  cerrarSiEsFuera(evento: MouseEvent): void {
    if (evento.target === evento.currentTarget) {
      this.cerrarProducto();
    }
  }

  tieneQuitables(producto: Producto): boolean {
    return (producto.ingredientes ?? []).some(i => i.quitable);
  }

  /** Si este ingrediente se ha agotado: la ficha lo marca y, si es quitable, el producto va sin él. */
  ingredienteAgotado(nombre: string): boolean {
    return this.ingredientesAgotados.has(nombre);
  }

  /** Los quitables agotados, en el orden de la carta: toda línea de este producto va sin ellos. */
  sinForzado(producto: Producto): string[] {
    return (producto.ingredientes ?? []).filter(i => i.quitable && this.ingredienteAgotado(i.nombre)).map(i => i.nombre);
  }

  alternarIngrediente(nombre: string): void {
    if (this.ingredienteAgotado(nombre)) {
      return;
    }
    if (this.quitados.has(nombre)) {
      this.quitados.delete(nombre);
    } else {
      this.quitados.add(nombre);
    }
  }

  /** Añade desde la ficha: con lo que se ha quitado y la nota, en su propia línea si hace falta. */
  anadirDesdeFicha(): void {
    const producto = this.productoAbierto;
    if (!producto || this.avisarSiCerrada()) {
      return;
    }
    if (this.estaAgotado(producto)) {
      this.showToastMessage(this.idiomas.t('carta.toast.agotado', { producto: this.nombreProducto(producto) }), 'error');
      return;
    }
    if (!this.datosServicioCompletos) {
      this.showToastMessage(this.idiomas.t('carta.toast.antesDeAnadir', { falta: this.getMensajeAdvertencia() }), 'error');
      return;
    }
    // En el orden de la carta, para que dos líneas iguales se junten; lo agotado va quitado siempre
    const forzado = this.sinForzado(producto);
    const sin = (producto.ingredientes ?? []).map(i => i.nombre)
      .filter(nombre => this.quitados.has(nombre) || forzado.includes(nombre));
    const nota = this.notaProducto.replace(/\s+/g, ' ').trim().slice(0, NOTA_MAXIMA);
    this.sumarLinea(producto, sin, nota);
    this.cerrarProducto();
    this.showToastMessage(this.idiomas.t('carta.toast.anadido', { producto: this.nombreProducto(producto) }), 'success');
  }

  private sumarLinea(producto: Producto, sin: string[], nota: string): void {
    const linea = this.productosSeleccionados.find(l => mismaLinea(l, producto, sin, nota));
    if (linea) {
      linea.cantidad++;
    } else {
      this.productosSeleccionados.push({ producto, cantidad: 1, sin, nota });
    }
  }

  /** Estado de la mesa (llega de la API como DISPONIBLE, OCUPADA...) en el idioma elegido. */
  estadoMesa(estado: unknown): string {
    const texto = typeof estado === 'string' ? estado : '';
    return this.idiomas.tSiExiste(`mesa.estado.${texto.toUpperCase()}`, texto.toLowerCase());
  }
  alergenosExcluidos = new Set<string>(leerAlergenosExcluidos());
  /**
   * El desplegable empieza abierto si ya había alérgenos elegidos. Solo al entrar: si siguiera al
   * filtro, se cerraría solo al desmarcar el último mientras se usa.
   */
  readonly filtroAlergenosAbiertoAlEntrar = this.alergenosExcluidos.size > 0;

  showToast = false;
  toastMessage = '';
  toastType: 'success' | 'error' | 'info' = 'info';

  constructor(
    private readonly authService: AuthService,
    private readonly mesaService: MesaService,
    private readonly productoService: ProductoService,
    private readonly usuarioService: UsuarioService,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly sanitizer: DomSanitizer,
    private readonly idiomas: IdiomaService,
    private readonly ajustesService: AjustesService,
    private readonly disponibilidad: DisponibilidadService
  ) {}

  /**
   * Si ahora un cliente no puede pedir de esta forma (en pausa o fuera del horario de pedidos). El
   * personal puede anotar pedidos igualmente.
   */
  cerrada(tipo: TipoPedido): boolean {
    return !this.esPersonal && this.admite(tipo) && this.estadosPedidos[tipo]?.abierto === false;
  }

  /** Por qué no se puede pedir de cada forma que acepta el local, con cuándo se podrá; vacía si se puede de todas. */
  get avisosCierre(): string[] {
    return MODALIDADES.filter(tipo => this.admite(tipo))
      .map(tipo => textoCierre(this.estadosPedidos[tipo], this.idiomas))
      .filter((texto): texto is string => !!texto);
  }

  /** Minutos que se tarda ahora en la forma elegida; null si el local no da estimación o ahora no se puede pedir. */
  get tiempoEstimado(): number | null {
    const estado = this.estadosPedidos[this.tipoPedido];
    return estado?.abierto ? estado.minutos ?? null : null;
  }

  /** Lee si se puede pedir de cada forma ahora y cada {@link REVISAR_DISPONIBILIDAD_MS}. */
  private vigilarDisponibilidad(): void {
    this.vigilanciaDisponibilidad?.unsubscribe();
    this.vigilanciaDisponibilidad = timer(0, REVISAR_DISPONIBILIDAD_MS).pipe(
      switchMap(() => this.disponibilidad.estados().pipe(catchError(() => EMPTY)))
    ).subscribe(estados => {
      this.estadosPedidos = porTipo(estados);
      // Solo al entrar se cambia sola la forma elegida: después, con el carrito a medias, se avisa
      if (!this.disponibilidadCargada) {
        this.disponibilidadCargada = true;
        this.ajustarModalidad();
      }
    });
  }

  /** Lo que impide pedir ahora de la forma elegida, o null si se puede. */
  private get motivoCierre(): string | null {
    return this.cerrada(this.tipoPedido) ? textoCierre(this.estadosPedidos[this.tipoPedido], this.idiomas) : null;
  }

  /** Códigos postales a los que reparte el local; vacía si reparte a cualquiera. */
  get zonaReparto(): string[] {
    return this.ajustes?.codigosPostales ?? [];
  }

  /** El aviso del código postal, en cuanto se escribe, si el local tiene zona de reparto. */
  get avisoCodigoPostal(): { texto: string; enZona: boolean } | null {
    if (this.tipoPedido !== 'DOMICILIO' || this.zonaReparto.length === 0 || !this.codigoPostal.trim()) {
      return null;
    }
    const enZona = enZonaDeReparto(this.codigoPostal, this.zonaReparto);
    if (enZona === null) {
      return { texto: this.idiomas.t('carta.domicilio.cpCinco'), enZona: false };
    }
    const cp = this.codigoPostal.replace(/\s+/g, '');
    return enZona
      ? { texto: this.idiomas.t('carta.domicilio.cpEnZona'), enZona: true }
      : { texto: this.idiomas.t('carta.domicilio.cpFueraDeZona', { cp }), enZona: false };
  }

  /** Con zona de reparto, el código postal es obligatorio y tiene que ser de la zona. */
  private get codigoPostalValido(): boolean {
    return this.zonaReparto.length === 0 || enZonaDeReparto(this.codigoPostal, this.zonaReparto) === true;
  }

  /** Si el local acepta esta forma de pedir (mientras llegan los ajustes, se ofrecen todas). */
  admite(tipo: TipoPedido): boolean {
    const a = this.ajustes;
    if (!a) {
      return true;
    }
    switch (tipo) {
      case 'MESA': return a.pedidoEnMesa;
      case 'RECOGER': return a.pedidoRecoger;
      default: return a.pedidoDomicilio;
    }
  }

  /** La direccion del local, donde se recogen los pedidos. */
  get direccionRecogida(): string {
    return this.ajustes?.direccion ?? '';
  }

  /**
   * Si la forma elegida no la acepta el local, pasa a la primera que si. Si ahora no se puede pedir de
   * ella (pausa, horario), a la primera abierta, salvo en la mesa del QR: ahi se queda con el aviso.
   */
  private ajustarModalidad(): void {
    if (!this.admite(this.tipoPedido)) {
      this.tipoPedido = MODALIDADES.find(tipo => this.admite(tipo)) ?? this.tipoPedido;
      this.mesaBloqueadaPorQr = false;
    }
    if (this.cerrada(this.tipoPedido) && !this.mesaBloqueadaPorQr) {
      this.tipoPedido = MODALIDADES.find(tipo => this.admite(tipo) && !this.cerrada(tipo)) ?? this.tipoPedido;
    }
  }

  ngOnInit() {
    this.isLoggedIn = this.authService.isLoggedIn();
    this.esPersonal = this.authService.hasRole(['ROLE_EMPLEADO', 'ROLE_ADMIN']);

    this.ajustesService.obtener().subscribe({
      next: ajustes => {
        this.ajustes = ajustes;
        this.ajustarModalidad();
        if (funcionActiva(ajustes, 'stockProductos')) {
          this.vigilarAgotados(funcionActiva(ajustes, 'ingredientesProveedores'));
        }
      },
      error: err => console.error('Error cargando los ajustes del local:', err)
    });

    this.vigilarDisponibilidad();

    this.mesaService.get().subscribe({
      next: data => {
        this.mesas = data || [];
        this.avisarMesaDelQr();
      },
      error: err => console.error('Error cargando mesas:', err)
    });

    this.productoService.get().subscribe({
      next: data => {
        this.productos = data || [];
        this.agotados = new Set(this.productos.filter(p => p.agotado && p.id != null).map(p => p.id!));
        this.ingredientesAgotados = new Set(this.productos
          .flatMap(p => p.ingredientes ?? []).filter(i => i.agotado).map(i => i.nombre));
      },
      error: err => console.error('Error cargando productos:', err)
    });

    this.route.queryParams.subscribe(params => {
      // Si el local no acepta pedidos en mesa desde la carta, el QR solo abre la carta
      if (params['mesa'] && this.admite('MESA')) {
        const mesa = Number(params['mesa']);
        const token = typeof params['t'] === 'string' && /^[\w-]{16,64}$/.test(params['t']) ? params['t'] : null;
        if (Number.isInteger(mesa) && mesa > 0 && (token || this.esPersonal)) {
          this.idMesa = mesa;
          this.tokenMesa = token;
          this.tipoPedido = 'MESA';
          this.mesaBloqueadaPorQr = true;
          this.avisoQrPendiente = true;
          this.avisarMesaDelQr();
        } else {
          this.showToastMessage(this.idiomas.t('carta.toast.qrInvalido'), 'error');
        }
      }
    });
  }

  /** El número que se ve de una mesa («Mesa 7»), o su id mientras no han llegado las mesas. */
  numeroMesa(id: number | null | undefined): number | string {
    const mesa = this.mesas.find(m => m.id === id);
    return mesa?.numero ?? id ?? '';
  }

  /** «Mesa 7 detectada por QR», con el número de la mesa: espera a que lleguen las mesas. */
  private avisarMesaDelQr(): void {
    if (!this.avisoQrPendiente || this.idMesa === null || !this.mesas.length) {
      return;
    }
    this.avisoQrPendiente = false;
    this.showToastMessage(this.idiomas.t('carta.toast.qr', { id: this.numeroMesa(this.idMesa) }), 'success');
  }

  showToastMessage(message: string, type: 'success' | 'error' | 'info' = 'info') {
    this.toastMessage = message;
    this.toastType = type;
    this.showToast = true;
    setTimeout(() => this.showToast = false, 3000);
  }

  seleccionarTipoPedido(tipo: TipoPedido) {
    if (this.admite(tipo) && !this.cerrada(tipo)) {
      this.tipoPedido = tipo;
    }
  }

  /**
   * Carga dirección y teléfono completos para la modalidad A Domicilio
   */
  cargarDatosPerfil() {
    const idGuardado = localStorage.getItem('usuarioId') || localStorage.getItem('id');
    if (!idGuardado) {
      this.showToastMessage(this.idiomas.t('carta.toast.sinSesion'), 'error');
      return;
    }

    this.usuarioService.getId(Number(idGuardado)).subscribe({
      next: (usuario: Usuario) => {
        if (usuario) {
          this.calle = usuario.calle || '';
          this.tipoVivienda = (usuario.tipoVivienda?.toLowerCase() as TipoVivienda) || 'piso';
          this.portalNum = usuario.portalNum || '';
          this.pisoNum = usuario.pisoNum || '';
          this.puerta = usuario.puerta || '';
          this.urbanizacionNombre = usuario.urbanizacionNombre || '';
          this.casaNum = usuario.casaNum || '';
          this.codigoPostal = usuario.codigoPostal || '';
          this.telefonoContacto = usuario.telefono || '';
          
          this.showToastMessage(this.idiomas.t('carta.toast.perfilCargado'), 'success');
        }
      },
      error: (err) => {
        console.error('Error al cargar datos del perfil:', err);
        this.showToastMessage(this.idiomas.t('carta.toast.perfilError'), 'error');
      }
    });
  }

  /**
   * Carga concretamente únicamente el teléfono guardado para la modalidad Para Recoger
   */
  cargarTelefonoPerfil() {
    const idGuardado = localStorage.getItem('usuarioId') || localStorage.getItem('id');
    if (!idGuardado) {
      this.showToastMessage(this.idiomas.t('carta.toast.sinSesion'), 'error');
      return;
    }

    this.usuarioService.getId(Number(idGuardado)).subscribe({
      next: (usuario: Usuario) => {
        if (usuario?.telefono) {
          this.telefonoContacto = usuario.telefono;
          this.showToastMessage(this.idiomas.t('carta.toast.telefonoCargado'), 'success');
        } else {
          this.showToastMessage(this.idiomas.t('carta.toast.sinTelefono'), 'info');
        }
      },
      error: (err) => {
        console.error('Error al cargar teléfono del perfil:', err);
        this.showToastMessage(this.idiomas.t('carta.toast.telefonoError'), 'error');
      }
    });
  }

  get datosServicioCompletos(): boolean {
    if (this.tipoPedido === 'MESA') {
      return this.idMesa !== null && (this.esPersonal || !!this.tokenMesa);
    }

    if (this.tipoPedido === 'RECOGER') {
      return !!this.telefonoContacto.trim();
    }

    if (this.tipoPedido === 'DOMICILIO') {
      if (!this.calle.trim() || !this.telefonoContacto.trim() || !this.codigoPostalValido) {
        return false;
      }

      if (this.tipoVivienda === 'piso') {
        return !!(this.portalNum.trim() && this.pisoNum.trim() && this.puerta.trim());
      } else if (this.tipoVivienda === 'casa') {
        return !!this.casaNum.trim();
      } else if (this.tipoVivienda === 'urbanizacion') {
        return !!this.casaNum.trim();
      }
    }

    return false;
  }

  getMensajeAdvertencia(): string {
    if (this.tipoPedido === 'MESA') {
      return this.idiomas.t(this.esPersonal || this.tokenMesa ? 'carta.falta.mesa' : 'carta.falta.qr');
    }
    if (this.tipoPedido === 'RECOGER') {
      return this.idiomas.t('carta.falta.telefono');
    }
    if (!this.codigoPostalValido && this.calle.trim() && this.telefonoContacto.trim()) {
      return this.idiomas.t('carta.falta.cp');
    }
    return this.idiomas.t('carta.falta.direccion');
  }

  get detalleViviendaTexto(): string {
    if (this.tipoVivienda === 'piso') {
      const portal = this.portalNum ? `Portal ${this.portalNum}` : '';
      const piso = this.pisoNum ? `${this.pisoNum}º` : '';
      const puerta = this.puerta ? this.puerta.toUpperCase() : '';
      return [portal, piso, puerta].filter(p => p !== '').join(' ');
    } else if (this.tipoVivienda === 'casa') {
      return `Nº ${this.casaNum}`;
    } else if (this.tipoVivienda === 'urbanizacion') {
      const urba = this.urbanizacionNombre.trim() ? `Urb. ${this.urbanizacionNombre.trim()}, ` : '';
      return `${urba}Nº/Chalet ${this.casaNum.trim()}`;
    }
    return '';
  }

  get direccionParaMaps(): string {
    if (this.tipoPedido === 'RECOGER') {
      return this.direccionRecogida;
    }

    if (!this.calle) return '';
  
    let numero = '';
    if (this.tipoVivienda === 'piso') {
      numero = this.portalNum ? ` ${this.portalNum}` : '';
    } else if (this.tipoVivienda === 'casa' || this.tipoVivienda === 'urbanizacion') {
      numero = this.casaNum ? ` ${this.casaNum}` : '';
    }
  
    const partes = [`${this.calle.trim()}${numero}`, this.codigoPostal].filter(p => p && p.trim() !== '');
    return partes.join(', ');
  }

  get googleMapsUrl(): string {
    const query = encodeURIComponent(this.direccionParaMaps);
    return `https://www.google.com/maps/search/?api=1&query=${query}`;
  }

  get googleMapsEmbedUrl(): SafeResourceUrl {
    const query = encodeURIComponent(this.direccionParaMaps);
    const baseUrl = 'https://maps.google.com/maps?q=';
    const url = `${baseUrl}${query}&z=18&iwloc=&output=embed`;

    // Seguro: el origen es fijo (maps.google.com) y la direccion va codificada con
    // encodeURIComponent, asi que quien escribe la direccion no puede cambiar el
    // servidor ni el protocolo del iframe. Angular exige este paso para un iframe.
    return this.sanitizer.bypassSecurityTrustResourceUrl(url); // NOSONAR
  }

  filtrarCategoria(cat: string) {
    this.categoriaSeleccionada = cat;
    this.pagina = 1;
  }

  buscar(texto: string): void {
    this.busqueda = texto;
    this.pagina = 1;
  }

  /** Los productos de la página actual, con todos los filtros aplicados. */
  get productosPagina(): Producto[] {
    return paginar(this.productosFiltrados, this.pagina, this.tamano);
  }

  /** Retraso de la animación de cada tarjeta: escalonado, pero sin que las últimas tarden en salir. */
  retrasoTarjeta(indice: number): string {
    return `${Math.min(indice, 12) * 0.04}s`;
  }

  get productosFiltrados(): Producto[] {
    if (!this.productos || this.productos.length === 0) {
      return [];
    }

    const termino = normalizar(this.busqueda);
    const aptos = this.productos.filter(p => aptoSin(p.alergenos, this.alergenosExcluidos)
      && (!termino || [this.nombreProducto(p), p.nombre, this.descripcionProducto(p)]
        .some(texto => normalizar(texto).includes(termino))));
    if (this.categoriaSeleccionada === 'todos') {
      return aptos;
    }

    return aptos.filter(p => {
      const tipoObj = (p as any).tipoProducto || (p as any).tipo || '';
      return String(tipoObj).toLowerCase().trim() === this.categoriaSeleccionada.toLowerCase().trim();
    });
  }

  /** Si ahora no se puede pedir (el local lleva el stock y está agotado o sin unidades). */
  estaAgotado(producto: Producto): boolean {
    return producto.id != null && this.agotados.has(producto.id);
  }

  /**
   * Con la carta abierta, lo que se agota (o vuelve) se marca solo: cada {@link REVISAR_AGOTADOS_MS} se
   * piden los ids de lo agotado (y, si el local lleva los ingredientes, los ingredientes agotados), dos
   * respuestas pequeñas y públicas. El servidor rechaza igualmente lo que no queda al pedir.
   */
  private vigilarAgotados(conIngredientes: boolean): void {
    this.vigilancia?.unsubscribe();
    this.vigilancia = timer(REVISAR_AGOTADOS_MS, REVISAR_AGOTADOS_MS).pipe(
      switchMap(() => forkJoin({
        productos: this.productoService.agotados(),
        ingredientes: conIngredientes ? this.productoService.ingredientesAgotados() : of([] as string[])
      }).pipe(catchError(() => EMPTY)))
    ).subscribe(({ productos, ingredientes }) => {
      this.agotados = new Set(productos);
      this.ingredientesAgotados = new Set(ingredientes);
    });
  }

  ngOnDestroy(): void {
    this.vigilancia?.unsubscribe();
    this.vigilanciaDisponibilidad?.unsubscribe();
  }

  /** Si ahora no se puede pedir de la forma elegida, lo dice y devuelve true. */
  private avisarSiCerrada(): boolean {
    const motivo = this.motivoCierre;
    if (motivo) {
      this.showToastMessage(motivo, 'error');
    }
    return motivo !== null;
  }

  onAdd(producto: Producto) {
    if (this.avisarSiCerrada()) {
      return;
    }
    if (this.estaAgotado(producto)) {
      this.showToastMessage(this.idiomas.t('carta.toast.agotado', { producto: this.nombreProducto(producto) }), 'error');
      return;
    }
    if (!this.datosServicioCompletos) {
      this.showToastMessage(this.idiomas.t('carta.toast.antesDeAnadir', { falta: this.getMensajeAdvertencia() }), 'error');
      return;
    }

    // El + de la tarjeta añade el producto tal cual, sin quitar nada (salvo lo agotado)
    this.sumarLinea(producto, this.sinForzado(producto), '');
  }

  /** El - de la tarjeta quita primero de la línea sin cambios y, si no hay, de la última añadida. */
  onRemove(producto: Producto) {
    const lineas = this.productosSeleccionados.filter(i => i.producto.id === producto.id);
    const forzado = this.sinForzado(producto);
    const linea = lineas.find(l => !l.nota && l.sin.length === forzado.length && l.sin.every(n => forzado.includes(n)))
      ?? lineas.at(-1);
    if (!linea) {
      return;
    }
    if (linea.cantidad > 1) {
      linea.cantidad--;
    } else {
      this.productosSeleccionados.splice(this.productosSeleccionados.indexOf(linea), 1);
    }
  }

  /** Unidades de un producto en el pedido, sumando todas sus líneas. */
  getCantidad(producto: Producto): number {
    return this.productosSeleccionados
      .filter(i => i.producto.id === producto.id)
      .reduce((total, i) => total + i.cantidad, 0);
  }

  getTotalItems(): number {
    return this.productosSeleccionados.reduce((sum, item) => sum + item.cantidad, 0);
  }

  get direccionCompleta(): string {
    if (this.tipoPedido === 'RECOGER') {
      return this.direccionRecogida;
    }
    const partes = [this.calle, this.detalleViviendaTexto, this.codigoPostal].filter(p => p && p.trim() !== '');
    return partes.join(', ');
  }

  hayProductosSeleccionados(): boolean {
    return this.productosSeleccionados.length > 0;
  }

  calcularTotal(): number {
    return this.productosSeleccionados.reduce((total, item) => total + (item.producto.precio * item.cantidad), 0);
  }

  /** Las condiciones del local para pedir a domicilio (pedido mínimo, no solo bebidas), para enseñarlas. */
  get condicionesDomicilio(): string[] {
    return condicionesDomicilio(this.ajustes, this.idiomas);
  }

  /** Lo que falta para poder pedir a domicilio con este carrito; null si se puede o no es a domicilio. */
  get avisoDomicilio(): string | null {
    return this.tipoPedido === 'DOMICILIO'
      ? textoMotivoDomicilio(motivoDomicilio(this.ajustes, this.productosSeleccionados), this.idiomas)
      : null;
  }

  confirmarPedido() {
    if (this.avisarSiCerrada()) {
      return;
    }
    if (!this.datosServicioCompletos) {
      this.showToastMessage(this.idiomas.t('carta.toast.antesDeConfirmar', { falta: this.getMensajeAdvertencia() }), 'error');
      return;
    }

    const aviso = this.avisoDomicilio;
    if (aviso) {
      this.showToastMessage(aviso, 'info');
      return;
    }

    if (!this.hayProductosSeleccionados()) {
      this.showToastMessage(this.idiomas.t('carta.toast.sinProductos'), 'info');
      return;
    }

    const pedidoPayload = {
      tipoPedido: this.tipoPedido,
      idMesa: this.tipoPedido === 'MESA' ? this.idMesa : null,
      numeroMesa: this.tipoPedido === 'MESA' && this.idMesa !== null ? this.numeroMesa(this.idMesa) : null,
      tokenMesa: this.tipoPedido === 'MESA' ? this.tokenMesa : null,
      direccionEnvio: this.tipoPedido === 'DOMICILIO' ? this.direccionCompleta : null,
      // Aparte de la dirección: el servidor lo comprueba con la zona de reparto
      codigoPostal: this.tipoPedido === 'DOMICILIO' ? (this.codigoPostal.replace(/\s+/g, '') || null) : null,
      ubicacionRecogida: this.tipoPedido === 'RECOGER' ? this.direccionCompleta : null,
      telefonoContacto: this.tipoPedido === 'DOMICILIO' || this.tipoPedido === 'RECOGER' ? this.telefonoContacto : null,
      productos: this.productosSeleccionados,
      precioTotal: this.calcularTotal()
    };

    localStorage.setItem('pedidoTemporal', JSON.stringify(pedidoPayload));
    void this.router.navigate(['/confirmar-pedido']);
  }

  imagenNoDisponible(evento: Event): void {
    ponerImagenPorDefecto(evento, IMAGEN_PRODUCTO_POR_DEFECTO);
  }

  getImagenUrl(nombreImagen: string | undefined): string {
    if (!nombreImagen || nombreImagen.trim() === '') {
      return IMAGEN_PRODUCTO_POR_DEFECTO;
    }
    if (nombreImagen.startsWith('assets/')) {
      return encodeURI(nombreImagen);
    }
    return `assets/images/productos/${encodeURI(nombreImagen.trim())}`;
  }

  // ---------- alérgenos ----------

  alternarAlergeno(codigo: string): void {
    const excluidos = new Set(this.alergenosExcluidos);
    if (excluidos.has(codigo)) {
      excluidos.delete(codigo);
    } else {
      excluidos.add(codigo);
    }
    this.alergenosExcluidos = excluidos;
    this.pagina = 1;
    guardarAlergenosExcluidos(excluidos);
  }

  quitarFiltroAlergenos(): void {
    this.alergenosExcluidos = new Set();
    this.pagina = 1;
    guardarAlergenosExcluidos(this.alergenosExcluidos);
  }

  /** «3 productos ocultos, 1 porque aún no tienen la información de alérgenos.» */
  resumenOcultos(): string {
    const { total, sinInformacion } = this.ocultosPorAlergenos;
    let texto = this.idiomas.t(total === 1 ? 'carta.alergenos.oculto' : 'carta.alergenos.ocultos', { n: total });
    if (sinInformacion > 0) {
      texto += this.idiomas.t('carta.alergenos.sinInformacion', { n: sinInformacion });
    }
    return `${texto}.`;
  }

  /** Productos que el filtro de alérgenos esconde y, de ellos, cuántos no tienen la información. */
  get ocultosPorAlergenos(): { total: number; sinInformacion: number } {
    if (this.alergenosExcluidos.size === 0) {
      return { total: 0, sinInformacion: 0 };
    }
    const ocultos = this.productos.filter(p => !aptoSin(p.alergenos, this.alergenosExcluidos));
    return { total: ocultos.length, sinInformacion: ocultos.filter(p => p.alergenos == null).length };
  }
}

/** Minúsculas y sin tildes, para buscar «cafe» y encontrar «Café». */
function normalizar(texto: string | null | undefined): string {
  return (texto ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

function leerAlergenosExcluidos(): string[] {
  try {
    const guardados = JSON.parse(localStorage.getItem(CLAVE_ALERGENOS) ?? '[]');
    const validos = new Set<string>(ALERGENOS.map(a => a.codigo));
    return Array.isArray(guardados) ? guardados.filter((c: unknown) => typeof c === 'string' && validos.has(c)) : [];
  } catch {
    return [];
  }
}

function guardarAlergenosExcluidos(excluidos: ReadonlySet<string>): void {
  try {
    localStorage.setItem(CLAVE_ALERGENOS, JSON.stringify([...excluidos]));
  } catch {
    // Sin almacenamiento (modo privado): el filtro vale para esta visita
  }
}
