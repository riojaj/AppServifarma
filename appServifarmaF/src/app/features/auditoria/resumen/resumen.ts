import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditoriaService } from '../../../core/services/auditoria';
import { ResumenActividad } from '../../../core/models/auditoria.model';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-auditoria-resumen',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './resumen.html',
  styleUrls: ['./resumen.css']
})
export class AuditoriaResumenComponent implements OnInit, OnDestroy {

  fechaInicio = '';
  fechaFin = '';
  resumen: ResumenActividad | null = null;
  cargando = false;
  private filtroTimer: ReturnType<typeof setTimeout> | null = null;

  constructor(
    private auditoriaService: AuditoriaService,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    this.establecerFechasPorDefecto();
    this.cargarResumen();
  }

  ngOnDestroy(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
    }
  }

  establecerFechasPorDefecto(): void {
    const hoy = new Date();
    const primerDia = new Date(hoy.getFullYear(), hoy.getMonth(), 1);
    const ultimoDia = new Date(hoy.getFullYear(), hoy.getMonth() + 1, 0);
    this.fechaInicio = this.formatDate(primerDia);
    this.fechaFin = this.formatDate(ultimoDia);
  }

  private formatDate(date: Date): string {
    const anio = date.getFullYear();
    const mes = String(date.getMonth() + 1).padStart(2, '0');
    const dia = String(date.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }

  get fechasIncompletas(): boolean {
    return !this.fechaInicio || !this.fechaFin;
  }

  get fechasInvalidas(): boolean {
    return !!this.fechaInicio && !!this.fechaFin && this.fechaInicio > this.fechaFin;
  }

  /**
   * Actualiza el resumen automáticamente al cambiar las fechas, con un
   * pequeño retardo para no lanzar una petición por cada cambio.
   */
  programarFiltro(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
    }
    this.filtroTimer = setTimeout(() => {
      this.filtroTimer = null;
      if (this.fechasIncompletas || this.fechasInvalidas) {
        return;
      }
      this.cargarResumen();
    }, 350);
  }

  limpiarFiltros(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
      this.filtroTimer = null;
    }
    this.establecerFechasPorDefecto();
    this.cargarResumen();
  }

  cargarResumen(): void {
    if (this.fechasIncompletas || this.fechasInvalidas) {
      return;
    }

    this.cargando = true;
    const inicio = `${this.fechaInicio}T00:00:00`;
    const fin = `${this.fechaFin}T23:59:59`;

    this.auditoriaService.obtenerResumenActividad(inicio, fin).subscribe({
      next: (data) => {
        this.resumen = data;
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Error al cargar resumen:', err);
        this.cargando = false;
        this.cdr.detectChanges();
        Swal.fire('Error', 'No se pudo cargar el resumen de actividad.', 'error');
      }
    });
  }
}
