import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { BaseChartDirective } from 'ng2-charts';
import { ChartConfiguration, ChartData, Plugin } from 'chart.js';
import { Subscription } from 'rxjs';
import { ReporteService } from '../../../../core/services/reporte';
import {
  ProductoMargen,
  ReporteRentabilidad,
  RentabilidadCategoria
} from '../../../../core/models/rentabilidad.model';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../../core/components/leyenda-estados/leyenda-estados';

type RangoRapidos = 'hoy' | 'semana' | 'mes' | 'trimestre' | '12meses' | 'personalizado';
type DetalleMargen = 'mejores' | 'peores';
type FormatoExportacion = 'excel' | 'pdf' | 'csv';

function formatoCorto(valor: number): string {
  const signo = valor < 0 ? '-' : '';
  const absoluto = Math.abs(valor || 0);
  if (absoluto >= 1000000) {
    return `${signo}S/ ${(absoluto / 1000000).toFixed(1)}m`;
  }
  if (absoluto >= 1000) {
    return `${signo}S/ ${(absoluto / 1000).toFixed(1)}k`;
  }
  return `${signo}S/ ${absoluto.toFixed(0)}`;
}

const pluginValoresMargen: Plugin<'bar'> = {
  id: 'valoresMargen',
  afterDatasetsDraw(chart) {
    const barras = chart.getDatasetMeta(0).data as Array<{ x: number; y: number }>;
    const datos = chart.data.datasets[0].data as number[];
    const contexto = chart.ctx;
    contexto.save();
    contexto.font = '600 10px sans-serif';
    contexto.textBaseline = 'middle';
    barras.forEach((barra, indice) => {
      const valor = Number(datos[indice] ?? 0);
      contexto.fillStyle = valor < 0 ? '#991b1b' : '#166534';
      contexto.textAlign = valor < 0 ? 'right' : 'left';
      contexto.fillText(formatoCorto(valor), barra.x + (valor < 0 ? -6 : 6), barra.y);
    });
    contexto.restore();
  }
};

@Component({
  selector: 'app-rentabilidad',
  standalone: true,
  imports: [CommonModule, FormsModule, BaseChartDirective, LeyendaEstadosComponent],
  templateUrl: './rentabilidad.html',
  styleUrls: ['./rentabilidad.css']
})
export class RentabilidadComponent implements OnInit, OnDestroy {

  readonly leyendaMargen: LeyendaItem[] = [
    crearLeyenda('Ganancia', 'exito', 'Margen positivo: ingresos mayores a costos'),
    crearLeyenda('Pérdida', 'peligro', 'Margen negativo: los costos superan los ingresos')
  ];

  private peticionReporte?: Subscription;
  private peticionExportacion?: Subscription;

  fechaInicio = '';
  fechaFin = '';
  rangoActivo: RangoRapidos = 'mes';
  cargando = false;
  rentabilidad: ReporteRentabilidad | null = null;
  error = '';
  mensaje = '';
  exportando: FormatoExportacion | null = null;

  detalleTab: DetalleMargen = 'mejores';
  readonly filasSkeleton = [1, 2, 3, 4, 5];

  lineChartType: 'line' = 'line';
  lineChartData: ChartData<'line'> = {
    labels: [],
    datasets: [
      {
        data: [],
        label: 'Ingresos',
        borderColor: '#0d9488',
        backgroundColor: 'rgba(13, 148, 136, 0.12)',
        pointBackgroundColor: '#0d9488',
        pointRadius: 2,
        tension: 0.35,
        fill: true
      },
      {
        data: [],
        label: 'Costos',
        borderColor: '#dc2626',
        backgroundColor: 'rgba(220, 38, 38, 0.08)',
        pointBackgroundColor: '#dc2626',
        pointRadius: 2,
        tension: 0.35,
        fill: true
      }
    ]
  };
  lineChartOptions: ChartConfiguration<'line'>['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { position: 'bottom', labels: { boxWidth: 10, usePointStyle: true, color: '#475569' } },
      tooltip: {
        callbacks: {
          label: (context) => ` ${context.dataset.label}: S/ ${Number(context.raw ?? 0).toFixed(2)}`
        }
      }
    },
    scales: {
      x: { grid: { display: false }, ticks: { color: '#64748b', maxTicksLimit: 12 } },
      y: {
        beginAtZero: true,
        grid: { color: 'rgba(15,23,42,0.05)' },
        ticks: { color: '#64748b', callback: (valor) => formatoCorto(Number(valor)) }
      }
    }
  };

  barChartType: 'bar' = 'bar';
  barChartData: ChartData<'bar'> = {
    labels: [],
    datasets: [{
      data: [],
      label: 'Margen',
      backgroundColor: [],
      borderRadius: 6,
      barThickness: 16
    }]
  };
  barChartOptions: ChartConfiguration<'bar'>['options'] = {
    indexAxis: 'y',
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: { callbacks: { label: (context) => ` Margen: S/ ${Number(context.raw ?? 0).toFixed(2)}` } }
    },
    scales: {
      x: {
        grid: { color: 'rgba(15,23,42,0.05)' },
        ticks: { color: '#64748b', callback: (valor) => formatoCorto(Number(valor)) }
      },
      y: { grid: { display: false }, ticks: { color: '#475569', font: { size: 11 } } }
    }
  };
  barPlugins = [pluginValoresMargen];

  constructor(
    private reporteService: ReporteService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.establecerFechasPorDefecto();
    this.cargarRentabilidad();
  }

  ngOnDestroy(): void {
    this.peticionReporte?.unsubscribe();
    this.peticionExportacion?.unsubscribe();
  }

  get periodoTexto(): string {
    return `${this.formatearTexto(this.fechaInicio)} — ${this.formatearTexto(this.fechaFin)}`;
  }

  get granularidadTexto(): string {
    return this.rentabilidad?.granularidadSerie === 'mes' ? 'Por mes' : 'Por día';
  }

  get ingresosTotales(): number { return this.rentabilidad?.ingresosTotales ?? 0; }
  get costoVentas(): number { return this.rentabilidad?.costoVentas ?? 0; }
  get mermas(): number { return this.rentabilidad?.mermas ?? 0; }
  get margenBruto(): number { return this.rentabilidad?.margenBruto ?? 0; }
  get margenNeto(): number { return this.rentabilidad?.margenNeto ?? 0; }
  get categorias(): RentabilidadCategoria[] { return this.rentabilidad?.categorias ?? []; }

  get productosDetalle(): ProductoMargen[] {
    const productos = this.detalleTab === 'mejores'
      ? this.rentabilidad?.productosMayorMargen
      : this.rentabilidad?.productosMenorMargen;
    return productos ?? [];
  }

  get sinDatos(): boolean {
    return !!this.rentabilidad && this.categorias.length === 0 && this.ingresosTotales === 0;
  }

  establecerFechasPorDefecto(): void {
    this.aplicarRango('mes', false);
  }

  aplicarRango(rango: Exclude<RangoRapidos, 'personalizado'>, recargar: boolean = true): void {
    this.rangoActivo = rango;
    const hoy = new Date();
    let inicio: Date;

    switch (rango) {
      case 'hoy':
        inicio = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate());
        break;
      case 'semana':
        inicio = this.inicioDeSemana(hoy);
        break;
      case 'mes':
        inicio = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
        break;
      case 'trimestre':
        inicio = new Date(hoy.getFullYear(), Math.floor(hoy.getMonth() / 3) * 3, 1);
        break;
      case '12meses':
      default:
        inicio = new Date(hoy.getFullYear() - 1, hoy.getMonth(), hoy.getDate());
        break;
    }

    this.fechaInicio = this.formatearFecha(inicio);
    this.fechaFin = this.formatearFecha(hoy);
    if (recargar) {
      this.cargarRentabilidad();
    }
  }

  marcarPersonalizado(): void {
    this.rangoActivo = 'personalizado';
  }

  cargarRentabilidad(): void {
    if (!this.validarFiltros()) {
      return;
    }
    this.peticionReporte?.unsubscribe();
    this.cargando = true;
    this.rentabilidad = null;
    this.error = '';
    this.mensaje = '';
    this.cdr.markForCheck();

    this.peticionReporte = this.reporteService.obtenerRentabilidad(this.fechaInicio, this.fechaFin).subscribe({
      next: (reporte) => {
        this.rentabilidad = reporte;
        this.actualizarGraficos();
        this.cargando = false;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.rentabilidad = null;
        this.error = this.mensajeError(err, 'No se pudo cargar la rentabilidad.');
        this.cargando = false;
        this.cdr.markForCheck();
      }
    });
  }

  cambiarDetalle(tab: DetalleMargen): void {
    this.detalleTab = tab;
  }

  claseIcono(valor: number): string {
    return valor < 0 ? 'kpi-icono negativo' : 'kpi-icono positivo';
  }

  claseValor(valor: number): string {
    return valor < 0 ? 'valor-negativo' : 'valor-positivo';
  }

  claseVariacion(valor: number | null | undefined): string {
    if (valor === null || valor === undefined) {
      return 'variacion neutra';
    }
    return valor < 0 ? 'variacion negativa' : 'variacion positiva';
  }

  textoVariacion(valor: number | null | undefined): string {
    if (valor === null || valor === undefined) {
      return 'Sin periodo anterior';
    }
    if (valor === 0) {
      return '0,0% vs. periodo anterior';
    }
    const simbolo = valor > 0 ? '▲' : '▼';
    return `${simbolo} ${Math.abs(valor).toFixed(1)}% vs. periodo anterior`;
  }

  claseMargen(valor: number): string {
    return valor < 0 ? 'badge-margen negativo' : 'badge-margen positivo';
  }

  exportar(formato: FormatoExportacion): void {
    if (!this.validarFiltros() || this.exportando) {
      return;
    }
    this.peticionExportacion?.unsubscribe();
    this.exportando = formato;
    this.error = '';
    this.mensaje = '';
    this.cdr.markForCheck();

    this.peticionExportacion = this.reporteService.exportarRentabilidad(this.fechaInicio, this.fechaFin, formato).subscribe({
      next: (blob) => {
        const extension = formato === 'pdf' ? 'pdf' : (formato === 'csv' ? 'csv' : 'xlsx');
        this.descargarBlob(blob, `rentabilidad_${this.fechaInicio}_${this.fechaFin}.${extension}`);
        this.mensaje = 'El archivo se descargó correctamente.';
        this.exportando = null;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.error = this.mensajeError(err, 'No se pudo exportar el reporte.');
        this.exportando = null;
        this.cdr.markForCheck();
      }
    });
  }

  private actualizarGraficos(): void {
    const serie = this.rentabilidad?.serieTemporal ?? [];
    this.lineChartData = {
      labels: serie.map((punto) => this.etiquetaPeriodo(punto.periodo)),
      datasets: [
        {
          data: serie.map((punto) => punto.ingresos),
          label: 'Ingresos',
          borderColor: '#0d9488',
          backgroundColor: 'rgba(13, 148, 136, 0.12)',
          pointBackgroundColor: '#0d9488',
          pointRadius: 2,
          tension: 0.35,
          fill: true
        },
        {
          data: serie.map((punto) => punto.costos),
          label: 'Costos',
          borderColor: '#dc2626',
          backgroundColor: 'rgba(220, 38, 38, 0.08)',
          pointBackgroundColor: '#dc2626',
          pointRadius: 2,
          tension: 0.35,
          fill: true
        }
      ]
    };

    const categorias = this.categorias;
    this.barChartData = {
      labels: categorias.length ? categorias.map((categoria) => categoria.categoriaNombre) : ['Sin datos'],
      datasets: [{
        data: categorias.length ? categorias.map((categoria) => categoria.margen) : [0],
        label: 'Margen',
        backgroundColor: categorias.length
          ? categorias.map((categoria) => this.colorMargen(categoria.margen))
          : ['#e2e8f0'],
        borderRadius: 6,
        barThickness: 16
      }]
    };
  }

  private colorMargen(valor: number): string {
    return valor < 0 ? 'rgba(220, 38, 38, 0.85)' : 'rgba(22, 163, 74, 0.85)';
  }

  private etiquetaPeriodo(periodo: string): string {
    const partes = periodo.split('-');
    if (partes.length === 3) {
      return `${partes[2]}/${partes[1]}`;
    }
    if (partes.length === 2) {
      return `${partes[1]}/${partes[0].slice(2)}`;
    }
    return periodo;
  }

  private validarFiltros(): boolean {
    if (!this.fechaInicio || !this.fechaFin) {
      this.error = 'Selecciona la fecha de inicio y la fecha de fin.';
      return false;
    }
    if (this.fechaInicio > this.fechaFin) {
      this.error = 'La fecha de inicio no puede ser posterior a la fecha de fin.';
      return false;
    }
    this.error = '';
    return true;
  }

  private inicioDeSemana(fecha: Date): Date {
    const dia = fecha.getDay();
    const diferencia = fecha.getDate() - dia + (dia === 0 ? -6 : 1);
    return new Date(fecha.getFullYear(), fecha.getMonth(), diferencia);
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

  private formatearFecha(fecha: Date): string {
    const anio = fecha.getFullYear();
    const mes = String(fecha.getMonth() + 1).padStart(2, '0');
    const dia = String(fecha.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }

  private formatearTexto(fecha: string): string {
    const partes = fecha.split('-');
    return partes.length === 3 ? `${partes[2]}/${partes[1]}/${partes[0]}` : (fecha || '—');
  }

  private mensajeError(error: unknown, porDefecto: string): string {
    return error instanceof Error && error.message ? error.message : porDefecto;
  }
}
