import { IMAGEN_USUARIO_POR_DEFECTO, ponerImagenPorDefecto } from '../../shared/imagen-por-defecto';
import { AjustesService, rutaImagen } from '../../services/ajustes.service';
import { Component, OnInit, ChangeDetectionStrategy, DestroyRef, ElementRef, HostListener, computed, inject, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs/operators';
import { Observable } from 'rxjs';
import { AuthService } from 'src/app/auth/auth.service';
import { ThemeService } from 'src/app/services/theme.service';
import { TurnoService } from 'src/app/services/turno.service';
import { pedidosGuardados } from 'src/app/public/seguimiento-pedidos/pedidos-guardados';

/** Lo que se usa del Bootstrap global (bootstrap.bundle.min.js, cargado en angular.json). */
interface ConBootstrap {
  bootstrap?: {
    Collapse?: { getOrCreateInstance(elemento: Element, opciones: { toggle: boolean }): { hide(): void } };
  };
}

@Component({
    selector: 'app-menu',
    templateUrl: './menu.component.html',
    styleUrls: ['./menu.component.css'],
    changeDetection: ChangeDetectionStrategy.Eager,
    standalone: false
})
export class MenuComponent implements OnInit {
  roles$ = this.authService.roles$;
  isDarkMode$!: Observable<boolean>;
  private readonly turnoService = inject(TurnoService);
  private readonly ajustesService = inject(AjustesService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly elemento = inject<ElementRef<HTMLElement>>(ElementRef);
  /** El menú plegable: en el móvil se abre con la hamburguesa y tapa la página. */
  private readonly desplegable = viewChild<ElementRef<HTMLElement>>('desplegable');
  /** Ajustes del local: sin caja de BarHub o sin pantalla de cocina, esos enlaces no salen. */
  readonly ajustes = this.ajustesService.ajustes;
  /** Logo del local o, si no ha subido uno, el de serie. */
  readonly logo = computed(() => {
    const logo = this.ajustes()?.logo;
    return logo ? rutaImagen(logo) : 'assets/images/logo.png';
  });
  
  constructor(
    public authService: AuthService,
    private readonly themeService: ThemeService
  ) {}

  /** Con la pagina desplazada, la barra se compacta y gana sombra. */
  desplazada = false;

  ngOnInit(): void {
    this.isDarkMode$ = this.themeService.isDarkMode$;
    this.ajustesService.cargar();
    this.alDesplazar();
    // Cualquier cambio de página (también desde el logo o desde el código) recoge el menú
    this.router.events
      .pipe(filter(evento => evento instanceof NavigationEnd), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.cerrarMenuMovil());
  }

  /**
   * Clic dentro del menú: un enlace (una página, Perfil, Cerrar sesión...) lo recoge, aunque sea la
   * página en la que ya se está. Abrir un submenú (Admin, el usuario), el idioma y el modo oscuro no:
   * son ajustes y se sigue eligiendo.
   */
  alPulsarEnMenu(evento: MouseEvent): void {
    const enlace = (evento.target as HTMLElement | null)?.closest('a');
    if (enlace && !enlace.classList.contains('dropdown-toggle')) {
      this.cerrarMenuMovil();
    }
  }

  /** Un toque fuera de la barra con el menú abierto también lo recoge. */
  @HostListener('document:click', ['$event'])
  alPulsarFuera(evento: MouseEvent): void {
    if (!this.elemento.nativeElement.contains(evento.target as Node | null)) {
      this.cerrarMenuMovil();
    }
  }

  /** Recoge el menú del móvil si está abierto; en pantallas grandes no hace nada (siempre se ve). */
  cerrarMenuMovil(): void {
    const menu = this.desplegable()?.nativeElement;
    if (!menu?.classList.contains('show')) return;
    // El collapse es de Bootstrap (bootstrap.bundle va en angular.json): así anima y pone la hamburguesa al día
    const collapse = (globalThis as ConBootstrap).bootstrap?.Collapse;
    if (collapse) {
      collapse.getOrCreateInstance(menu, { toggle: false }).hide();
    } else {
      menu.classList.remove('show');
      this.elemento.nativeElement.querySelector('.navbar-toggler')?.setAttribute('aria-expanded', 'false');
    }
  }

  @HostListener('window:scroll')
  alDesplazar(): void {
    const desplazada = window.scrollY > 8;
    if (desplazada !== this.desplazada) {
      this.desplazada = desplazada;
    }
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  get sesionIniciada(): boolean {
    return this.authService.isAuthenticated();
  }

  get nombreUsuario(): string {
    return this.authService.getNombreUsuario();
  }

  get imagenUsuario(): string {
    const imagenGuardada = localStorage.getItem('imagen');
    if (imagenGuardada) {
      return imagenGuardada;
    }
    const username = localStorage.getItem('username');
    if (username) {
      return `assets/images/usuarios/${username}.jpg`;
    }
    return 'assets/images/usuarios/default.jpg';
  }

  cerrarSesion() {
    localStorage.removeItem('imagen');
    localStorage.removeItem('usuarioId');
    localStorage.removeItem('roles');
    localStorage.removeItem('username');
    localStorage.removeItem('token');

    this.authService.logout();
  }

  get esEmpleado(): boolean {
    return this.authService.hasRole(['ROLE_EMPLEADO']);
  }

  /** Registra la salida del turno (con confirmacion) y cierra la sesion. */
  terminarTurno(): void {
    this.turnoService.pedirFinDeTurno();
  }

  get isAdmin(): boolean {
    return this.authService.hasRole(['ROLE_ADMIN']);
  }

  get isEmple(): boolean {
    return this.authService.hasRole(['ROLE_EMPLEADO', 'ROLE_ADMIN']);
  }

  /** Sin cuenta, «Mis pedidos» sale si se ha pedido desde este navegador en el último día. */
  get conPedidosGuardados(): boolean {
    return !this.sesionIniciada && pedidosGuardados().length > 0;
  }

  get isCliente(): boolean {
    return this.authService.hasRole(['ROLE_CLIENTE', 'ROLE_EMPLEADO', 'ROLE_ADMIN']);
  }

  onImageError(event: Event): void {
    ponerImagenPorDefecto(event, IMAGEN_USUARIO_POR_DEFECTO);
  }
}