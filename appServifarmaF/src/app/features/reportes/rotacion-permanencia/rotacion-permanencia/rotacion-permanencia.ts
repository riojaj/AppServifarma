import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { BaseChartDirective } from 'ng2-charts';
import { ChartConfiguration, ChartData } from 'chart.js';
import { Subscription } from 'rxjs';
import { Categoria } from '../../../../core/models/categoria.model';
import {
  ItemRotacion,
  ReporteRotacionPermanencia,
  ResumenRotacion
} from '../../../../core/models/rotacion-permanencia.model';
import { CategoriaService } from '../../../../core/services/categoria';
import { ReporteService } from '../../../../core/services/reporte';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../../core/components/searchable-select/searchable-select';

type TablaRotacion = 'productos' | 'lotes';
type RangoRapidos = 'hoy' | 'semana' | 'mes' | 'trimestre' | '12meses' | 'personalizado';
type CampoOrden = keyof Pick<ItemRotacion,
  'productoNombre' | 'lote' | 'categoriaNombre' | 'unidadesVendidas' |
  'unidadesPorDia' | 'diasAlmacenado' | 'diasSinVentas' | 'rotacion' | 'fechaIngreso'>;

const RESUMEN_VACIO: ResumenRotacion = {
  totalProductos: 0,
  totalLotes: 0,
  productosAlta: 0,
  productosMedia: 0,
  productosBaja: 0,
  lotesAlta: 0,
  lotesMedia: 0,
  lotesBaja: 0,
  unidadesVendidasProductos: 0,
  unidadesVendidasLotes: 0
};

@Component({
  selector: 'app-rotacion-permanencia',
  standalone: true,
  imports: [CommonModule, FormsModule, BaseChartDirective, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './rotacion-permanencia.html',
  styleUrls: ['./rotacion-permanencia.css']
})
export class RotacionPermanenciaComponent implements OnInit, OnDestroy {

  readonly leyendaRotacion: LeyendaItem[] = [
    crearLeyenda('Alta', 'exito', 'Venta rápida; el stock se renueva pronto'),
    crearLeyenda('Media', 'alerta', 'Rotación moderada'),
    crearLeyenda('Baja', 'peligro', 'Poca salida; riesgo de vencimiento o inmovilización')
  ];

  private peticionCategorias?: Subscription;
  private peticionReporte?: Subscription;
  private peticionGrafico?: Subscription;
  private peticionExportacion?: Subscription;
  private temporizadorGrafico?: number;

  fechaInicio = '';
  fechaFin = '';
  categoriaId: number | null = null;
  categorias: Categoria[] = [];
  rangoActivo: RangoRapidos = '12meses';

  reporte: ReporteRotacionPermanencia | null = null;
  private graficoReporte: ReporteRotacionPermanencia | null = null;

  cargando = false;
  cargandoGraficos = false;
  datosListos = false;
  mostrarGraficos = false;
  exportando: 'pdf' | 'excel' | null = null;
  error = '';
  mensaje = '';
  busqueda = '';
  tab: TablaRotacion = 'productos';

  readonly tamanoPagina = 10;
  readonly filasSkeleton = [1, 2, 3, 4, 5, 6, 7];
  pagina = 0;
  orden = 'productoNombre,asc';

  doughnutChartType: 'doughnut' = 'doughnut';
  doughnutChartData: ChartData<'doughnut'> = {
    labels: ['Alta', 'Media', 'Baja'],
    datasets: [{ data: [0, 0, 0], backgroundColor: ['#16a34a', '#f59e0b', '#dc2626'], borderWidth: 0 }]
  };
  doughnutChartOptions: ChartConfiguration<'doughnut'>['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '68%',
    plugins: {
      legend: { position: 'bottom', labels: { boxWidth: 10, usePointStyle: true, color: '#475569' } },
      tooltip: {
        callbacks: {
          label: (context) => {
            const total = (context.dataset.data as number[]).reduce((suma, valor) => suma + Number(valor), 0);
            const valor = Number(context.raw ?? 0);
            return ` ${context.label}: ${valor} (${this.porcentaje(valor, total)}%)`;
          }
        }
      }
    }
  };

  barChartType: 'bar' = 'bar';
  barChartData: ChartData<'bar'> = {
    labels: [],
    datasets: [{ data: [], label: 'Días sin ventas', backgroundColor: [], borderRadius: 6, barThickness: 14 }]
  };
  barChartOptions: ChartConfiguration<'bar'>['options'] = {
    indexAxis: 'y',
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: { callbacks: { label: (context) => ` ${context.raw} días sin ventas` } }
    },
    scales: {
      x: { beginAtZero: true, grid: { color: 'rgba(15,23,42,0.05)' }, ticks: { color: '#64748b' } },
      y: { grid: { display: false }, ticks: { color: '#475569', font: { size: 11 } } }
    }
  };

  constructor(
    private reporteService: ReporteService,
    private categoriaService: CategoriaService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.establecerFechasPorDefecto();
    this.cargarCategorias();
    this.cargarReporte();
  }

  ngOnDestroy(): void {
    this.peticionCategorias?.unsubscribe();
    this.peticionReporte?.unsubscribe();
    this.peticionGrafico?.unsubscribe();
    this.peticionExportacion?.unsubscribe();
    if (this.temporizadorGrafico !== undefined) {
      window.clearTimeout(this.temporizadorGrafico);
    }
  }

  get resumen(): ResumenRotacion {
    return this.reporte?.resumen ?? RESUMEN_VACIO;
  }

  get items(): ItemRotacion[] {
    return (this.reporte?.[this.tab] ?? []).filter((item) => this.coincideBusqueda(item));
  }

  get totalRegistros(): number {
    return this.tab === 'productos' ? this.resumen.totalProductos : this.resumen.totalLotes;
  }

  get numeroPaginas(): number {
    if (!this.reporte) {
      return 1;
    }
    return Math.max(1, this.tab === 'productos'
      ? this.reporte.totalPaginasProductos
      : this.reporte.totalPaginasLotes);
  }

  get paginaActual(): number {
    return (this.reporte?.pagina ?? this.pagina) + 1;
  }

  get sinDatos(): boolean {
    return !!this.reporte && this.totalRegistros === 0;
  }

  get maxDiasAlmacenado(): number {
    return this.items.reduce((maximo, item) => Math.max(maximo, item.diasAlmacenado ?? 0), 1);
  }

  get periodoTexto(): string {
    return `${this.formatearTexto(this.fechaInicio)} — ${this.formatearTexto(this.fechaFin)}`;
  }

  get categoriaTexto(): string {
    return this.categorias.find((categoria) => categoria.id === this.categoriaId)?.nombre ?? 'Todas las categorías';
  }

  get conteoAlta(): number {
    return this.tab === 'productos' ? this.resumen.productosAlta : this.resumen.lotesAlta;
  }

  get conteoMedia(): number {
    return this.tab === 'productos' ? this.resumen.productosMedia : this.resumen.lotesMedia;
  }

  get conteoBaja(): number {
    return this.tab === 'productos' ? this.resumen.productosBaja : this.resumen.lotesBaja;
  }

  establecerFechasPorDefecto(): void {
    const hoy = new Date();
    const inicio = new Date(hoy.getFullYear() - 1, hoy.getMonth(), hoy.getDate());
    this.fechaInicio = this.formatearFecha(inicio);
    this.fechaFin = this.formatearFecha(hoy);
    this.rangoActivo = '12meses';
  }

  aplicarRango(rango: Exclude<RangoRapidos, 'personalizado'>): void {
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
    this.pagina = 0;
    this.cargarReporte();
  }

  marcarPersonalizado(): void {
    this.rangoActivo = 'personalizado';
  }

  cargarCategorias(): void {
    this.peticionCategorias?.unsubscribe();
    this.peticionCategorias = this.categoriaService.listar().subscribe({
      next: (categorias) => {
        this.categorias = categorias;
        this.cdr.markForCheck();
      },
      error: () => {
        this.error = 'No se pudieron cargar las categorías. Puedes generar el reporte sin este filtro.';
        this.cdr.markForCheck();
      }
    });
  }

  cargarReporte(): void {
    if (!this.validarFiltros()) {
      return;
    }
    this.peticionReporte?.unsubscribe();
    this.peticionGrafico?.unsubscribe();
    if (this.temporizadorGrafico !== undefined) {
      window.clearTimeout(this.temporizadorGrafico);
      this.temporizadorGrafico = undefined;
    }
    this.cargando = true;
    this.datosListos = false;
    this.mostrarGraficos = false;
    this.error = '';
    this.mensaje = '';
    this.cdr.markForCheck();

    this.peticionReporte = this.reporteService.obtenerRotacionPermanencia(
      this.fechaInicio,
      this.fechaFin,
      this.categoriaId,
      this.pagina,
      this.tamanoPagina,
      this.orden
    ).subscribe({
      next: (reporte) => {
        this.reporte = reporte;
        this.pagina = reporte.pagina ?? 0;
        this.cargando = false;
        this.datosListos = true;
        this.programarGraficos();
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.reporte = null;
        this.graficoReporte = null;
        this.datosListos = false;
        this.mostrarGraficos = false;
        this.error = this.mensajeError(err, 'No se pudo cargar el reporte de rotación y permanencia.');
        this.cargando = false;
        this.cdr.markForCheck();
      }
    });
  }

  aplicarFiltros(): void {
    this.pagina = 0;
    this.cargarReporte();
  }

  cambiarTab(tab: TablaRotacion): void {
    this.tab = tab;
    this.busqueda = '';
    this.error = '';
    this.mensaje = '';
    this.actualizarGraficos();
  }

  ordenar(campo: CampoOrden): void {
    const [campoActual, direccionActual] = this.orden.split(',');
    const ascendente = campoActual === campo ? direccionActual !== 'desc' : true;
    this.orden = `${campo},${ascendente ? 'asc' : 'desc'}`;
    this.pagina = 0;
    this.cargarReporte();
  }

  simboloOrden(campo: CampoOrden): string {
    const [campoActual, direccionActual] = this.orden.split(',');
    if (campoActual !== campo) {
      return '↕';
    }
    return direccionActual === 'desc' ? '▼' : '▲';
  }

  paginaAnterior(): void {
    if (this.pagina > 0) {
      this.pagina--;
      this.cargarReporte();
    }
  }

  paginaSiguiente(): void {
    if (this.pagina + 1 < this.numeroPaginas) {
      this.pagina++;
      this.cargarReporte();
    }
  }

  irAPagina(pagina: number): void {
    const destino = pagina - 1;
    if (destino >= 0 && destino < this.numeroPaginas && destino !== this.pagina) {
      this.pagina = destino;
      this.cargarReporte();
    }
  }

  paginasDisponibles(): number[] {
    const total = this.numeroPaginas;
    const inicio = Math.max(0, Math.min(this.pagina - 2, total - 5));
    const fin = Math.min(total, inicio + 5);
    return Array.from({ length: Math.max(0, fin - inicio) }, (_, indice) => inicio + indice + 1);
  }

  claseRotacion(rotacion: string): string {
    if (rotacion === 'Alta') {
      return 'badge-alta';
    }
    if (rotacion === 'Media') {
      return 'badge-media';
    }
    return 'badge-baja';
  }

  claseBarra(rotacion: string): string {
    if (rotacion === 'Alta') {
      return 'barra-alta';
    }
    if (rotacion === 'Media') {
      return 'barra-media';
    }
    return 'barra-baja';
  }

  porcentaje(valor: number, total: number): number {
    return total > 0 ? Math.round((valor / total) * 100) : 0;
  }

  porcentajeAlmacenado(dias: number): number {
    return Math.min(100, Math.round(((dias ?? 0) / this.maxDiasAlmacenado) * 100));
  }

  descargar(formato: 'pdf' | 'excel'): void {
    if (!this.validarFiltros() || this.exportando) {
      return;
    }
    this.peticionExportacion?.unsubscribe();
    this.exportando = formato;
    this.error = '';
    this.mensaje = '';
    this.cdr.markForCheck();

    const peticion = formato === 'pdf'
      ? this.reporteService.exportarRotacionPermanenciaPdf(this.fechaInicio, this.fechaFin, this.categoriaId)
      : this.reporteService.exportarRotacionPermanenciaExcel(this.fechaInicio, this.fechaFin, this.categoriaId);

    this.peticionExportacion = peticion.subscribe({
      next: (blob) => {
        const extension = formato === 'pdf' ? 'pdf' : 'xlsx';
        this.descargarBlob(blob, `rotacion_permanencia_${this.fechaInicio}_${this.fechaFin}.${extension}`);
        this.mensaje = 'El archivo se descargó correctamente.';
        this.exportando = null;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.error = this.mensajeError(err, 'No se pudo exportar el reporte. Inténtalo nuevamente.');
        this.exportando = null;
        this.cdr.markForCheck();
      }
    });
  }

  private programarGraficos(): void {
    if (this.temporizadorGrafico !== undefined) {
      window.clearTimeout(this.temporizadorGrafico);
    }
    this.temporizadorGrafico = window.setTimeout(() => {
      this.temporizadorGrafico = undefined;
      this.cargarDatosGrafico();
    }, 120);
  }

  private cargarDatosGrafico(): void {
    if (!this.reporte) {
      return;
    }
    this.peticionGrafico?.unsubscribe();
    this.cargandoGraficos = true;
    this.cdr.markForCheck();
    this.peticionGrafico = this.reporteService.obtenerRotacionPermanencia(
      this.fechaInicio,
      this.fechaFin,
      this.categoriaId,
      0,
      this.tamanoPagina,
      'diasSinVentas,desc'
    ).subscribe({
      next: (reporte) => {
        this.graficoReporte = reporte;
        this.actualizarGraficos();
        this.cargandoGraficos = false;
        this.mostrarGraficos = true;
        this.cdr.markForCheck();
      },
      error: () => {
        this.actualizarGraficos();
        this.cargandoGraficos = false;
        this.mostrarGraficos = true;
        this.cdr.markForCheck();
      }
    });
  }

  private actualizarGraficos(): void {
    const alta = this.conteoAlta;
    const media = this.conteoMedia;
    const baja = this.conteoBaja;
    this.doughnutChartData = {
      labels: ['Alta', 'Media', 'Baja'],
      datasets: [{
        data: [alta, media, baja],
        backgroundColor: ['#16a34a', '#f59e0b', '#dc2626'],
        borderWidth: 0,
        hoverOffset: 6
      }]
    };

    const origen = this.tab === 'productos'
      ? this.graficoReporte?.productos ?? []
      : this.graficoReporte?.lotes ?? [];
    const peores = [...origen]
      .sort((a, b) => this.valorCriticidad(b) - this.valorCriticidad(a))
      .slice(0, this.tamanoPagina);

    this.barChartData = {
      labels: peores.length
        ? peores.map((item) => item.lote ? `${item.productoNombre} · ${item.lote}` : item.productoNombre)
        : ['Sin datos'],
      datasets: [{
        data: peores.length ? peores.map((item) => item.diasSinVentas ?? item.diasAlmacenado) : [0],
        label: 'Días sin ventas',
        backgroundColor: peores.length ? peores.map((item) => this.colorRotacion(item.rotacion)) : ['#e2e8f0'],
        borderRadius: 6,
        barThickness: 14
      }]
    };
  }

  private valorCriticidad(item: ItemRotacion): number {
    return item.diasSinVentas ?? item.diasAlmacenado ?? 0;
  }

  private colorRotacion(rotacion: string): string {
    if (rotacion === 'Alta') {
      return 'rgba(22, 163, 74, 0.85)';
    }
    if (rotacion === 'Media') {
      return 'rgba(245, 158, 11, 0.85)';
    }
    return 'rgba(220, 38, 38, 0.85)';
  }

  private coincideBusqueda(item: ItemRotacion): boolean {
    const texto = this.busqueda.trim().toLocaleLowerCase('es');
    if (!texto) {
      return true;
    }
    return [
      item.productoNombre,
      item.lote,
      item.categoriaNombre,
      item.codigoBarras,
      item.rotacion
    ].some((valor) => (valor ?? '').toLocaleLowerCase('es').includes(texto));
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
