import { Component, OnInit, OnDestroy, ChangeDetectorRef, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { BaseChartDirective } from 'ng2-charts';
import { ChartConfiguration, ChartData, ChartType } from 'chart.js';
import { firstValueFrom, Subject } from 'rxjs';
import { finalize, takeUntil } from 'rxjs/operators';
import { AnalisisEstadisticas, EstadisticaService } from '../../../core/services/estadistica';
import { ReporteService } from '../../../core/services/reporte';
import Swal from 'sweetalert2';

interface ResumenInterpretacion {
  mejorPeriodo: string;
  mejorPeriodoTotal: number;
  peorPeriodo: string;
  peorPeriodoTotal: number;
  horaPico: string;
  horaPicoTotal: number;
  diaSemanaFuerte: string;
  diaSemanaFuerteTotal: number;
  medioPagoPrincipal: string;
  medioPagoPrincipalPct: number;
  productoTop: string;
  productoTopUnidades: number;
  categoriaTop: string;
  categoriaTopTotal: number;
  vendedorTop: string;
  vendedorTopTotal: number;
  promedioPorPeriodo: number;
  diasConVentas: number;
  tendenciaTexto: string;
}

type FiltroActivo = 'hoy' | 'semana' | 'mes' | 'trimestre' | '12meses' | 'personalizado';

const COLOR_PRIMARIO = '#0d9488';
const COLOR_PRIMARIO_CLARO = '#2dd4bf';
const COLOR_PRIMARIO_OSCURO = '#0f766e';
const COLOR_NAVY = '#1a1a2e';
const COLOR_ALERTA = '#f59e0b';
const PALETA_PIE = ['#0d9488', '#3b82f6', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899'];
const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

@Component({
  selector: 'app-dashboard-estadisticas',
  standalone: true,
  imports: [CommonModule, FormsModule, BaseChartDirective],
  templateUrl: './dashboard.html',
  styleUrls: ['./dashboard.css']
})
export class DashboardEstadisticasComponent implements OnInit, OnDestroy {
  @ViewChild('barChartRef') barChartRef!: BaseChartDirective;
  @ViewChild('pieChartRef') pieChartRef!: BaseChartDirective;
  @ViewChild('lineChartRef') lineChartRef!: BaseChartDirective;
  @ViewChild('operacionesChartRef') operacionesChartRef!: BaseChartDirective;

  private destroy$ = new Subject<void>();
  private cargaCancelada$ = new Subject<void>();
  private idCarga = 0;
  private debounceTimer: ReturnType<typeof setTimeout> | null = null;

  fechaInicio: string = '';
  fechaFin: string = '';
  filtroActivo: FiltroActivo = 'mes';
  cargando: boolean = false;
  exportando: 'actual' | 'hoy' | null = null;
  hayDatos: boolean = false;
  errorCarga: string | null = null;
  analisis: AnalisisEstadisticas | null = null;
  resumen: ResumenInterpretacion | null = null;

  get operacionEnCurso(): boolean {
    return this.cargando || this.exportando !== null;
  }

  get totalVentas(): number {
    return this.analisis?.totalVentas ?? 0;
  }

  get totalDevueltoPeriodo(): number {
    if (!this.analisis) return 0;
    // Diferencia entre lo que el backend calcula como total bruto y el neto
    // El servicio de estadísticas ya resta las devoluciones aprobadas del período
    return 0; // Se calcula mediante la diferencia en el backend
  }

  get totalTransacciones(): number {
    return this.analisis?.totalTransacciones ?? 0;
  }

  get ticketPromedio(): number {
    return this.analisis?.ticketPromedio ?? 0;
  }

  get variacionTotal(): number | null {
    return this.analisis?.variacionTotalVentas ?? null;
  }

  get variacionTransacciones(): number | null {
    return this.analisis?.variacionTransacciones ?? null;
  }

  get variacionTicket(): number | null {
    return this.analisis?.variacionTicketPromedio ?? null;
  }

  get granularidadTexto(): string {
    return this.analisis?.granularidad === 'mes' ? 'mes' : 'día';
  }

  get periodoAnteriorTexto(): string {
    const cantidad = this.analisis?.diasPeriodo ?? 0;
    return `${cantidad} ${cantidad === 1 ? 'día' : 'días'} anteriores`;
  }

  get periodoTitulo(): string {
    switch (this.filtroActivo) {
      case 'hoy':
        return `Hoy: ${this.humanizeDate(this.fechaInicio)}`;
      case 'semana':
        return `Semana del ${this.humanizeDate(this.fechaInicio, true)} al ${this.humanizeDate(this.fechaFin, true)}`;
      case 'mes':
        return `Mes de ${this.humanizeMonth(this.fechaInicio)} de ${this.parseLocalDate(this.fechaInicio).getFullYear()}`;
      case 'trimestre':
        return `Trimestre del ${this.humanizeDate(this.fechaInicio, true)} al ${this.humanizeDate(this.fechaFin, true)}`;
      case '12meses':
        return `Últimos 12 meses (${this.humanizeDate(this.fechaInicio, true)} – ${this.humanizeDate(this.fechaFin, true)})`;
      default:
        return `Del ${this.humanizeDate(this.fechaInicio, true)} al ${this.humanizeDate(this.fechaFin, true)}`;
    }
  }

  public barChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    animation: { duration: 500, easing: 'easeOutQuart' },
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: true, position: 'top', align: 'end', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true } },
      tooltip: {
        backgroundColor: '#0f172a',
        titleColor: '#f8fafc',
        bodyColor: '#f1f5f9',
        padding: 10,
        cornerRadius: 8,
        callbacks: { label: (context: any) => `${context.dataset.label ?? ''}: S/ ${(context.raw ?? 0).toFixed(2)}` }
      }
    },
    scales: {
      y: { beginAtZero: true, ticks: { callback: (value: any) => `S/ ${value}`, color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
      x: { ticks: { color: '#64748b', maxRotation: 45, minRotation: 0 }, grid: { display: false } }
    }
  };
  public barChartType: ChartType = 'bar';
  public barChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public operacionesChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    animation: { duration: 500, easing: 'easeOutQuart' },
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: true, position: 'top', align: 'end', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true } },
      tooltip: {
        backgroundColor: '#0f172a',
        bodyColor: '#f1f5f9',
        padding: 10,
        cornerRadius: 8,
        callbacks: {
          label: (context: any) => context.dataset.yAxisID === 'y1'
            ? `Ticket promedio: S/ ${(context.raw ?? 0).toFixed(2)}`
            : `Transacciones: ${context.raw ?? 0}`
        }
      }
    },
    scales: {
      y: { beginAtZero: true, position: 'left', ticks: { color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
      y1: { beginAtZero: true, position: 'right', ticks: { callback: (value: any) => `S/ ${value}`, color: '#b45309' }, grid: { drawOnChartArea: false } },
      x: { ticks: { color: '#64748b', maxRotation: 45, minRotation: 0 }, grid: { display: false } }
    }
  };
  public operacionesChartType: ChartType = 'bar';
  public operacionesChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public pieChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '55%',
    plugins: {
      legend: { position: 'right', labels: { color: '#1e293b', font: { weight: 'bold', size: 11 }, boxWidth: 12, usePointStyle: true, padding: 12 } },
      tooltip: {
        backgroundColor: '#0f172a',
        bodyColor: '#f1f5f9',
        padding: 10,
        cornerRadius: 8,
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
  public pieChartType: ChartType = 'doughnut';
  public pieChartData: ChartData<'doughnut'> = { labels: [], datasets: [] };

  public lineChartOptions: any = {
    responsive: true,
    maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: false },
      tooltip: { backgroundColor: '#0f172a', bodyColor: '#f1f5f9', callbacks: { label: (context: any) => `Ventas: S/ ${(context.raw ?? 0).toFixed(2)}` } }
    },
    scales: {
      y: { beginAtZero: true, ticks: { callback: (value: any) => `S/ ${value}`, color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
      x: { ticks: { color: '#64748b' }, grid: { display: false } }
    },
    elements: { line: { tension: 0.35, borderWidth: 2.5 }, point: { radius: 3, hoverRadius: 6 } }
  };
  public lineChartType: ChartType = 'line';
  public lineChartData: ChartData<'line'> = { labels: [], datasets: [] };

  public semanaChartOptions: any = this.crearOpcionesMoney(false);
  public semanaChartType: ChartType = 'bar';
  public semanaChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public productoChartOptions: any = this.crearOpcionesUnidades();
  public productoChartType: ChartType = 'bar';
  public productoChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public categoriaChartOptions: any = this.crearOpcionesMoney(true);
  public categoriaChartType: ChartType = 'bar';
  public categoriaChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  public vendedorChartOptions: any = this.crearOpcionesMoney(true);
  public vendedorChartType: ChartType = 'bar';
  public vendedorChartData: ChartData<'bar'> = { labels: [], datasets: [] };

  constructor(
    private estadisticaService: EstadisticaService,
    private reporteService: ReporteService,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    this.establecerFechasPorDefecto();
    this.cargarDatos();
  }

  ngOnDestroy(): void {
    if (this.debounceTimer) { clearTimeout(this.debounceTimer); }
    this.cargaCancelada$.next();
    this.cargaCancelada$.complete();
    this.destroy$.next();
    this.destroy$.complete();
  }

  private crearOpcionesMoney(horizontal: boolean): any {
    return {
      responsive: true,
      maintainAspectRatio: false,
      indexAxis: horizontal ? 'y' : 'x',
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0f172a',
          bodyColor: '#f1f5f9',
          callbacks: { label: (context: any) => `Facturación: S/ ${(context.raw ?? 0).toFixed(2)}` }
        }
      },
      scales: horizontal
        ? {
            x: { beginAtZero: true, ticks: { callback: (value: any) => `S/ ${value}`, color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
            y: { ticks: { color: '#475569', font: { size: 11 } }, grid: { display: false } }
          }
        : {
            y: { beginAtZero: true, ticks: { callback: (value: any) => `S/ ${value}`, color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
            x: { ticks: { color: '#64748b' }, grid: { display: false } }
          }
    };
  }

  private crearOpcionesUnidades(): any {
    return {
      responsive: true,
      maintainAspectRatio: false,
      indexAxis: 'y',
      plugins: {
        legend: { display: false },
        tooltip: {
          backgroundColor: '#0f172a',
          bodyColor: '#f1f5f9',
          callbacks: { label: (context: any) => `Unidades: ${context.raw ?? 0}` }
        }
      },
      scales: {
        x: { beginAtZero: true, ticks: { color: '#64748b' }, grid: { color: 'rgba(15,23,42,0.06)' } },
        y: { ticks: { color: '#475569', font: { size: 11 } }, grid: { display: false } }
      }
    };
  }

  establecerFechasPorDefecto(): void {
    const hoy = new Date();
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth(), 1));
    this.fechaFin = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth() + 1, 0));
  }

  private formatDate(date: Date): string {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }

  private parseLocalDate(fecha: string): Date {
    if (!fecha) { return new Date(); }
    const [anio, mes, dia] = fecha.split('T')[0].split('-').map(Number);
    return new Date(anio, (mes || 1) - 1, dia || 1);
  }

  humanizeDate(fecha: string, soloDia: boolean = false): string {
    if (!fecha) { return '—'; }
    const dateObj = this.parseLocalDate(fecha);
    const dias = ['Domingo', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
    const dia = dateObj.getDate();
    const mes = MESES[dateObj.getMonth()];
    const anio = dateObj.getFullYear();
    const texto = soloDia ? `${dias[dateObj.getDay()]} ${dia} de ${mes}` : `${dias[dateObj.getDay()]}, ${dia} de ${mes} de ${anio}`;
    return texto;
  }

  humanizeMonth(fecha: string): string {
    if (!fecha) { return '—'; }
    const nombre = MESES[this.parseLocalDate(fecha).getMonth()];
    return nombre.charAt(0).toUpperCase() + nombre.slice(1);
  }

  private etiquetaPeriodo(periodo: string): string {
    if (!periodo) { return ''; }
    if (this.analisis?.granularidad === 'mes') {
      const [anio, mes] = periodo.split('-').map(Number);
      const nombre = MESES[(mes || 1) - 1];
      return `${nombre.charAt(0).toUpperCase() + nombre.slice(1)} ${anio}`;
    }
    return this.humanizeDate(periodo, true);
  }

  onFechaCambiada(): void {
    this.filtroActivo = 'personalizado';
    if (this.debounceTimer) { clearTimeout(this.debounceTimer); }
    this.debounceTimer = setTimeout(() => {
      if (this.fechaInicio && this.fechaFin) { this.aplicarFiltroPersonalizado(); }
    }, 450);
  }

  aplicarFiltroHoy(): void {
    const hoy = new Date();
    this.fechaInicio = this.formatDate(hoy);
    this.fechaFin = this.fechaInicio;
    this.filtroActivo = 'hoy';
    this.cargarDatos();
  }

  aplicarFiltroSemana(): void {
    const hoy = new Date();
    const dia = hoy.getDay();
    const diff = hoy.getDate() - dia + (dia === 0 ? -6 : 1);
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth(), diff));
    this.fechaFin = this.formatDate(new Date(hoy.getFullYear(), hoy.getMonth(), diff + 6));
    this.filtroActivo = 'semana';
    this.cargarDatos();
  }

  aplicarFiltroMes(): void {
    this.establecerFechasPorDefecto();
    this.filtroActivo = 'mes';
    this.cargarDatos();
  }

  aplicarFiltroTrimestre(): void {
    const hoy = new Date();
    const mesInicio = Math.floor(hoy.getMonth() / 3) * 3;
    this.fechaInicio = this.formatDate(new Date(hoy.getFullYear(), mesInicio, 1));
    this.fechaFin = this.formatDate(new Date(hoy.getFullYear(), mesInicio + 3, 0));
    this.filtroActivo = 'trimestre';
    this.cargarDatos();
  }

  aplicarFiltro12Meses(): void {
    const hoy = new Date();
    const inicio = new Date(hoy.getFullYear(), hoy.getMonth() - 11, 1);
    this.fechaInicio = this.formatDate(inicio);
    this.fechaFin = this.formatDate(hoy);
    this.filtroActivo = '12meses';
    this.cargarDatos();
  }

  aplicarFiltroPersonalizado(): void {
    if (!this.fechaInicio || !this.fechaFin) {
      Swal.fire('Advertencia', 'Selecciona ambas fechas', 'warning');
      return;
    }
    if (this.parseLocalDate(this.fechaInicio) > this.parseLocalDate(this.fechaFin)) {
      Swal.fire('Advertencia', 'La fecha de inicio no puede ser mayor a la fecha fin', 'warning');
      return;
    }
    this.filtroActivo = 'personalizado';
    this.cargarDatos();
  }

  cargarDatos(): Promise<void> {
    const id = ++this.idCarga;
    this.cargaCancelada$.next();

    if (!this.fechaInicio || !this.fechaFin) {
      Swal.fire('Error', 'Rango de fechas inválido', 'error');
      return Promise.resolve();
    }

    this.cargando = true;
    this.errorCarga = null;
    this.cdr.detectChanges();

    return new Promise<void>((resolve) => {
      this.estadisticaService.obtenerAnalisis(this.fechaInicio, this.fechaFin)
        .pipe(
          takeUntil(this.destroy$),
          takeUntil(this.cargaCancelada$),
          finalize(() => { if (id !== this.idCarga) { resolve(); } })
        )
        .subscribe({
          next: (data) => {
            if (id !== this.idCarga) { resolve(); return; }
            this.aplicarAnalisis(data);
            this.finalizarCarga(id);
            resolve();
          },
          error: (err) => {
            if (id !== this.idCarga) { resolve(); return; }
            console.error('Error al cargar el análisis de estadísticas:', err);
            this.analisis = null;
            this.resumen = null;
            this.hayDatos = false;
            const detalle = err instanceof Error && err.message ? ` ${err.message}` : '';
            this.errorCarga = `Ocurrió un problema cargando las estadísticas.${detalle}`;
            this.limpiarGraficos();
            this.finalizarCarga(id);
            resolve();
          }
        });
    });
  }

  private finalizarCarga(id: number): void {
    if (id !== this.idCarga) { return; }
    this.cargando = false;
    this.cdr.detectChanges();
  }

  private aplicarAnalisis(data: AnalisisEstadisticas): void {
    this.analisis = data;
    this.hayDatos = data.totalTransacciones > 0 ||
      (data.serieVentas?.length ?? 0) > 0 ||
      (data.ventasPorHora?.length ?? 0) > 0 ||
      (data.distribucionMediosPago?.length ?? 0) > 0;
    this.actualizarGraficos();
    this.calcularInterpretacion();
    this.cdr.detectChanges();
  }

  private actualizarGraficos(): void {
    const serie = this.analisis?.serieVentas ?? [];
    const etiquetas = serie.map(item => this.etiquetaPeriodo(item.periodo));
    const promedio = serie.length > 0 ? serie.reduce((sum, item) => sum + item.total, 0) / serie.length : 0;

    this.barChartData = {
      labels: etiquetas.length > 0 ? etiquetas : ['Sin datos'],
      datasets: [
        {
          label: `Ventas por ${this.granularidadTexto}`,
          data: serie.length > 0 ? serie.map(item => item.total) : [0],
          backgroundColor: COLOR_PRIMARIO,
          hoverBackgroundColor: COLOR_PRIMARIO_OSCURO,
          borderRadius: 5,
          borderSkipped: false,
          barPercentage: 0.65
        },
        {
          label: 'Promedio',
          type: 'line',
          data: serie.length > 0 ? serie.map(() => promedio) : [0],
          borderColor: COLOR_ALERTA,
          borderDash: [6, 4],
          borderWidth: 2,
          pointRadius: 0,
          fill: false
        } as any
      ]
    };

    this.operacionesChartData = {
      labels: etiquetas.length > 0 ? etiquetas : ['Sin datos'],
      datasets: [
        {
          label: 'Transacciones',
          data: serie.length > 0 ? serie.map(item => item.transacciones) : [0],
          backgroundColor: '#93c5fd',
          borderRadius: 5,
          yAxisID: 'y'
        },
        {
          label: 'Ticket promedio',
          type: 'line',
          data: serie.length > 0 ? serie.map(item => item.ticketPromedio) : [0],
          borderColor: COLOR_ALERTA,
          backgroundColor: COLOR_ALERTA,
          yAxisID: 'y1',
          tension: 0.35,
          pointRadius: 2
        } as any
      ]
    };

    const medios = this.analisis?.distribucionMediosPago ?? [];
    this.pieChartData = {
      labels: medios.length > 0 ? medios.map(item => item.medioPago) : ['Sin datos'],
      datasets: [{
        data: medios.length > 0 ? medios.map(item => item.total) : [0],
        backgroundColor: medios.length > 0 ? medios.map((_, i) => PALETA_PIE[i % PALETA_PIE.length]) : ['#e2e8f0'],
        borderWidth: 3,
        borderColor: '#ffffff',
        hoverOffset: 8
      }]
    };

    const horas = this.analisis?.ventasPorHora ?? [];
    this.lineChartData = {
      labels: horas.length > 0 ? horas.map(item => `${item.etiqueta}:00`) : ['Sin datos'],
      datasets: [{
        label: 'Ventas por hora',
        data: horas.length > 0 ? horas.map(item => item.total) : [0],
        borderColor: COLOR_PRIMARIO,
        backgroundColor: 'rgba(13,148,136,0.18)',
        pointBackgroundColor: COLOR_PRIMARIO,
        pointBorderColor: '#ffffff',
        pointBorderWidth: 2,
        fill: true,
        tension: 0.35
      }]
    };

    const dias = this.analisis?.ventasPorDiaSemana ?? [];
    this.semanaChartData = {
      labels: dias.length > 0 ? dias.map(item => item.etiqueta) : ['Sin datos'],
      datasets: [{
        label: 'Ventas',
        data: dias.length > 0 ? dias.map(item => item.total) : [0],
        backgroundColor: COLOR_PRIMARIO_CLARO,
        borderColor: COLOR_PRIMARIO,
        borderWidth: 1,
        borderRadius: 5
      }]
    };

    const productos = this.analisis?.topProductos ?? [];
    this.productoChartData = {
      labels: productos.length > 0 ? productos.map(item => this.cortarTexto(item.nombre, 26)) : ['Sin datos'],
      datasets: [{
        label: 'Unidades',
        data: productos.length > 0 ? productos.map(item => item.cantidad) : [0],
        backgroundColor: '#3b82f6',
        borderRadius: 5
      }]
    };

    const categorias = this.analisis?.topCategorias ?? [];
    this.categoriaChartData = {
      labels: categorias.length > 0 ? categorias.map(item => this.cortarTexto(item.nombre, 24)) : ['Sin datos'],
      datasets: [{
        label: 'Facturación',
        data: categorias.length > 0 ? categorias.map(item => item.totalFacturado) : [0],
        backgroundColor: '#8b5cf6',
        borderRadius: 5
      }]
    };

    const vendedores = this.analisis?.ventasPorVendedor ?? [];
    this.vendedorChartData = {
      labels: vendedores.length > 0 ? vendedores.map(item => this.cortarTexto(item.etiqueta, 24)) : ['Sin datos'],
      datasets: [{
        label: 'Facturación',
        data: vendedores.length > 0 ? vendedores.map(item => item.total) : [0],
        backgroundColor: '#f59e0b',
        borderRadius: 5
      }]
    };

    this.barChartRef?.update();
    this.pieChartRef?.update();
    this.lineChartRef?.update();
    this.operacionesChartRef?.update();
    this.cdr.detectChanges();
  }

  private limpiarGraficos(): void {
    this.barChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
    this.operacionesChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }, { data: [0] }] as any };
    this.pieChartData = { labels: ['Sin datos'], datasets: [{ data: [0], backgroundColor: ['#e2e8f0'] }] };
    this.lineChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
    this.semanaChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
    this.productoChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
    this.categoriaChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
    this.vendedorChartData = { labels: ['Sin datos'], datasets: [{ data: [0] }] };
  }

  private calcularInterpretacion(): void {
    const data = this.analisis;
    if (!data) { this.resumen = null; return; }

    const serie = data.serieVentas ?? [];
    const ordenSerie = [...serie].sort((a, b) => b.total - a.total);
    const horas = [...(data.ventasPorHora ?? [])].sort((a, b) => b.total - a.total);
    const dias = [...(data.ventasPorDiaSemana ?? [])].sort((a, b) => b.total - a.total);
    const medios = [...(data.distribucionMediosPago ?? [])].sort((a, b) => b.total - a.total);
    const productos = data.topProductos ?? [];
    const categorias = data.topCategorias ?? [];
    const vendedores = data.ventasPorVendedor ?? [];

    const variacion = data.variacionTotalVentas;
    const tendenciaTexto = variacion === null
      ? 'no hay período anterior comparable con el mismo número de días'
      : variacion >= 0
        ? `las ventas subieron ${Math.abs(variacion).toFixed(1)}% frente al período anterior`
        : `las ventas bajaron ${Math.abs(variacion).toFixed(1)}% frente al período anterior`;

    this.resumen = {
      mejorPeriodo: ordenSerie.length > 0 ? this.etiquetaPeriodo(ordenSerie[0].periodo) : '—',
      mejorPeriodoTotal: ordenSerie.length > 0 ? ordenSerie[0].total : 0,
      peorPeriodo: ordenSerie.length > 0 ? this.etiquetaPeriodo(ordenSerie[ordenSerie.length - 1].periodo) : '—',
      peorPeriodoTotal: ordenSerie.length > 0 ? ordenSerie[ordenSerie.length - 1].total : 0,
      horaPico: horas.length > 0 ? `${horas[0].etiqueta}:00` : '—',
      horaPicoTotal: horas.length > 0 ? horas[0].total : 0,
      diaSemanaFuerte: dias.length > 0 ? dias[0].etiqueta : '—',
      diaSemanaFuerteTotal: dias.length > 0 ? dias[0].total : 0,
      medioPagoPrincipal: medios.length > 0 ? medios[0].medioPago : '—',
      medioPagoPrincipalPct: medios.length > 0 ? medios[0].porcentaje : 0,
      productoTop: productos.length > 0 ? productos[0].nombre : '—',
      productoTopUnidades: productos.length > 0 ? productos[0].cantidad : 0,
      categoriaTop: categorias.length > 0 ? categorias[0].nombre : '—',
      categoriaTopTotal: categorias.length > 0 ? categorias[0].totalFacturado : 0,
      vendedorTop: vendedores.length > 0 ? vendedores[0].etiqueta : '—',
      vendedorTopTotal: vendedores.length > 0 ? vendedores[0].total : 0,
      promedioPorPeriodo: serie.length > 0 ? data.totalVentas / serie.length : 0,
      diasConVentas: serie.filter(item => item.total > 0).length,
      tendenciaTexto
    };
  }

  getVariacionColor(valor: number | null): string {
    if (valor === null) { return 'text-secondary'; }
    return valor >= 0 ? 'text-success' : 'text-danger';
  }

  getVariacionIcono(valor: number | null): string {
    if (valor === null) { return 'bi-dash'; }
    return valor >= 0 ? 'bi-arrow-up' : 'bi-arrow-down';
  }

  getVariacionTexto(valor: number | null): string {
    if (valor === null) { return 'Sin base'; }
    return `${valor >= 0 ? '+' : ''}${valor.toFixed(1)}%`;
  }

  cortarTexto(texto: string, maximo: number): string {
    if (!texto || texto.length <= maximo) { return texto || '—'; }
    return `${texto.slice(0, maximo - 1)}…`;
  }

  async exportarPDF(modo: 'actual' | 'hoy'): Promise<void> {
    if (this.operacionEnCurso) { return; }

    this.exportando = modo;
    this.cdr.detectChanges();

    const filtroPrevio = { inicio: this.fechaInicio, fin: this.fechaFin, activo: this.filtroActivo };
    const esReporteDeHoy = modo === 'hoy';

    try {
      if (esReporteDeHoy) {
        const hoyStr = this.formatDate(new Date());
        if (this.fechaInicio !== hoyStr || this.fechaFin !== hoyStr) {
          this.fechaInicio = hoyStr;
          this.fechaFin = hoyStr;
          this.filtroActivo = 'hoy';
          await this.cargarDatos();
        }
      }

      if (!this.hayDatos) {
        Swal.fire('Sin datos', 'No hay información para generar el reporte en el período seleccionado.', 'info');
        return;
      }

      const blob = await firstValueFrom(
        this.reporteService.exportarAnalisisEstadisticasPdf(this.fechaInicio, this.fechaFin)
          .pipe(takeUntil(this.destroy$))
      );
      const nombreArchivo = esReporteDeHoy
        ? `Estadisticas_Hoy_${this.fechaInicio}.pdf`
        : `Estadisticas_${this.fechaInicio}_al_${this.fechaFin}.pdf`;
      this.descargarBlob(blob, nombreArchivo);
      this.notificarExito('PDF generado correctamente');
    } catch (err) {
      console.error('Error exportando PDF:', err);
      Swal.fire('Error', 'No se pudo generar el PDF. Intenta nuevamente.', 'error');
    } finally {
      if (esReporteDeHoy && (filtroPrevio.inicio !== this.fechaInicio || filtroPrevio.fin !== this.fechaFin)) {
        this.fechaInicio = filtroPrevio.inicio;
        this.fechaFin = filtroPrevio.fin;
        this.filtroActivo = filtroPrevio.activo;
        await this.cargarDatos();
      }
      this.exportando = null;
      this.cdr.detectChanges();
    }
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
}
