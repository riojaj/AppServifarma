import { Component, ChangeDetectorRef, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/auth';
import { VentaService } from '../../../core/services/venta';
import { ProductoService } from '../../../core/services/producto';
import { LoteService } from '../../../core/services/lote';
import { PanelGerencialComponent } from '../panel-gerencial/panel-gerencial';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';

/**
 * Dashboard principal.
 *
 * - Rol ADMIN: muestra únicamente el panel de indicadores gerenciales
 *   (RF38), sin el dashboard anterior ni datos financieros duplicados.
 * - Otros roles: conservan su dashboard operativo actual, sin panel
 *   gerencial ni datos financieros.
 */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterModule, PanelGerencialComponent],
  templateUrl: './dashboard.html',
  styleUrls: ['./dashboard.css']
})
export class DashboardComponent implements OnInit {
  usuario: string = '';
  rol: string = '';
  isAdmin: boolean = false;
  errorGeneral: string = '';
  cargando: boolean = true;

  actividadReciente: any[] = [];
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
      // El panel gerencial (RF38) carga sus propios datos.
      this.cargando = false;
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
