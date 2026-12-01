import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, map, of } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CobroPago, IniciarCobroRequest } from '../models/venta.model';

@Injectable({
  providedIn: 'root'
})
export class PasarelaPagoService {
  private apiUrl = `${environment.apiUrl}/pagos-simulados`;

  constructor(private http: HttpClient) { }

  iniciarCobro(request: IniciarCobroRequest): Observable<CobroPago> {
    return this.http.post<CobroPago>(`${this.apiUrl}/cobros`, request);
  }

  consultar(id: number): Observable<CobroPago> {
    return this.http.get<CobroPago>(`${this.apiUrl}/cobros/${id}`);
  }

  confirmar(id: number): Observable<CobroPago> {
    return this.http.post<CobroPago>(`${this.apiUrl}/cobros/${id}/confirmar`, {});
  }

  rechazar(id: number): Observable<CobroPago> {
    return this.http.post<CobroPago>(`${this.apiUrl}/cobros/${id}/rechazar`, {});
  }

  cancelar(id: number): Observable<CobroPago> {
    return this.http.post<CobroPago>(`${this.apiUrl}/cobros/${id}/cancelar`, {});
  }

  listarPorVenta(ventaId: number): Observable<CobroPago[]> {
    return this.http.get<CobroPago[]>(`${this.apiUrl}/cobros/venta/${ventaId}`);
  }

  /**
   * Detecta si el backend tiene activo el modo de simulacion.
   * consultar(0) devuelve 400 cuando el modo esta deshabilitado y 404 cuando
   * esta activo (el cobro 0 no existe), por lo que sirve como sonda sin crear datos.
   */
  detectarModoActivo(): Observable<boolean> {
    return this.http.get<CobroPago>(`${this.apiUrl}/cobros/0`).pipe(
      map(() => true),
      catchError((err) => {
        if (err?.status === 400) return of(false);
        if (err?.status === 404) return of(true);
        return of(false);
      })
    );
  }
}
