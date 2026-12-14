import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { tap } from 'rxjs/operators';
import { environment } from '../../environments/environment';
import { Router } from '@angular/router';
import { NotificacionService } from './services/notificacion';

export interface LoginRequest {
  usuario: string;
  contrasena: string;
}

export interface AuthResponse {
  id: number;
  token: string;
  refreshToken?: string;
  usuario: string;
  nombreCompleto: string;
  rol: string;
  tiempoInactividadMinutos?: number;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private readonly TOKEN_KEY = 'token';
  private readonly USER_KEY = 'usuario';
  private readonly ROL_KEY = 'rol';
  private readonly USER_ID_KEY = 'usuarioId';
  private readonly NOMBRE_KEY = 'nombreCompleto';
  private readonly INACTIVIDAD_KEY = 'tiempoInactividad';
  private readonly INACTIVIDAD_DEFECTO_MINUTOS = 30;
  private readonly ACTIVITY_EVENTS = ['mousemove', 'mousedown', 'keydown', 'touchstart', 'scroll', 'wheel'];

  private inactivityTimer: ReturnType<typeof setTimeout> | null = null;
  private ultimoReinicioInactividad = 0;
  private readonly activityHandler = () => this.reiniciarTemporizadorInactividad();

  // ⚠️ CAMBIO IMPORTANTE: se usa sessionStorage en vez de localStorage.
  //
  // localStorage se comparte entre TODAS las pestañas del mismo navegador para
  // el mismo origen. En una botica es común que dos empleados usen la misma
  // computadora en pestañas distintas (ej. el administrador deja su sesión
  // abierta en una pestaña y un vendedor inicia sesión en otra). Con
  // localStorage, el segundo login SOBRESCRIBE el token/rol del primero para
  // TODAS las pestañas — la pestaña del admin sigue viéndose como admin en
  // pantalla, pero cualquier petición que haga ya viaja con el token del
  // vendedor (o al revés). Esto es exactamente lo que causaba que "el
  // vendedor tome las acciones del administrador" de forma intermitente.
  //
  // sessionStorage es exclusivo de cada pestaña/ventana: cada una mantiene su
  // propia sesión de forma aislada, y se limpia sola al cerrar esa pestaña.
  private storage: Storage = sessionStorage;

  constructor(
    private http: HttpClient,
    private router: Router,
    private notificacionService: NotificacionService
  ) {
    if (this.isAuthenticated()) {
      // Se difiere para no disparar peticiones HTTP mientras Angular todavía
      // está construyendo HttpClient/HTTP_INTERCEPTORS (provoca NG0200).
      setTimeout(() => this.iniciarControlInactividad());
    }
  }

  /**
   * Inicia sesión con las credenciales del usuario.
   * @param credentials Objeto con usuario y contraseña.
   * @returns Observable con la respuesta del login.
   */
  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/login`, credentials)
      .pipe(
        tap(response => {
          this.setSession(response);
        })
      );
  }

  /**
   * Guarda los datos de la sesión (aislados a esta pestaña/ventana).
   * El backend (AuthResponse.java) ya devuelve el id real del usuario
   * desde el login, así que ya no se usa ningún valor por defecto.
   * @param authResult Respuesta del login.
   */
  private setSession(authResult: AuthResponse): void {
    this.storage.setItem(this.TOKEN_KEY, authResult.token);
    this.storage.setItem(this.USER_KEY, authResult.usuario);
    this.storage.setItem(this.ROL_KEY, authResult.rol);
    this.storage.setItem(this.USER_ID_KEY, authResult.id.toString());
    this.storage.setItem(this.NOMBRE_KEY, authResult.nombreCompleto);
    if (authResult.tiempoInactividadMinutos && authResult.tiempoInactividadMinutos > 0) {
      this.storage.setItem(this.INACTIVIDAD_KEY, String(authResult.tiempoInactividadMinutos));
    } else {
      this.storage.removeItem(this.INACTIVIDAD_KEY);
    }
    this.iniciarControlInactividad();
  }

  /**
   * Cierra sesión eliminando los datos de esta pestaña/ventana.
   */
  logout(): void {
    this.detenerControlInactividad();
    this.storage.removeItem(this.TOKEN_KEY);
    this.storage.removeItem(this.USER_KEY);
    this.storage.removeItem(this.ROL_KEY);
    this.storage.removeItem(this.USER_ID_KEY);
    this.storage.removeItem(this.NOMBRE_KEY);
    this.storage.removeItem(this.INACTIVIDAD_KEY);
    this.router.navigate(['/login']);
  }

  // ============================================================
  // CONTROL DE INACTIVIDAD
  // ============================================================

  private iniciarControlInactividad(): void {
    this.detenerControlInactividad();
    if (!this.isAuthenticated()) return;

    // Si la pestaña ya tenía sesión pero no guardó el parámetro (por ejemplo,
    // sesiones creadas antes de este cambio), lo consultamos al backend.
    if (!this.storage.getItem(this.INACTIVIDAD_KEY)) {
      this.cargarMinutosInactividadDesdeServidor();
    }

    this.programarCierrePorInactividad(this.obtenerMinutosInactividad());
    this.ACTIVITY_EVENTS.forEach((evento) =>
      document.addEventListener(evento, this.activityHandler, { passive: true })
    );
  }

  private detenerControlInactividad(): void {
    if (this.inactivityTimer) {
      clearTimeout(this.inactivityTimer);
      this.inactivityTimer = null;
    }
    this.ACTIVITY_EVENTS.forEach((evento) =>
      document.removeEventListener(evento, this.activityHandler)
    );
  }

  private reiniciarTemporizadorInactividad(): void {
    const ahora = Date.now();
    // Evita reprogramar el temporizador en cada micra de movimiento.
    if (ahora - this.ultimoReinicioInactividad < 1000) return;
    this.ultimoReinicioInactividad = ahora;
    this.programarCierrePorInactividad(this.obtenerMinutosInactividad());
  }

  private programarCierrePorInactividad(minutos: number): void {
    if (this.inactivityTimer) {
      clearTimeout(this.inactivityTimer);
    }
    this.inactivityTimer = setTimeout(
      () => this.cerrarPorInactividad(),
      Math.max(1, minutos) * 60 * 1000
    );
  }

  private cerrarPorInactividad(): void {
    this.inactivityTimer = null;
    this.notificacionService.advertencia('Tu sesión se cerró por inactividad.');
    this.logout();
  }

  private obtenerMinutosInactividad(): number {
    const guardado = this.storage.getItem(this.INACTIVIDAD_KEY);
    const minutos = guardado ? Number.parseInt(guardado, 10) : NaN;
    return Number.isFinite(minutos) && minutos > 0
      ? minutos
      : this.INACTIVIDAD_DEFECTO_MINUTOS;
  }

  private cargarMinutosInactividadDesdeServidor(): void {
    this.http
      .get<{ tiempoInactividadMinutos: number }>(`${environment.apiUrl}/auth/sesion-config`)
      .subscribe({
        next: (respuesta) => {
          const minutos = Number(respuesta?.tiempoInactividadMinutos);
          if (Number.isFinite(minutos) && minutos > 0) {
            this.storage.setItem(this.INACTIVIDAD_KEY, String(minutos));
            this.reiniciarTemporizadorInactividad();
          }
        },
        // Si falla, se conserva el valor por defecto (30 minutos).
        error: () => undefined
      });
  }

  /**
   * Obtiene el token JWT almacenado.
   * @returns Token o null si no existe.
   */
  getToken(): string | null {
    return this.storage.getItem(this.TOKEN_KEY);
  }

  /**
   * Obtiene el nombre de usuario almacenado.
   * @returns Nombre de usuario o null.
   */
  getUsuario(): string | null {
    return this.storage.getItem(this.USER_KEY);
  }

  /**
   * Obtiene el rol del usuario almacenado.
   * @returns Rol o null.
   */
  getRol(): string | null {
    return this.storage.getItem(this.ROL_KEY);
  }

  /**
   * Obtiene el ID del usuario almacenado.
   * @returns ID del usuario o null.
   */
  getUsuarioId(): string | null {
    return this.storage.getItem(this.USER_ID_KEY);
  }

  /**
   * Verifica si el usuario está autenticado (tiene token).
   * @returns true si hay token, false en caso contrario.
   */
  isAuthenticated(): boolean {
    return !!this.getToken();
  }

  /**
   * Verifica si el usuario es administrador.
   * @returns true si el rol es ADMIN, false en caso contrario.
   */
  isAdmin(): boolean {
    return this.getRol()?.toUpperCase() === 'ADMIN';
  }

  /**
   * Verifica si el usuario es vendedor.
   * @returns true si el rol es VENDEDOR, false en caso contrario.
   */
  isVendedor(): boolean {
    return this.getRol()?.toUpperCase() === 'VENDEDOR';
  }

  getNombreCompleto(): string | null {
    return this.storage.getItem(this.NOMBRE_KEY);
  }
}