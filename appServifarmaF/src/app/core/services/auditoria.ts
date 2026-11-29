import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { environment } from '../../../environments/environment';
import {
  AccionAuditoria,
  FiltroAuditoria,
  PaginaAuditoria,
  ResumenActividad
} from '../models/auditoria.model';

@Injectable({
  providedIn: 'root'
})
export class AuditoriaService {
  private apiUrl = `${environment.apiUrl}/auditoria`;

  constructor(private http: HttpClient) { }

  // ============================================================
  // RESUMEN DE ACTIVIDAD
  // ============================================================

  /**
   * Obtiene un resumen consolidado de actividad del sistema en un rango de fechas.
   */
  obtenerResumenActividad(inicio: string, fin: string): Observable<ResumenActividad> {
    const params = new HttpParams()
      .set('inicio', inicio)
      .set('fin', fin);
    return this.http.get<ResumenActividad>(`${this.apiUrl}/resumen-actividad`, { params })
      .pipe(catchError(this.handleError));
  }

  // ============================================================
  // RF34: BITÁCORA DE AUDITORÍA INMUTABLE
  // ============================================================

  /**
   * Consulta la bitácora inmutable de auditoría con filtros y paginación.
   */
  obtenerRegistros(filtro: FiltroAuditoria): Observable<PaginaAuditoria> {
    let params = new HttpParams();
    if (filtro.usuarioId != null) {
      params = params.set('usuarioId', filtro.usuarioId);
    }
    if (filtro.accion) {
      params = params.set('accion', filtro.accion);
    }
    if (filtro.inicio) {
      params = params.set('inicio', filtro.inicio);
    }
    if (filtro.fin) {
      params = params.set('fin', filtro.fin);
    }
    params = params.set('pagina', filtro.pagina ?? 0);
    params = params.set('tamano', filtro.tamano ?? 20);
    return this.http.get<PaginaAuditoria>(`${this.apiUrl}/registros`, { params })
      .pipe(catchError(this.handleError));
  }

  /**
   * Lista las acciones auditables disponibles.
   */
  obtenerAcciones(): Observable<AccionAuditoria[]> {
    return this.http.get<AccionAuditoria[]>(`${this.apiUrl}/registros/acciones`)
      .pipe(catchError(this.handleError));
  }

  /**
   * Obtiene los años de retención configurados en parametros_sistema.
   */
  obtenerRetencion(): Observable<{ aniosRetencion: number }> {
    return this.http.get<{ aniosRetencion: number }>(`${this.apiUrl}/registros/retencion`)
      .pipe(catchError(this.handleError));
  }

  // ============================================================
  // MANEJO DE ERRORES
  // ============================================================

  private handleError(error: any): Observable<never> {
    let errorMessage = 'Error al obtener datos de auditoría.';

    if (error.error instanceof ErrorEvent) {
      errorMessage = `Error de red: ${error.error.message}`;
      console.error('Error de red:', error.error.message);
    } else {
      errorMessage = error.error?.mensaje || error.message || errorMessage;
      console.error(`Error HTTP ${error.status}:`, error.error || error.message);
    }

    return throwError(() => new Error(errorMessage));
  }
}
