import { Component, ChangeDetectorRef, DestroyRef, OnInit, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { BaseChartDirective, provideCharts, withDefaultRegisterables } from 'ng2-charts';
import { ChartConfiguration, ChartData, ChartType } from 'chart.js';
import { Subject, of } from 'rxjs';
import { catchError, finalize, switchMap } from 'rxjs/operators';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import Swal from 'sweetalert2';
import { Categoria } from '../../../core/models/categoria.model';
import { CategoriaService } from '../../../core/services/categoria';
import {
  IndicadoresFiltros,
  IndicadoresGerenciales,
  IndicadoresGerencialesService,
  MedioPagoResumen,
  PuntoSerie,
  StockCritico,
  VencimientoUrgente
} from '../../../core/services/indicadores-gerenciales';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';

type FiltroActivo = 'hoy' | 'semana' | 'mes' | 'trimestre' | '12meses' | 'personalizado';
type TopMetrica = 'unidades' | 'importe';
type ResultadoCarga = IndicadoresGerenciales | { error: Error };

const COLOR_PRIMARIO = '#0d9488';
const COLOR_PRIMARIO_OSCURO = '#0f766e';
const COLOR_ALERTA = '#f59e0b';
const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
const REFRESCO_MS = 5 * 60 * 1000;

@Component({
  selector: 'app-panel-gerencial',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, BaseChartDirective, LeyendaEstadosComponent, SearchableSelectComponent],
  providers: [provideCharts(withDefaultRegisterables())],
  templateUrl: './panel-gerencial.html',
  styleUrls: ['./panel-gerencial.css']
})
export class PanelGerencialComponent implements OnInit {
  readonly leyendaVencimientos: LeyendaItem[] = [
    crearLeyenda('Vencido', 'peligro', 'Lote vencido con stock disponible'),
    crearLeyenda('≤ 30 días', 'peligro', 'Dentro del umbral crítico'),
    crearLeyenda('≤ 60 días', 'alerta', 'Dentro del umbral de alerta'),
    crearLeyenda('≤ 90 días', 'info', 'Dentro del umbral informativo'),
    crearLeyenda('> 90 días', 'neutro', 'Sin urgencia de vencimiento')
  ];
  @ViewChild('evolucionChartRef') evolucionChartRef?: BaseChartDirective;
  @ViewChild('topChartRef') topChartRef?: BaseChartDirective;
  @ViewChild('pagoChartRef') pagoChartRef?: BaseChartDirective;
  @ViewChild('rotacionChartRef') rotacionChartRef?: BaseChartDirective;

  private recarga$ = new Subject<IndicadoresFiltros>();
  private intervaloRefresco: ReturnType<typeof setInterval> | null = null;
  private intervaloReloj: ReturnType<typeof setInterval> | null = null;

  datos: IndicadoresGerenciales | null = null;
  cargandoInicial = false;
  actualizando = false;
  exportando = false;
  errorCarga: string | null = null;
  errorFiltro: string | null = null;
  errorActualizacion = false;
  ultimaActualizacion: Date | null = null;
  ahora = Date.now();

  fechaInicio = '';
  fechaFin = '';
  filtroActivo: FiltroActivo = 'mes';
  periodoAplicado: { fechaInicio: string; fechaFin: string; categoriaId: number | null } =
    { fechaInicio: '', fechaFin: '', categoriaId: null };
  categoriaIdSeleccionada: number | null = null;
  categorias: Categoria[] = [];
  topMetrica: TopMetrica = 'unidades';

  // ---------- Configuración de gráficos (ng2-charts / Chart.js) ----------

  public evolucionChartOptions: ChartConfiguration['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    animation: { duration: 500, easing: 'easeOutQuart' },
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: true, position: 'top', align: 'end', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true } },
      tooltip: {
        backgroundColor: '#0f172a', titleColor: '#f8fafc', bodyColor: '#f1f5f9', padding: 10, cornerRadius: 8,
        callbacks: { label: (context: any) => `${context.dataset.label ?? ''}: S/ ${(context.raw ?? 0).toFixed(2)}` }
      }
    },
    scales: {
      y: { beginAtZero: true, ticks: { callback: (value: any) => `S/ ${value}`, color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
      x: { ticks: { color: '#64748b', maxRotation: 45, minRotation: 0 }, grid: { display: false } }
    }
  };
  public evolucionChartType: ChartType = 'line';
  public evolucionChartData: ChartData<'line'> = { labels: [], datasets: [] };

  public topChartOptions: ChartConfiguration['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    indexAxis: 'y',
    animation: { duration: 500, easing: 'easeOutQuart' },
    plugins: {
      legend: { display: false },
      tooltip: {
        backgroundColor: '#0f172a', titleColor: '#f8fafc', bodyColor: '#f1f5f9', padding: 10, cornerRadius: 8,
        callbacks: {
          label: (context: any) => (context.dataset.label || '').includes('Importe')
            ? `Importe: S/ ${(context.raw ?? 0).toFixed(2)}`
            : `Unidades: ${context.raw ?? 0}`
        }
      }
    },
    scales: {
      x: { beginAtZero: true, ticks: { color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
      y: { ticks: { color: '#475569', font: { size: 11 } }, grid: { display: false } }
    }
  };
  public topChartType: ChartType = 'bar';
  public topChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public pagoChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '55%',
    plugins: {
      legend: { position: 'right', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true, padding: 12 } },
      tooltip: {
        backgroundColor: '#0f172a', bodyColor: '#f1f5f9', padding: 10, cornerRadius: 8,
        callbacks: {
          label: (context: any) => {
            const value = (context.raw as number) ?? 0;
            const total = ((context.dataset.data as number[]) || []).reduce((sum, item) => sum + (item || 0), 0);
            const pct = total > 0 ? ((value / total) * 100).toFixed(1) : '0.0';
            return `${context.label}: S/ ${value.toFixed(2)} (${pct}%)`;
          }
        }
      }
    }
  };
  public pagoChartType: ChartType = 'doughnut';
  public pagoChartData: ChartData<'doughnut'> = { labels: [], datasets: [] };

  public rotacionChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '55%',
    plugins: {
      legend: { position: 'right', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true, padding: 12 } },
      tooltip: {
        backgroundColor: '#0f172a', bodyColor: '#f1f5f9', padding: 10, cornerRadius: 8,
        callbacks: {
          label: (context: any) => {
            const value = (context.raw as number) ?? 0;
            const total = ((context.dataset.data as number[]) || []).reduce((sum, item) => sum + (item || 0), 0);
            const pct = total > 0 ? ((value / total) * 100).toFixed(1) : '0.0';
            return `${context.label}: ${value} productos (${pct}%)`;
          }
        }
      }
    }
  };
  public rotacionChartType: ChartType = 'doughnut';
  public rotacionChartData: ChartData<'doughnut'> = { labels: [], datasets: [] };

  constructor(
    private indicadoresService: IndicadoresGerencialesService,
    private categoriaService: CategoriaService,
    private cdr: ChangeDetectorRef,
    private destroyRef: DestroyRef
  ) { }

  ngOnInit(): void {
    this.aplicarFiltroMes(false);

    // switchMap cancela la petición anterior si sigue pendiente.
    this.recarga$.pipe(
      switchMap((filtros) => {
        if (this.datos) {
          this.actualizando = true;
        } else {
          this.cargandoInicial = true;
        }
        this.cdr.detectChanges();
        return this.indicadoresService.obtenerIndicadores(filtros).pipe(
          catchError((err: unknown) => of({
            error: err instanceof Error ? err : new Error('No se pudo cargar el panel gerencial.')
          } as ResultadoCarga))
        );
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((resultado) => this.procesarResultado(resultado));

    this.categoriaService.listar().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (data) => { this.categorias = data ?? []; },
      error: (err) => console.error('Error al cargar categorías para el panel gerencial:', err)
    });

    // Auto-refresco cada 5 minutos; se pausa con la pestaña oculta.
    this.intervaloRefresco = setInterval(() => {
      if (!document.hidden) {
        this.refrescar();
      }
    }, REFRESCO_MS);

    // Reloj para que el texto "Actualizado hace X" se mantenga al día.
    this.intervaloReloj = setInterval(() => {
      this.ahora = Date.now();
      this.cdr.detectChanges();
    }, 30000);

    document.addEventListener('visibilitychange', this.alCambiarVisibilidad);

    this.destroyRef.onDestroy(() => {
      if (this.intervaloRefresco) { clearInterval(this.intervaloRefresco); }
      if (this.intervaloReloj) { clearInterval(this.intervaloReloj); }
      document.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
      this.recarga$.complete();
    });

    this.recarga$.next({ ...this.periodoAplicado });
  }

  private alCambiarVisibilidad = (): void => {
    if (document.hidden) {
      return;
    }
    // Al volver: refrescar de inmediato solo si ya pasaron más de 5 minutos.
    if (this.ultimaActualizacion && Date.now() - this.ultimaActualizacion.getTime() >= REFRESCO_MS) {
      this.refrescar();
    }
  };

  private procesarResultado(resultado: ResultadoCarga): void {
    this.cargandoInicial = false;
    this.actualizando = false;
    if ('error' in resultado) {
      console.error('Error al cargar el panel gerencial:', resultado.error);
      if (!this.datos) {
        this.errorCarga = 'No se pudo cargar el panel gerencial. ' + resultado.error.message;
      } else {
        // Se conservan los datos anteriores; el aviso muestra su antigüedad.
        this.errorActualizacion = true;
      }
      this.cdr.detectChanges();
      return;
    }
    this.datos = resultado;
    this.ultimaActualizacion = new Date();
    this.ahora = Date.now();
    this.errorCarga = null;
    this.errorActualizacion = false;
    this.construirGraficos();
    this.cdr.detectChanges();
  }

  refrescar(): void {
    this.recarga$.next({ ...this.periodoAplicado });
  }

  private aplicarFiltros(fechaInicio: string, fechaFin: string, categoriaId: number | null): void {
    this.periodoAplicado = { fechaInicio, fechaFin, categoriaId };
    this.errorFiltro = null;
    this.refrescar();
  }

  // ============================================================
  // Filtros rápidos y personalizados (aplicación inmediata)
  // ============================================================

  aplicarFiltroHoy(): void {
    const hoy = this.formatDate(new Date());
    this.fechaInicio = hoy;
    this.fechaFin = hoy;
    this.filtroActivo = 'hoy';
    this.aplicarFiltros(hoy, hoy, this.categoriaIdSeleccionada);
  }

  aplicarFiltroSemana(): void {
    const hoy = new Date();
    const dia = hoy.getDay();
    const diff = hoy.getDate() - dia + (dia === 0 ? -6 : 1);
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth(), diff));
    this.fechaFin = this.formatDate(hoy);
    this.filtroActivo = 'semana';
    this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
  }

  aplicarFiltroMes(cargar = true): void {
    const hoy = new Date();
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
    this.fechaFin = this.formatDate(hoy);
    this.filtroActivo = 'mes';
    if (cargar) {
      this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
    } else {
      this.periodoAplicado = {
        fechaInicio: this.fechaInicio,
        fechaFin: this.fechaFin,
        categoriaId: this.categoriaIdSeleccionada
      };
    }
  }

  aplicarFiltroTrimestre(): void {
    const hoy = new Date();
    const mesInicio = Math.floor(hoy.getMonth() / 3) * 3;
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), mesInicio, 1));
    this.fechaFin = this.formatDate(hoy);
    this.filtroActivo = 'trimestre';
    this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
  }

  aplicarFiltro12Meses(): void {
    const hoy = new Date();
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth() - 11, 1));
    this.fechaFin = this.formatDate(hoy);
    this.filtroActivo = '12meses';
    this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
  }

  onFechaCambiada(): void {
    this.filtroActivo = 'personalizado';
    if (!this.validarFechasIngresadas()) {
      return;
    }
    this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
  }

  onCategoriaChange(): void {
    if (!this.validarFechasIngresadas()) {
      return;
    }
    this.aplicarFiltros(this.fechaInicio, this.fechaFin, this.categoriaIdSeleccionada);
  }

  private validarFechasIngresadas(): boolean {
    if (!this.fechaInicio || !this.fechaFin) {
      this.errorFiltro = 'Selecciona ambas fechas para aplicar el filtro.';
      this.cdr.detectChanges();
      return false;
    }
    const inicio = this.parseLocalDate(this.fechaInicio);
    const fin = this.parseLocalDate(this.fechaFin);
    if (inicio > fin) {
      this.errorFiltro = 'La fecha de inicio no puede ser posterior a la fecha de fin.';
      this.cdr.detectChanges();
      return false;
    }
    const limite = this.sumarMeses(inicio, 12);
    limite.setDate(limite.getDate() - 1);
    if (fin > limite) {
      this.errorFiltro = 'El rango no puede superar los 12 meses.';
      this.cdr.detectChanges();
      return false;
    }
    this.errorFiltro = null;
    return true;
  }

  private sumarMeses(fecha: Date, meses: number): Date {
    return new Date(fecha.getFullYear(), fecha.getMonth() + meses, fecha.getDate());
  }

  // ============================================================
  // Gráficos
  // ============================================================

  private construirGraficos(): void {
    if (!this.datos) {
      return;
    }
    const serie = this.datos.serieVentas ?? [];
    const promedio = serie.length > 0
      ? serie.reduce((sum, item) => sum + (item.ventasNetas ?? 0), 0) / serie.length
      : 0;

    this.evolucionChartData = {
      labels: serie.map((item) => this.etiquetaPeriodo(item.periodo)),
      datasets: [
        {
          label: 'Ventas netas',
          data: serie.map((item) => item.ventasNetas ?? 0),
          borderColor: COLOR_PRIMARIO,
          backgroundColor: 'rgba(13,148,136,0.18)',
          pointBackgroundColor: COLOR_PRIMARIO,
          pointBorderColor: '#ffffff',
          pointBorderWidth: 2,
          pointRadius: serie.length > 40 ? 0 : 3,
          fill: true,
          tension: 0.35
        },
        {
          label: 'Promedio por periodo',
          data: serie.map(() => promedio),
          borderColor: COLOR_ALERTA,
          borderDash: [6, 4],
          borderWidth: 2,
          pointRadius: 0,
          fill: false
        }
      ]
    };

    const medios = this.datos.ventasPorMedioPago ?? [];
    this.pagoChartData = {
      labels: medios.map((item) => this.nombreMedioPago(item.medioPago)),
      datasets: [{
        data: medios.map((item) => item.monto ?? 0),
        backgroundColor: medios.map((item) => this.colorMedioPago(item.medioPago)),
        borderWidth: 3,
        borderColor: '#ffffff',
        hoverOffset: 8
      }]
    };

    this.construirGraficoTop();

    const rotacion = this.datos.rotacion;
    this.rotacionChartData = {
      labels: ['Alta', 'Media', 'Baja'],
      datasets: [{
        data: rotacion && rotacion.disponible
          ? [rotacion.productosAlta ?? 0, rotacion.productosMedia ?? 0, rotacion.productosBaja ?? 0]
          : [0, 0, 0],
        backgroundColor: ['#16a34a', '#f59e0b', '#dc2626'],
        borderWidth: 3,
        borderColor: '#ffffff',
        hoverOffset: 8
      }]
    };

    this.evolucionChartRef?.update();
    this.topChartRef?.update();
    this.pagoChartRef?.update();
    this.rotacionChartRef?.update();
  }

  private construirGraficoTop(): void {
    const productos = this.datos?.topProductos ?? [];
    const esImporte = this.topMetrica === 'importe';
    this.topChartData = {
      labels: productos.map((item) => this.cortarTexto(item.productoNombre, 26)),
      datasets: [{
        label: esImporte ? 'Importe (S/)' : 'Unidades',
        data: productos.map((item) => esImporte ? (item.importe ?? 0) : (item.unidadesVendidas ?? 0)),
        backgroundColor: esImporte ? COLOR_PRIMARIO : '#3b82f6',
        borderRadius: 5
      }]
    };
    this.topChartRef?.update();
  }

  cambiarMetricaTop(metrica: TopMetrica): void {
    if (this.topMetrica === metrica) {
      return;
    }
    this.topMetrica = metrica;
    this.construirGraficoTop();
    this.cdr.detectChanges();
  }

  // ============================================================
  // Valores derivados para la plantilla e interpretaciones
  // ============================================================

  get cargandoVista(): boolean {
    return this.cargandoInicial && !this.datos;
  }

  get sinVentasRango(): boolean {
    return !!this.datos?.resumenRango && (this.datos.resumenRango.cantidadTransacciones ?? 0) === 0;
  }

  get totalPagosReales(): number {
    return (this.datos?.ventasPorMedioPago ?? []).reduce((sum, item) => sum + (item.monto ?? 0), 0);
  }

  get medioPrincipal(): MedioPagoResumen | null {
    const medios = this.datos?.ventasPorMedioPago ?? [];
    if (medios.length === 0 || this.totalPagosReales <= 0) {
      return null;
    }
    return [...medios].sort((a, b) => (b.monto ?? 0) - (a.monto ?? 0))[0];
  }

  get hayPagosSimulados(): boolean {
    return !!this.datos && ((this.datos.pagosSimulados?.total ?? 0) > 0 || this.datos.hayPagosSimulados);
  }

  get granularidadTexto(): string {
    switch (this.datos?.granularidadSerie) {
      case 'semana': return 'semana';
      case 'mes': return 'mes';
      default: return 'día';
    }
  }

  get periodoAplicadoTexto(): string {
    return `Del ${this.humanizeDate(this.periodoAplicado.fechaInicio)} al ${this.humanizeDate(this.periodoAplicado.fechaFin)}`;
  }

  get categoriaAplicadaNombre(): string | null {
    if (this.datos?.categoriaNombre) {
      return this.datos.categoriaNombre;
    }
    if (this.periodoAplicado.categoriaId == null) {
      return null;
    }
    return this.categorias.find((cat) => cat.id === this.periodoAplicado.categoriaId)?.nombre ?? 'Categoría seleccionada';
  }

  get actualizadoHaceTexto(): string {
    if (!this.ultimaActualizacion) {
      return 'Sin actualizar todavía';
    }
    const minutos = Math.floor((this.ahora - this.ultimaActualizacion.getTime()) / 60000);
    if (minutos < 1) {
      return 'Actualizado hace menos de 1 minuto';
    }
    if (minutos === 1) {
      return 'Actualizado hace 1 minuto';
    }
    if (minutos < 60) {
      return `Actualizado hace ${minutos} minutos`;
    }
    return `Actualizado hace ${Math.floor(minutos / 60)} h`;
  }

  get horaExactaActualizacion(): string {
    if (!this.ultimaActualizacion) {
      return '—';
    }
    return this.ultimaActualizacion.toLocaleString('es-PE', {
      day: '2-digit', month: '2-digit', year: 'numeric',
      hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true
    });
  }

  get avisoActualizacionTexto(): string {
    if (!this.errorActualizacion || !this.ultimaActualizacion) {
      return '';
    }
    const minutos = Math.max(0, Math.floor((Date.now() - this.ultimaActualizacion.getTime()) / 60000));
    return `No se pudo actualizar, mostrando datos de hace ${minutos} min`;
  }

  get interpretacionEvolucion(): string | null {
    if (!this.datos?.resumenRango) {
      return null;
    }
    const rango = this.datos.resumenRango;
    const margenTxt = rango.margenPorcentual == null ? 'sin margen por falta de ventas' : `con un margen de ${rango.margenPorcentual.toFixed(1)}%`;
    if (this.sinVentasRango || (this.datos.serieVentas ?? []).length === 0) {
      return `No se registraron ventas en el periodo aplicado; la utilidad bruta fue ${this.dinero(rango.utilidadBruta)} (${margenTxt}).`;
    }
    const mejor = [...this.datos.serieVentas].sort((a, b) => (b.ventasNetas ?? 0) - (a.ventasNetas ?? 0))[0];
    return `El ${this.etiquetaPeriodo(mejor.periodo)} registró las mayores ventas netas (${this.dinero(mejor.ventasNetas)}). `
      + `La utilidad bruta del periodo fue ${this.dinero(rango.utilidadBruta)} (${margenTxt}).`;
  }

  get interpretacionTop(): string | null {
    const top = this.datos?.topProductos ?? [];
    if (top.length === 0) {
      return 'No hay productos vendidos en el periodo aplicado.';
    }
    const primero = top[0];
    return `«${primero.productoNombre}» lidera las ventas con ${primero.unidadesVendidas} unidades y ${this.dinero(primero.importe)} de importe.`;
  }

  get interpretacionPagos(): string | null {
    const medio = this.medioPrincipal;
    if (!medio) {
      return 'No se registraron pagos reales en el periodo aplicado.';
    }
    return `El ${this.nombreMedioPago(medio.medioPago).toLowerCase()} representó el ${(medio.porcentaje ?? 0).toFixed(1)}% de las ventas por medio de pago del periodo.`;
  }

  get interpretacionVencimientos(): string | null {
    const vencimientos = this.datos?.vencimientos;
    if (!vencimientos) {
      return null;
    }
    return `${vencimientos.proximos30Dias} lotes vencen en los próximos ${vencimientos.umbral30Dias} días `
      + `y ${vencimientos.vencidosConStock} lotes están vencidos con stock (estado actual al generar).`;
  }

  get interpretacionStock(): string | null {
    const stock = this.datos?.stockBajo;
    if (!stock) {
      return null;
    }
    const critico = (stock.criticos ?? [])[0];
    if (!critico) {
      return 'Ningún producto está en o por debajo de su stock mínimo.';
    }
    return `Hay ${stock.totalProductos} productos en o por debajo del mínimo; el más crítico es «${critico.productoNombre}» `
      + `(stock ${critico.stock}, mínimo ${critico.stockMinimo}).`;
  }

  get interpretacionRotacion(): string | null {
    const rotacion = this.datos?.rotacion;
    if (!rotacion || !rotacion.disponible) {
      return null;
    }
    return `El ${(rotacion.porcentajeProductosBaja ?? 0).toFixed(1)}% de productos tiene rotación Baja `
      + `(${rotacion.productosBaja} de ${rotacion.totalProductos}); revisa su permanencia en el reporte de Rotación y Permanencia.`;
  }

  getVariacionColor(valor: number | null | undefined): string {
    if (valor === null || valor === undefined) {
      return 'text-secondary';
    }
    return valor >= 0 ? 'text-success' : 'text-danger';
  }

  getVariacionIcono(valor: number | null | undefined): string {
    if (valor === null || valor === undefined) {
      return 'bi-dash';
    }
    return valor >= 0 ? 'bi-arrow-up' : 'bi-arrow-down';
  }

  nombreMedioPago(medioPago: string | null | undefined): string {
    const nombre = (medioPago ?? '').toLowerCase();
    const nombres: Record<string, string> = {
      efectivo: 'Efectivo',
      tarjeta: 'Tarjeta',
      transferencia: 'Transferencia',
      yape: 'Yape'
    };
    return nombres[nombre] ?? (medioPago ?? '—');
  }

  colorMedioPago(medioPago: string | null | undefined): string {
    const colores: Record<string, string> = {
      efectivo: '#0d9488',
      tarjeta: '#3b82f6',
      transferencia: '#8b5cf6',
      yape: '#ec4899'
    };
    return colores[(medioPago ?? '').toLowerCase()] ?? '#94a3b8';
  }

  porcentajeStock(critico: StockCritico): number {
    const stock = critico.stock ?? 0;
    const minimo = critico.stockMinimo ?? 0;
    if (minimo <= 0) {
      return stock <= 0 ? 0 : 100;
    }
    return Math.min(100, Math.max(0, (stock / minimo) * 100));
  }

  claseBadgeDias(urgente: VencimientoUrgente): string {
    const vencimientos = this.datos?.vencimientos;
    if (urgente.vencido || urgente.diasRestantes < 0 || urgente.diasRestantes <= (vencimientos?.umbral30Dias ?? 30)) {
      return 'sf-badge sf-estado-peligro';
    }
    if (urgente.diasRestantes <= (vencimientos?.umbral60Dias ?? 60)) {
      return 'sf-badge sf-estado-alerta';
    }
    if (urgente.diasRestantes <= (vencimientos?.umbral90Dias ?? 90)) {
      return 'sf-badge sf-estado-info';
    }
    return 'sf-badge sf-estado-neutro';
  }

  textoDiasRestantes(urgente: VencimientoUrgente): string {
    if (urgente.vencido || urgente.diasRestantes < 0) {
      return `Vencido hace ${Math.abs(urgente.diasRestantes)} d`;
    }
    return `${urgente.diasRestantes} días`;
  }

  etiquetaPeriodo(periodo: string): string {
    if (!periodo) {
      return '—';
    }
    if (this.datos?.granularidadSerie === 'mes') {
      const [anio, mes] = periodo.split('-').map(Number);
      const nombre = MESES[(mes || 1) - 1];
      return `${nombre.charAt(0).toUpperCase() + nombre.slice(1)} ${anio}`;
    }
    return this.parseLocalDate(periodo).toLocaleDateString('es-PE', { day: '2-digit', month: 'short' });
  }

  formatFechaCorta(fecha: string | null | undefined): string {
    if (!fecha) {
      return '—';
    }
    return this.parseLocalDate(fecha).toLocaleDateString('es-PE', { day: '2-digit', month: '2-digit', year: 'numeric' });
  }

  formatFechaHora(fecha: string | null | undefined): string {
    if (!fecha) {
      return '—';
    }
    return new Date(fecha).toLocaleString('es-PE', {
      day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true
    });
  }

  dinero(valor: number | null | undefined): string {
    return `S/ ${(valor ?? 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
  }

  mejorPuntoSerie(punto: PuntoSerie): boolean {
    const serie = this.datos?.serieVentas ?? [];
    if (serie.length === 0) {
      return false;
    }
    const maximo = Math.max(...serie.map((item) => item.ventasNetas ?? 0));
    return (punto.ventasNetas ?? 0) === maximo && maximo > 0;
  }

  cortarTexto(texto: string, maximo: number): string {
    if (!texto || texto.length <= maximo) {
      return texto || '—';
    }
    return `${texto.slice(0, maximo - 1)}…`;
  }

  // ============================================================
  // Exportación a PDF
  // ============================================================

  exportarPdf(): void {
    if (this.exportando) {
      return;
    }
    this.exportando = true;
    this.cdr.detectChanges();

    this.indicadoresService.generarPdf({ ...this.periodoAplicado }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => {
        this.exportando = false;
        this.cdr.detectChanges();
      })
    ).subscribe({
      next: (blob) => {
        const nombreArchivo = `Panel-ServiFarma_${this.periodoAplicado.fechaFin}.pdf`;
        this.descargarBlob(blob, nombreArchivo);
        this.notificarExito('PDF generado correctamente');
      },
      error: (err) => {
        console.error('Error exportando PDF del panel gerencial:', err);
        const mensaje = err instanceof Error ? err.message : 'No se pudo generar el PDF. Inténtalo nuevamente.';
        Swal.fire('No se pudo generar el PDF', mensaje, 'error');
      }
    });
  }

  private descargarBlob(blob: Blob, nombreArchivo: string): void {
    const url = URL.createObjectURL(blob);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = nombreArchivo;
    document.body.appendChild(enlace);
    enlace.click();
    document.body.removeChild(enlace);
    URL.revokeObjectURL(url);
  }

  private notificarExito(mensaje: string): void {
    Swal.fire({
      toast: true,
      position: 'top-end',
      icon: 'success',
      title: mensaje,
      showConfirmButton: false,
      timer: 2500,
      timerProgressBar: true
    });
  }

  // ============================================================
  // Fechas (locales, como en Estadísticas)
  // ============================================================

  private formatDate(date: Date): string {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }

  private parseLocalDate(fecha: string): Date {
    if (!fecha) { return new Date(); }
    const [anio, mes, dia] = fecha.split('T')[0].split('-').map(Number);
    return new Date(anio, (mes || 1) - 1, dia || 1);
  }

  humanizeDate(fecha: string): string {
    if (!fecha) { return '—'; }
    const dateObj = this.parseLocalDate(fecha);
    const dias = ['Domingo', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
    return `${dias[dateObj.getDay()].toLowerCase()} ${dateObj.getDate()} de ${MESES[dateObj.getMonth()]} de ${dateObj.getFullYear()}`;
  }
}
