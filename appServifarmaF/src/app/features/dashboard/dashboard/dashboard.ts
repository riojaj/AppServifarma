import { Component, ChangeDetectorRef, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { BaseChartDirective, provideCharts, withDefaultRegisterables } from 'ng2-charts';
import { ChartConfiguration, ChartData, ChartType } from 'chart.js';
import { AuthService } from '../../../core/auth';
import { VentaService } from '../../../core/services/venta';
import { ProductoService } from '../../../core/services/producto';
import { LoteService } from '../../../core/services/lote';
import { PanelGerencialComponent } from '../panel-gerencial/panel-gerencial';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';

/**
 * Dashboard principal.
 *
 * - Rol ADMIN: conserva arriba sus accesos rápidos, el gráfico de
 *   Ventas Mensuales, el Top Productos, las Ventas Recientes y el panel
 *   lateral de Alertas como antes; el panel de indicadores gerenciales
 *   (RF38) va más abajo, sin reemplazar lo anterior.
 * - Otros roles: conservan su dashboard operativo actual, sin panel
 *   gerencial ni datos financieros.
 */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterModule, PanelGerencialComponent, BaseChartDirective, LeyendaEstadosComponent],
  providers: [provideCharts(withDefaultRegisterables())],
  templateUrl: './dashboard.html',
  styleUrls: ['./dashboard.css']
})
export class DashboardComponent implements OnInit {
  readonly leyendaAlertas: LeyendaItem[] = [
    crearLeyenda('Stock mínimo', 'peligro', 'Producto en o por debajo del stock mínimo'),
    crearLeyenda('Próximo a vencer', 'alerta', 'Lote que vence en los próximos días')
  ];
  usuario: string = '';
  rol: string = '';
  isAdmin: boolean = false;
  errorGeneral: string = '';
  cargando: boolean = true;

  actividadReciente: any[] = [];
  ventasRecientes: any[] = [];
  topProductos: any[] = [];

  public barChartOptions: ChartConfiguration['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { position: 'top', labels: { usePointStyle: true, pointStyle: 'circle', padding: 20, font: { size: 12 } } },
      tooltip: {
        backgroundColor: 'rgba(255,255,255,0.95)',
        titleColor: '#1f2937',
        bodyColor: '#374151',
        borderColor: '#e5e7eb',
        borderWidth: 1,
        cornerRadius: 8,
        padding: 12,
        callbacks: {
          label: (context) => {
            const value = context.raw as number;
            return `S/ ${value.toFixed(2).replace(/\B(?=(\d{3})+(?!\d))/g, ',')}`;
          }
        }
      }
    },
    scales: {
      y: { beginAtZero: true, grid: { color: 'rgba(0,0,0,0.06)' }, ticks: { callback: (value) => `S/ ${value}` } },
      x: { grid: { display: false } }
    },
    animation: { duration: 600 }
  };

  public barChartType: ChartType = 'bar';
  public barChartData: ChartData<'bar'> = {
    labels: [],
    datasets: [{ data: [], label: 'Ventas (S/)', backgroundColor: '#0d6efd' }]
  };
  alertasStock: any[] = [];
  alertasVencimiento: any[] = [];

  constructor(
    private authService: AuthService,
    private ventaService: VentaService,
    private productoService: ProductoService,
    private loteService: LoteService,
    private cdr: ChangeDetectorRef,
    private destroyRef: DestroyRef
  ) { }

  ngOnInit(): void {
    this.usuario = this.authService.getUsuario() || 'Usuario';
    this.resolverRol(0);
  }

  private resolverRol(intentos: number): void {
    this.rol = this.authService.getRol() || '';
    this.isAdmin = this.rol?.toUpperCase() === 'ADMIN';

    if (this.isAdmin) {
      // El panel gerencial (RF38) carga sus propios datos financieros;
      // aquí solo se restauran las alertas laterales y las ventas recientes.
      this.cargando = false;
      this.cargarAlertasYRecientesAdmin();
      this.cdr.detectChanges();
      return;
    }
    if (this.rol) {
      this.cargarDatosNoAdmin();
      return;
    }
    if (intentos < 3) {
      setTimeout(() => this.resolverRol(intentos + 1), 100);
      return;
    }
    this.errorGeneral = 'No se pudo obtener el rol del usuario.';
    this.cargando = false;
    this.cdr.detectChanges();
  }

  // ==============================
  // NO ADMIN - CARGA OPERATIVA (sin datos financieros gerenciales)
  // ==============================
  private cargarDatosNoAdmin(): void {
    this.cargando = true;
    this.errorGeneral = '';

    forkJoin({
      ventasRecientes: this.ventaService.obtenerUltimas(20).pipe(catchError(() => of([]))),
      productosCriticos: this.productoService.obtenerProductosConStockBajo().pipe(catchError(() => of([]))),
      proximosVencer: this.loteService.obtenerProximosAVencer(30).pipe(catchError(() => of([])))
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (resultados) => {
        this.actividadReciente = (resultados.ventasRecientes || []).map(v => ({
          descripcion: 'Venta registrada',
          cliente: v.clienteNombre || 'Anónimo',
          hora: new Date(v.fecha).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }),
          monto: v.total || 0
        }));

        this.mapearAlertasLaterales(
          resultados.productosCriticos || [],
          resultados.proximosVencer || []
        );

        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Error cargando dashboard:', err);
        this.errorGeneral = 'Error al cargar los datos. Intente de nuevo.';
        this.cargando = false;
        this.cdr.detectChanges();
      }
    });
  }

  // Admin: accesos/alertas/ventas recientes y estadísticas anteriores
  // (como antes); los indicadores gerenciales los carga el panel (RF38).
  private cargarAlertasYRecientesAdmin(): void {
    forkJoin({
      ventasRecientes: this.ventaService.obtenerUltimas(20).pipe(catchError(() => of([]))),
      productosCriticos: this.productoService.obtenerProductosConStockBajo().pipe(catchError(() => of([]))),
      proximosVencer: this.loteService.obtenerProximosAVencer(30).pipe(catchError(() => of([]))),
      topVentas: this.ventaService.obtenerUltimas(200).pipe(catchError(() => of([]))),
      datosGrafico: this.ventaService.listar().pipe(catchError(() => of([])))
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (resultados) => {
        this.ventasRecientes = (resultados.ventasRecientes || []).map(v => ({
          cliente: v.clienteNombre || 'Anónimo',
          productos: v.detalles?.length || 0,
          hora: new Date(v.fecha).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }),
          total: v.total || 0
        }));

        // Top productos anterior (unidades de las últimas ventas)
        const mapa = new Map<string, number>();
        (resultados.topVentas || []).forEach(v => {
          v.detalles?.forEach(d => {
            const nombre = d.productoNombre || 'Producto';
            mapa.set(nombre, (mapa.get(nombre) || 0) + d.cantidad);
          });
        });
        this.topProductos = Array.from(mapa.entries())
          .map(([nombre, cantidad]) => ({ nombre, cantidad }))
          .sort((a, b) => b.cantidad - a.cantidad)
          .slice(0, 5);

        // Gráfico de Ventas Mensuales anterior (últimos 12 meses)
        this.armarDatosGrafico(resultados.datosGrafico || []);

        this.mapearAlertasLaterales(
          resultados.productosCriticos || [],
          resultados.proximosVencer || []
        );

        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Error cargando alertas y ventas recientes del dashboard:', err);
        this.errorGeneral = 'Error al cargar las alertas y ventas recientes. Intente de nuevo.';
        this.cdr.detectChanges();
      }
    });
  }

  private armarDatosGrafico(todasVentas: any[]): void {
    const hoyDate = new Date();
    const mesesMap = new Map<string, number>();
    const labelsPorKey = new Map<string, string>();
    const ordenKeys: string[] = [];

    for (let i = 11; i >= 0; i--) {
      const fecha = new Date(hoyDate.getFullYear(), hoyDate.getMonth() - i, 1);
      const key = `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, '0')}`;
      const label = fecha.toLocaleDateString('es-PE', { month: 'short', year: 'numeric' });
      mesesMap.set(key, 0);
      labelsPorKey.set(key, label);
      ordenKeys.push(key);
    }

    todasVentas.forEach(v => {
      const fecha = new Date(v.fecha);
      const key = `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, '0')}`;
      if (mesesMap.has(key)) {
        mesesMap.set(key, (mesesMap.get(key) || 0) + (v.total || 0));
      }
    });

    this.barChartData.labels = ordenKeys.map(key => labelsPorKey.get(key) || key);
    this.barChartData.datasets[0].data = ordenKeys.map(key => mesesMap.get(key) || 0);
  }

  private mapearAlertasLaterales(criticos: any[], proximos: any[]): void {
    this.alertasStock = criticos.map(p => ({ producto: p.nombre, stock: p.stockMinimo || 0 }));
    this.alertasVencimiento = proximos
      .map(l => ({
        producto: l.productoNombre || `Producto #${l.productoId}`,
        dias: this.calcularDiasRestantes(l.fechaVencimiento)
      }))
      .sort((a, b) => a.dias - b.dias)
      .slice(0, 5);
  }

  refrescarDatos(): void {
    // El panel gerencial (admin) tiene su propio botón Actualizar.
    if (!this.isAdmin) {
      this.cargarDatosNoAdmin();
    }
  }

  private calcularDiasRestantes(fechaVencimiento: string): number {
    const hoy = new Date();
    const vencimiento = new Date(fechaVencimiento);
    const diffTime = vencimiento.getTime() - hoy.getTime();
    const diffDays = Math.ceil(diffTime / (1000 * 60 * 60 * 24));
    return diffDays > 0 ? diffDays : 0;
  }
}
