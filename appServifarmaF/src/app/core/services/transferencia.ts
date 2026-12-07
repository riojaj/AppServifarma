import { Injectable, OnDestroy } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { BehaviorSubject, Observable, Subscription } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../auth';
import {
  AnularTransferenciaRequest,
  FiltrosTransferencia,
  TransferenciaPendientesContador,
  TransferenciaStock,
  TransferenciaStockPagina,
  TransferenciaStockRequest,
  TransferenciaUbicacionStock
} from '../models/transferencia.model';

@Injectable({
  providedIn: 'root'
})
export class TransferenciaService implements OnDestroy {
  private readonly apiUrl = `${environment.apiUrl}/transferencias-stock`;
  private readonly pendientesSubject = new BehaviorSubject<number>(0);

  readonly pendientes$ = this.pendientesSubject.asObservable();

  private sondeoActivo = false;
  private intervalo: ReturnType<typeof setInterval> | null = null;
  private solicitud: Subscription | null = null;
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

  constructor(private http: HttpClient, private authService: AuthService) { }

  listar(filtros: FiltrosTransferencia): Observable<TransferenciaStockPagina> {
    let params = new HttpParams()
      .set('pagina', String(filtros.pagina))
      .set('tamano', String(filtros.tamano));
    if (filtros.estado) params = params.set('estado', filtros.estado);
    if (filtros.loteId != null) params = params.set('loteId', String(filtros.loteId));
    if (filtros.ubicacionId != null) params = params.set('ubicacionId', String(filtros.ubicacionId));
    if (filtros.usuarioSolicitaId != null) params = params.set('usuarioSolicitaId', String(filtros.usuarioSolicitaId));
    if (filtros.desde) params = params.set('desde', filtros.desde);
    if (filtros.hasta) params = params.set('hasta', filtros.hasta);
    return this.http.get<TransferenciaStockPagina>(this.apiUrl, { params });
  }

  obtener(id: number): Observable<TransferenciaStock> {
    return this.http.get<TransferenciaStock>(`${this.apiUrl}/${id}`);
  }

  solicitar(data: TransferenciaStockRequest): Observable<TransferenciaStock> {
    return this.http.post<TransferenciaStock>(this.apiUrl, data);
  }

  crearYCompletar(data: TransferenciaStockRequest): Observable<TransferenciaStock> {
    return this.http.post<TransferenciaStock>(`${this.apiUrl}/crear-y-completar`, data);
  }

  completar(id: number): Observable<TransferenciaStock> {
    return this.http.post<TransferenciaStock>(`${this.apiUrl}/${id}/completar`, {});
  }

  anular(id: number, data: AnularTransferenciaRequest): Observable<TransferenciaStock> {
    return this.http.post<TransferenciaStock>(`${this.apiUrl}/${id}/anular`, data);
  }

  ubicacionesDeLote(loteId: number): Observable<TransferenciaUbicacionStock[]> {
    return this.http.get<TransferenciaUbicacionStock[]>(`${this.apiUrl}/lotes/${loteId}/ubicaciones`);
  }

  contarPendientes(): Observable<TransferenciaPendientesContador> {
    return this.http.get<TransferenciaPendientesContador>(`${this.apiUrl}/pendientes/contador`);
  }

  // ==================== SONDEO DEL CONTADOR (badge del menú, solo admin) ====================

  iniciarSondeo(): void {
    if (this.sondeoActivo || !this.authService.isAdmin() || !this.authService.isAuthenticated()) {
      return;
    }
    this.sondeoActivo = true;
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
    if (reset) {
      this.pendientesSubject.next(0);
    }
  }

  refrescarContador(): void {
    if (this.authService.isAdmin()) {
      this.cargarContador();
    }
  }

  ngOnDestroy(): void {
    this.detenerSondeo(true);
  }

  private programar(): void {
    this.detenerIntervalo();
    this.cargarContador();
    this.intervalo = setInterval(() => this.cargarContador(), 20000);
  }

  private cargarContador(): void {
    if (!this.authService.isAdmin() || !this.authService.isAuthenticated()) {
      return;
    }
    this.solicitud?.unsubscribe();
    this.solicitud = this.contarPendientes().subscribe({
      next: (resp) => this.pendientesSubject.next(resp?.pendientes || 0),
      error: () => { }
    });
  }

  private detenerIntervalo(): void {
    if (this.intervalo !== null) {
      clearInterval(this.intervalo);
      this.intervalo = null;
    }
  }
}
