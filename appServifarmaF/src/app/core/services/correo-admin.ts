import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CorreoCola,
  CorreoConfiguracion,
  CorreoConfiguracionRequest,
  CorreoDetalle,
  CorreoFiltros,
  CorreoPagina,
  CorreoPruebaResponse,
  CorreoResumen,
  MensajeResponse
} from '../models/correo.model';

@Injectable({
  providedIn: 'root'
})
export class CorreoAdminService {
  private readonly apiUrl = `${environment.apiUrl}/correos`;
  private readonly parametrosUrl = `${environment.apiUrl}/parametros`;
  private readonly claveHoraResumen = 'correo_hora_resumen';

  constructor(private http: HttpClient) {}

  obtenerConfiguracion(): Observable<CorreoConfiguracion> {
    return this.http.get<CorreoConfiguracion>(`${this.apiUrl}/configuracion`);
  }

  actualizarConfiguracion(body: CorreoConfiguracionRequest): Observable<CorreoConfiguracion> {
    return this.http.put<CorreoConfiguracion>(`${this.apiUrl}/configuracion`, body);
  }

  enviarPrueba(destinatario?: string): Observable<CorreoPruebaResponse> {
    const body = destinatario && destinatario.trim() ? { destinatario: destinatario.trim() } : {};
    return this.http.post<CorreoPruebaResponse>(`${this.apiUrl}/prueba`, body);
  }

  listar(filtros: CorreoFiltros, pagina: number, tamano: number): Observable<CorreoPagina> {
    let params = new HttpParams()
      .set('pagina', pagina)
      .set('tamano', tamano);

    if (filtros.estado) {
      params = params.set('estado', filtros.estado);
    }
    if (filtros.tipo) {
      params = params.set('tipo', filtros.tipo);
    }
    if (filtros.desde) {
      params = params.set('desde', filtros.desde);
    }
    if (filtros.hasta) {
      params = params.set('hasta', filtros.hasta);
    }
    if (filtros.destinatario.trim()) {
      params = params.set('destinatario', filtros.destinatario.trim());
    }

    return this.http.get<CorreoPagina>(this.apiUrl, { params });
  }

  resumen(): Observable<CorreoResumen> {
    return this.http.get<CorreoResumen>(`${this.apiUrl}/resumen`);
  }

  detalle(id: number): Observable<CorreoDetalle> {
    return this.http.get<CorreoDetalle>(`${this.apiUrl}/${id}`);
  }

  reintentar(id: number): Observable<CorreoCola> {
    return this.http.post<CorreoCola>(`${this.apiUrl}/${id}/reintentar`, {});
  }

  cancelar(id: number): Observable<CorreoCola> {
    return this.http.post<CorreoCola>(`${this.apiUrl}/${id}/cancelar`, {});
  }

  obtenerHoraResumen(): Observable<string> {
    return this.http.get(`${this.parametrosUrl}/clave/${this.claveHoraResumen}/valor`, {
      responseType: 'text'
    });
  }

  actualizarHoraResumen(hora: string): Observable<MensajeResponse> {
    const params = new HttpParams().set('nuevoValor', hora);
    return this.http.patch<MensajeResponse>(
      `${this.parametrosUrl}/clave/${this.claveHoraResumen}/valor`,
      {},
      { params }
    );
  }
}
