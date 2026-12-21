// src/app/core/services/configuracion.service.ts
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  ConfiguracionGeneral,
  ConfiguracionSeguridad,
  ConfiguracionesDinamicas,
  SolicitudCodigoResponse
} from '../models/configuracion.model';

@Injectable({ providedIn: 'root' })
export class ConfiguracionService {
  private apiUrl = `${environment.apiUrl}/configuracion`;
  private apiDinamicaUrl = `${environment.apiUrl}/configuraciones`;

  constructor(private http: HttpClient) {}

  obtenerConfiguracion(): Observable<ConfiguracionSeguridad> {
    return this.http.get<ConfiguracionSeguridad>(`${this.apiUrl}/seguridad`);
  }

  actualizarConfiguracion(config: Partial<ConfiguracionSeguridad>): Observable<any> {
    return this.http.put(`${this.apiUrl}/seguridad`, config);
  }

  // ============================================================
  // CONFIGURACIONES DINÁMICAS (solo ADMIN, con doble verificación)
  // ============================================================

  obtenerConfiguracionesDinamicas(): Observable<ConfiguracionesDinamicas> {
    return this.http.get<ConfiguracionesDinamicas>(this.apiDinamicaUrl);
  }

  /** Guarda y aplica las configuraciones dinámicas directamente (solo ADMIN). */
  guardarConfiguracionesDirecto(valores: Record<string, string>): Observable<{ mensaje: string }> {
    return this.http.put<{ mensaje: string }>(this.apiDinamicaUrl, valores);
  }

  /** Paso 1: valida la contraseña y envía el código de 6 dígitos por correo. */
  solicitarCodigo(contrasena: string): Observable<SolicitudCodigoResponse> {
    return this.http.post<SolicitudCodigoResponse>(
      `${this.apiDinamicaUrl}/solicitar-codigo`,
      { contrasena }
    );
  }

  /** Paso 2: valida el código y guarda/aplica las configuraciones. */
  guardarConfiguraciones(
    codigo: string,
    valores: Record<string, string>
  ): Observable<{ mensaje: string }> {
    return this.http.post<{ mensaje: string }>(
      `${this.apiDinamicaUrl}/guardar`,
      { codigo, valores }
    );
  }

  // ============================================================
  // CONFIGURACIÓN GENERAL DE LA EMPRESA (solo ADMIN)
  // ============================================================

  obtenerConfiguracionGeneral(): Observable<ConfiguracionGeneral> {
    return this.http.get<ConfiguracionGeneral>(`${this.apiDinamicaUrl}/generales`);
  }

  actualizarConfiguracionGeneral(
    config: ConfiguracionGeneral
  ): Observable<ConfiguracionGeneral> {
    return this.http.put<ConfiguracionGeneral>(
      `${this.apiDinamicaUrl}/generales`,
      config
    );
  }
}