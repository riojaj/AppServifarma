import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  ConversionReposicion,
  FiltrosReposicion,
  GeneracionReposicion,
  ItemReposicion,
  ReposicionPagina,
  ReposicionResumen
} from '../models/reposicion.model';
import { OrdenCompra } from '../models/orden-compra.model';

@Injectable({
  providedIn: 'root'
})
export class ReposicionService {
  private apiUrl = `${environment.apiUrl}/reposicion`;

  constructor(private http: HttpClient) { }

  listar(filtros: FiltrosReposicion): Observable<ReposicionPagina> {
    let params = new HttpParams()
      .set('pagina', filtros.pagina)
      .set('tamano', filtros.tamano);
    if (filtros.estado) params = params.set('estado', filtros.estado);
    if (filtros.proveedorId != null) params = params.set('proveedorId', filtros.proveedorId);
    if (filtros.busqueda.trim()) params = params.set('busqueda', filtros.busqueda.trim());
    return this.http.get<ReposicionPagina>(`${this.apiUrl}/sugerencias`, { params });
  }

  generarAhora(): Observable<GeneracionReposicion> {
    return this.http.post<GeneracionReposicion>(`${this.apiUrl}/generar`, {});
  }

  editar(id: number, body: { cantidad: number; proveedorId: number | null }): Observable<void> {
    return this.http.put<void>(`${this.apiUrl}/sugerencias/${id}`, body);
  }

  aprobar(ids: number[]): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/aprobar`, { ids });
  }

  descartar(ids: number[]): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/descartar`, { ids });
  }

  convertir(ids: number[]): Observable<ConversionReposicion> {
    return this.http.post<ConversionReposicion>(`${this.apiUrl}/convertir`, { ids });
  }

  aprobarYGenerar(ids: number[]): Observable<ConversionReposicion> {
    return this.http.post<ConversionReposicion>(`${this.apiUrl}/aprobar-y-generar`, { ids });
  }

  obtenerResumen(): Observable<ReposicionResumen> {
    return this.http.get<ReposicionResumen>(`${this.apiUrl}/resumen`);
  }

  /** Compuerta existente con el servicio de órdenes de RF31. */
  convertirAOrden(items: ItemReposicion[]): Observable<OrdenCompra[]> {
    return this.http.post<OrdenCompra[]>(`${this.apiUrl}/convertir-orden`, items);
  }
}
