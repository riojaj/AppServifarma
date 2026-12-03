import { Injectable, OnDestroy } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, Subject, Subscription, catchError, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AlertasPagina,
  AlertasResumen,
  AlertaSistema,
  EstadoAlerta,
  FiltrosAlerta,
  SeveridadAlerta
} from '../models/alerta.model';
import { AuthService } from '../auth';
import { NotificacionService } from './notificacion';

@Injectable({
  providedIn: 'root'
})
export class AlertaService implements OnDestroy {
  private readonly apiUrl = `${environment.apiUrl}/alertas`;
  private readonly resumenSubject = new BehaviorSubject<AlertasResumen | null>(null);
  private readonly cambiosSubject = new Subject<void>();

  readonly resumen$ = this.resumenSubject.asObservable();
  readonly cambios$ = this.cambiosSubject.asObservable();

  private sondeoActivo = false;
  private intervalo: ReturnType<typeof setInterval> | null = null;
  private solicitud: Subscription | null = null;
  private resumenInicializado = false;
  private criticasConocidas = new Set<number>();
  private readonly alCambiarVisibilidad = (): void => {
    if (!this.sondeoActivo) {
      return;
    }
    if (document.visibilityState === 'visible') {
      this.programar();
    } else {
      this.detenerIntervalo();
      this.solicitud?.unsubscribe();
      this.solicitud = null;
    }
  };

  constructor(
    private http: HttpClient,
    private authService: AuthService,
    private notificacionService: NotificacionService
  ) {}

  listar(filtros: FiltrosAlerta): Observable<AlertasPagina> {
    const params: Record<string, string> = {
      pagina: String(filtros.pagina),
      tamano: String(filtros.tamano)
    };

    if (filtros.severidad) params['severidad'] = filtros.severidad;
    if (filtros.estado) params['estado'] = filtros.estado;
    if (filtros.tipo) params['tipo'] = filtros.tipo;
    if (filtros.busqueda.trim()) params['busqueda'] = filtros.busqueda.trim();

    return this.http.get<AlertasPagina>(this.apiUrl, { params });
  }

  obtenerResumen(limite = 6): Observable<AlertasResumen> {
    return this.http.get<AlertasResumen>(`${this.apiUrl}/resumen`, {
      params: { limite: String(limite) }
    });
  }

  marcarLeida(id: number): Observable<void> {
    this.actualizarResumenLocal([id], 'leida');
    return this.http.patch<void>(`${this.apiUrl}/${id}/leer`, {}).pipe(
      tap(() => this.cambiosSubject.next()),
      catchError(error => {
        this.refrescarResumen();
        return throwError(() => error);
      })
    );
  }

  marcarLeidas(ids: number[]): Observable<void> {
    this.actualizarResumenLocal(ids, 'leida');
    return this.http.patch<void>(`${this.apiUrl}/leer`, { ids }).pipe(
      tap(() => this.cambiosSubject.next()),
      catchError(error => {
        this.refrescarResumen();
        return throwError(() => error);
      })
    );
  }

  marcarTodasLeidas(): Observable<void> {
    this.marcarTodasLocalmente();
    return this.http.patch<void>(`${this.apiUrl}/leer-todas`, {}).pipe(
      tap(() => this.cambiosSubject.next()),
      catchError(error => {
        this.refrescarResumen();
        return throwError(() => error);
      })
    );
  }

  resolver(id: number): Observable<void> {
    return this.http.patch<void>(`${this.apiUrl}/${id}/resolver`, {}).pipe(
      tap(() => this.cambiosSubject.next()),
      catchError(error => {
        this.refrescarResumen();
        return throwError(() => error);
      })
    );
  }

  resolverVarias(ids: number[]): Observable<void> {
    return this.http.patch<void>(`${this.apiUrl}/resolver`, { ids }).pipe(
      tap(() => this.cambiosSubject.next()),
      catchError(error => {
        this.refrescarResumen();
        return throwError(() => error);
      })
    );
  }

  iniciarSondeo(): void {
    if (this.sondeoActivo || !this.authService.isAuthenticated()) {
      return;
    }
    this.sondeoActivo = true;
    this.resumenInicializado = false;
    this.criticasConocidas = new Set<number>();
    document.addEventListener('visibilitychange', this.alCambiarVisibilidad);

    if (document.visibilityState === 'visible') {
      this.programar();
    }
  }

  detenerSondeo(reset = false): void {
    this.sondeoActivo = false;
    this.detenerIntervalo();
    document.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
    this.solicitud?.unsubscribe();
    this.solicitud = null;

    if (reset || !this.authService.isAuthenticated()) {
      this.resumenSubject.next(null);
      this.resumenInicializado = false;
      this.criticasConocidas = new Set<number>();
    }
  }

  refrescarResumen(): void {
    this.cargarResumen();
  }

  ngOnDestroy(): void {
    this.detenerSondeo(true);
  }

  private programar(): void {
    this.detenerIntervalo();
    this.cargarResumen();
    this.intervalo = setInterval(() => this.cargarResumen(), 15000);
  }

  private cargarResumen(): void {
    if (!this.authService.isAuthenticated()) {
      this.detenerSondeo(true);
      return;
    }

    this.solicitud?.unsubscribe();
    this.solicitud = this.obtenerResumen(6).subscribe({
      next: resumen => this.aplicarResumen(resumen),
      error: () => {}
    });
  }

  private aplicarResumen(resumen: AlertasResumen): void {
    const criticasNuevas = (resumen.ultimas || []).filter(
      alerta => alerta.severidad === 'CRITICA' && alerta.estado === 'nueva'
    );

    if (this.resumenInicializado) {
      const nuevasCriticas = criticasNuevas.filter(
        alerta => !this.criticasConocidas.has(alerta.id)
      );
      if (nuevasCriticas.length === 1) {
        this.notificacionService.advertencia(
          `Nueva alerta crítica: ${nuevasCriticas[0].titulo}`
        );
      } else if (nuevasCriticas.length > 1) {
        this.notificacionService.advertencia(
          `Se recibieron ${nuevasCriticas.length} alertas críticas nuevas.`
        );
      }
    }

    this.criticasConocidas = new Set(criticasNuevas.map(alerta => alerta.id));
    this.resumenInicializado = true;
    this.resumenSubject.next(resumen);
  }

  private actualizarResumenLocal(ids: number[], estado: EstadoAlerta): void {
    const resumen = this.resumenSubject.value;
    if (!resumen || ids.length === 0) {
      return;
    }

    const seleccionados = new Set(ids);
    const porSeveridad: Partial<Record<SeveridadAlerta, number>> = {
      ...resumen.nuevaPorSeveridad
    };
    let totalNuevas = resumen.totalNuevas;

    const ultimas: AlertaSistema[] = resumen.ultimas.map(alerta => {
      if (!seleccionados.has(alerta.id) || alerta.estado !== 'nueva') {
        return alerta;
      }

      totalNuevas = Math.max(0, totalNuevas - 1);
      porSeveridad[alerta.severidad] = Math.max(
        0,
        (porSeveridad[alerta.severidad] || 0) - 1
      );

      return {
        ...alerta,
        estado,
        fechaLectura: estado === 'leida' ? new Date().toISOString() : alerta.fechaLectura
      };
    });

    this.resumenSubject.next({
      ...resumen,
      nuevaPorSeveridad: porSeveridad,
      totalNuevas,
      ultimas
    });
  }

  private marcarTodasLocalmente(): void {
    const resumen = this.resumenSubject.value;
    if (!resumen) {
      return;
    }

    const ultimas = resumen.ultimas.map(alerta =>
      alerta.estado === 'nueva'
        ? { ...alerta, estado: 'leida' as EstadoAlerta, fechaLectura: new Date().toISOString() }
        : alerta
    );

    this.resumenSubject.next({
      ...resumen,
      nuevaPorSeveridad: {},
      totalNuevas: 0,
      ultimas
    });
  }

  private detenerIntervalo(): void {
    if (this.intervalo !== null) {
      clearInterval(this.intervalo);
      this.intervalo = null;
    }
  }
}
