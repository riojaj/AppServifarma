import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  IntegridadUbicacion,
  LoteUbicacion,
  PickingPlan,
  RedistribucionRequest,
  TrasladoUbicacion,
  TrasladoUbicacionRequest,
  TipoUbicacion,
  Ubicacion,
  UbicacionRequest
} from '../models/ubicacion.model';

@Injectable({
  providedIn: 'root'
})
export class UbicacionService {
  private apiUrl = `${environment.apiUrl}/ubicaciones`;
  private trasladosUrl = `${environment.apiUrl}/traslados`;
  private pickingUrl = `${environment.apiUrl}/picking`;

  constructor(private http: HttpClient) { }

  listar(activa?: boolean, tipo?: TipoUbicacion): Observable<Ubicacion[]> {
    let params = new HttpParams();
    if (activa !== undefined && activa !== null) params = params.set('activa', String(activa));
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<Ubicacion[]>(this.apiUrl, { params });
  }

  obtener(id: number): Observable<Ubicacion> {
    return this.http.get<Ubicacion>(`${this.apiUrl}/${id}`);
  }

  crear(data: UbicacionRequest): Observable<Ubicacion> {
    return this.http.post<Ubicacion>(this.apiUrl, data);
  }

  actualizar(id: number, data: UbicacionRequest): Observable<Ubicacion> {
    return this.http.put<Ubicacion>(`${this.apiUrl}/${id}`, data);
  }

  desactivar(id: number): Observable<{ mensaje: string }> {
    return this.http.patch<{ mensaje: string }>(`${this.apiUrl}/${id}/desactivar`, {});
  }

  eliminar(id: number): Observable<{ mensaje: string }> {
    return this.http.delete<{ mensaje: string }>(`${this.apiUrl}/${id}`);
  }

  integridad(): Observable<IntegridadUbicacion[]> {
    return this.http.get<IntegridadUbicacion[]>(`${this.apiUrl}/integridad`);
  }

  obtenerLoteUbicaciones(loteId: number): Observable<LoteUbicacion[]> {
    return this.http.get<LoteUbicacion[]>(`${environment.apiUrl}/lotes/${loteId}/ubicaciones`);
  }

  listarTraslados(loteId?: number, desde?: string, hasta?: string): Observable<TrasladoUbicacion[]> {
    let params = new HttpParams();
    if (loteId) params = params.set('loteId', String(loteId));
    if (desde) params = params.set('desde', desde);
    if (hasta) params = params.set('hasta', hasta);
    return this.http.get<TrasladoUbicacion[]>(this.trasladosUrl, { params });
  }

  registrarTraslado(data: TrasladoUbicacionRequest): Observable<TrasladoUbicacion> {
    return this.http.post<TrasladoUbicacion>(this.trasladosUrl, data);
  }

  redistribuir(data: RedistribucionRequest): Observable<{ mensaje: string }> {
    return this.http.post<{ mensaje: string }>(`${this.trasladosUrl}/redistribucion`, data);
  }

  planificarPicking(productoId: number, cantidad: number): Observable<PickingPlan> {
    return this.http.post<PickingPlan>(`${this.pickingUrl}/plan`, { productoId, cantidad });
  }
}
