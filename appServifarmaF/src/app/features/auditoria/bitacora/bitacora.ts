import { Component, OnInit, OnDestroy, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditoriaService } from '../../../core/services/auditoria';
import {
  AccionAuditoria,
  FiltroAuditoria,
  PaginaAuditoria,
  RegistroAuditoria
} from '../../../core/models/auditoria.model';
import { UsuarioService } from '../../../core/services/usuario';
import { Usuario } from '../../../core/models/usuario.model';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-bitacora-auditoria',
  standalone: true,
  imports: [CommonModule, FormsModule, SearchableSelectComponent],
  templateUrl: './bitacora.html',
  styleUrls: ['./bitacora.css']
})
export class BitacoraAuditoriaComponent implements OnInit, OnDestroy {

  // ========== DATOS ==========
  registros: RegistroAuditoria[] = [];
  acciones: AccionAuditoria[] = [];
  usuarios: { id: number; nombre: string }[] = [];

  // ========== FILTROS ==========
  usuarioId: number | null = null;
  accion: AccionAuditoria | null = null;
  fechaInicio = '';
  fechaFin = '';

  // ========== PAGINACIÓN ==========
  pagina = 0;
  tamano = 20;
  totalRegistros = 0;
  totalPaginas = 0;
  aniosRetencion = 5;

  // ========== ESTADOS ==========
  cargando = false;
  detalle: RegistroAuditoria | null = null;
  private filtroTimer: ReturnType<typeof setTimeout> | null = null;

  constructor(
    private auditoriaService: AuditoriaService,
    private usuarioService: UsuarioService,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    this.establecerFechasPorDefecto();
    this.cargarUsuarios();
    this.cargarAcciones();
    this.cargarRegistros(0);
  }

  ngOnDestroy(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
    }
  }

  // ========== FECHAS ==========
  establecerFechasPorDefecto(): void {
    const hoy = new Date();
    const hace30 = new Date();
    hace30.setDate(hoy.getDate() - 30);
    this.fechaInicio = this.formatDate(hace30);
    this.fechaFin = this.formatDate(hoy);
  }

  private formatDate(date: Date): string {
    const anio = date.getFullYear();
    const mes = String(date.getMonth() + 1).padStart(2, '0');
    const dia = String(date.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }

  // ========== CATÁLOGOS ==========
  cargarUsuarios(): void {
    this.usuarioService.listar().subscribe({
      next: (data: Usuario[]) => {
        this.usuarios = data
          .map(u => ({ id: u.id, nombre: u.nombreCompleto || u.usuario }))
          .sort((a, b) => a.nombre.localeCompare(b.nombre));
        this.cdr.detectChanges();
      },
      error: (err) => console.error('Error al cargar usuarios:', err)
    });
  }

  cargarAcciones(): void {
    this.auditoriaService.obtenerAcciones().subscribe({
      next: (acciones) => {
        this.acciones = acciones;
        this.cdr.detectChanges();
      },
      error: (err) => console.error('Error al cargar acciones:', err)
    });
  }

  // ========== CONSULTA ==========
  cargarRegistros(pagina: number = 0): void {
    this.pagina = pagina;
    this.cargando = true;

    const filtro: FiltroAuditoria = {
      usuarioId: this.usuarioId,
      accion: this.accion,
      inicio: this.fechaInicio ? `${this.fechaInicio}T00:00:00` : null,
      fin: this.fechaFin ? `${this.fechaFin}T23:59:59` : null,
      pagina: this.pagina,
      tamano: this.tamano
    };

    this.auditoriaService.obtenerRegistros(filtro).subscribe({
      next: (data: PaginaAuditoria) => {
        this.registros = data.contenido;
        this.totalRegistros = data.totalRegistros;
        this.totalPaginas = data.totalPaginas;
        this.aniosRetencion = data.aniosRetencion;
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Error al cargar la bitácora:', err);
        this.registros = [];
        this.totalRegistros = 0;
        this.totalPaginas = 0;
        this.cargando = false;
        this.cdr.detectChanges();
        Swal.fire('Error', 'No se pudo cargar la bitácora de auditoría.', 'error');
      }
    });
  }

  get fechasInvalidas(): boolean {
    return !!this.fechaInicio && !!this.fechaFin && this.fechaInicio > this.fechaFin;
  }

  /**
   * Aplica los filtros automáticamente con un pequeño retardo para evitar
   * lanzar una petición por cada cambio de selector o de fecha.
   */
  programarFiltro(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
    }
    this.filtroTimer = setTimeout(() => {
      this.filtroTimer = null;
      if (this.fechasInvalidas) {
        return;
      }
      this.cargarRegistros(0);
    }, 350);
  }

  limpiarFiltros(): void {
    if (this.filtroTimer) {
      clearTimeout(this.filtroTimer);
      this.filtroTimer = null;
    }
    this.usuarioId = null;
    this.accion = null;
    this.establecerFechasPorDefecto();
    this.cargarRegistros(0);
  }

  // ========== PAGINACIÓN ==========
  paginaAnterior(): void {
    if (this.pagina > 0) {
      this.cargarRegistros(this.pagina - 1);
    }
  }

  paginaSiguiente(): void {
    if (this.pagina + 1 < this.totalPaginas) {
      this.cargarRegistros(this.pagina + 1);
    }
  }

  get rangoMostrado(): string {
    if (this.totalRegistros === 0) {
      return '0 registros';
    }
    const desde = this.pagina * this.tamano + 1;
    const hasta = Math.min(desde + this.registros.length - 1, this.totalRegistros);
    return `${desde} - ${hasta} de ${this.totalRegistros}`;
  }

  // ========== DETALLE ==========
  verDetalle(registro: RegistroAuditoria): void {
    this.detalle = registro;
  }

  cerrarDetalle(): void {
    this.detalle = null;
  }

  // ========== PRESENTACIÓN ==========
  etiquetaAccion(accion: string): string {
    return accion.replace(/_/g, ' ');
  }

  claseAccion(accion: string): string {
    if (accion.includes('LOGIN_FALLIDO') || accion.includes('ANULADA') || accion.includes('ELIMINADO')) {
      return 'bg-danger-subtle text-danger border-danger';
    }
    if (accion.includes('AJUSTE') || accion.includes('MERMA') || accion.includes('CAMBIO')) {
      return 'bg-warning-subtle text-warning border-warning';
    }
    if (accion.includes('LOGIN') || accion.includes('LOGOUT') || accion.includes('CAJA')) {
      return 'bg-primary-subtle text-primary border-primary';
    }
    return 'bg-success-subtle text-success border-success';
  }
}
