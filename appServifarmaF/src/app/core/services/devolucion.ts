import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Devolucion,
  DevolucionFiltros,
  DevolucionPagina,
  DevolucionRequest,
  VentaDevolucionDisponible
} from '../models/devolucion.model';

@Injectable({
  providedIn: 'root'
})
export class DevolucionService {
  private apiUrl = `${environment.apiUrl}/devoluciones`;

  constructor(private http: HttpClient) { }

  registrar(request: DevolucionRequest): Observable<Devolucion> {
    return this.http.post<Devolucion>(this.apiUrl, request);
  }

  listar(filtros: DevolucionFiltros = {}): Observable<DevolucionPagina> {
    let params = new HttpParams();

    if (filtros.inicio) params = params.set('inicio', filtros.inicio);
    if (filtros.fin) params = params.set('fin', filtros.fin);
    if (filtros.estado) params = params.set('estado', filtros.estado);
    if (filtros.productoId != null) params = params.set('productoId', String(filtros.productoId));
    if (filtros.usuarioId != null) params = params.set('usuarioId', String(filtros.usuarioId));
    params = params.set('pagina', String(filtros.pagina ?? 0));
    params = params.set('tamano', String(filtros.tamano ?? 10));

    return this.http.get<DevolucionPagina>(this.apiUrl, { params });
  }

  obtener(id: number): Observable<Devolucion> {
    return this.http.get<Devolucion>(`${this.apiUrl}/${id}`);
  }

  consultarVenta(ventaId: number): Observable<VentaDevolucionDisponible> {
    return this.http.get<VentaDevolucionDisponible>(`${this.apiUrl}/venta/${ventaId}`);
  }
}
