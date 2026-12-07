import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { environment } from '../../../environments/environment';

// ============================================================
// Modelos del panel de indicadores gerenciales (RF38)
// Espejo del DTO del backend: IndicadoresGerencialesResponse
// ============================================================

export interface KpisFijos {
  ventasNetasHoy: number;
  ventasNetasAyer: number;
  variacionVentasHoyPorcentaje: number | null;
  ventasNetasMesCurso: number;
  ventasNetasMesAnteriorHastaMismaFecha: number;
  variacionVentasMesPorcentaje: number | null;
}

export interface ResumenRango {
  ventasNetas: number;
  cantidadTransacciones: number;
  ticketPromedio: number;
  costoVendido: number;
  utilidadBruta: number;
  margenPorcentual: number | null;
  montoDevoluciones: number;
  cantidadDevoluciones: number;
  montoMermas: number;
}

export interface PuntoSerie {
  periodo: string;
  fechaInicio: string;
  ventasNetas: number;
  cantidadTransacciones: number;
}

export interface ProductoTopGerencial {
  productoId: number;
  productoNombre: string;
  unidadesVendidas: number;
  importe: number;
  costoVendido: number;
  utilidadBruta: number;
}

export interface MedioPagoResumen {
  medioPago: string;
  monto: number;
  cantidadOperaciones: number;
  porcentaje: number;
}

export interface ResumenPagosSimulados {
  total: number;
  cantidadOperaciones: number;
  porMedioPago: MedioPagoResumen[];
}

export interface VencimientoUrgente {
  productoId: number;
  productoNombre: string;
  loteId: number;
  lote: string;
  fechaVencimiento: string;
  diasRestantes: number;
  stock: number;
  vencido: boolean;
}

export interface Vencimientos {
  esFotoActual: boolean;
  umbral30Dias: number;
  umbral60Dias: number;
  umbral90Dias: number;
  proximos30Dias: number;
  proximos60Dias: number;
  proximos90Dias: number;
  vencidosConStock: number;
  urgentes: VencimientoUrgente[];
}

export interface StockCritico {
  productoId: number;
  productoNombre: string;
  stock: number;
  stockMinimo: number;
}

export interface StockBajo {
  esFotoActual: boolean;
  totalProductos: number;
  criticos: StockCritico[];
}

export interface ItemMasDiasSinVentas {
  productoId: number;
  productoNombre: string;
  loteId: number;
  lote: string;
  diasSinVentas: number | null;
  rotacion: string;
  unidadesVendidas: number;
  ultimaVenta: string | null;
}

export interface RotacionIndicadores {
  disponible: boolean;
  motivo: string | null;
  totalProductos: number;
  productosAlta: number;
  productosMedia: number;
  productosBaja: number;
  porcentajeProductosAlta: number;
  porcentajeProductosMedia: number;
  porcentajeProductosBaja: number;
  totalLotes: number;
  lotesAlta: number;
  lotesMedia: number;
  lotesBaja: number;
  porcentajeLotesAlta: number;
  porcentajeLotesMedia: number;
  porcentajeLotesBaja: number;
  masDiasSinVentas: ItemMasDiasSinVentas[];
}

export interface IndicadoresGerenciales {
  fechaInicio: string;
  fechaFin: string;
  categoriaId: number | null;
  categoriaNombre: string | null;
  fechaGeneracion: string;
  zonaHoraria: string;
  duracionCalculoMs: number;
  hayPagosSimulados: boolean;
  facturacionSimulada: boolean;
  kpisFijos: KpisFijos;
  resumenRango: ResumenRango;
  granularidadSerie: string;
  serieVentas: PuntoSerie[];
  topProductos: ProductoTopGerencial[];
  ventasPorMedioPago: MedioPagoResumen[];
  pagosSimulados: ResumenPagosSimulados;
  vencimientos: Vencimientos;
  stockBajo: StockBajo;
  rotacion: RotacionIndicadores;
}

export interface IndicadoresFiltros {
  fechaInicio?: string | null;
  fechaFin?: string | null;
  categoriaId?: number | null;
}

@Injectable({
  providedIn: 'root'
})
export class IndicadoresGerencialesService {
  private apiUrl = `${environment.apiUrl}/dashboard-gerencial`;

  constructor(private http: HttpClient) { }

  obtenerIndicadores(filtros: IndicadoresFiltros): Observable<IndicadoresGerenciales> {
    return this.http.get<IndicadoresGerenciales>(this.apiUrl, { params: this.construirParams(filtros) })
      .pipe(catchError(this.handleError));
  }

  generarPdf(filtros: IndicadoresFiltros): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/pdf`, {
      params: this.construirParams(filtros),
      responseType: 'blob'
    }).pipe(catchError(this.handleError));
  }

  private construirParams(filtros: IndicadoresFiltros): HttpParams {
    let params = new HttpParams();
    if (filtros.fechaInicio) {
      params = params.set('fechaInicio', filtros.fechaInicio);
    }
    if (filtros.fechaFin) {
      params = params.set('fechaFin', filtros.fechaFin);
    }
    if (filtros.categoriaId !== null && filtros.categoriaId !== undefined) {
      params = params.set('categoriaId', filtros.categoriaId);
    }
    return params;
  }

  private handleError(error: any): Observable<never> {
    let errorMessage = 'Ocurrió un error en la petición de indicadores gerenciales.';
    if (error.error instanceof ErrorEvent) {
      errorMessage = 'No se pudo contactar con el servidor. Verifica tu conexión e inténtalo nuevamente.';
    } else if (error.error instanceof Blob) {
      // La respuesta de error del PDF llega como Blob: se muestra un mensaje legible.
      errorMessage = 'No se pudo generar el PDF de indicadores gerenciales. Inténtalo nuevamente.';
    } else {
      errorMessage = error.error?.mensaje || error.message || errorMessage;
    }
    return throwError(() => new Error(errorMessage));
  }
}
