import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { FormsModule } from '@angular/forms';
import { forkJoin, of, Subject, takeUntil } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import Swal from 'sweetalert2';
import { AuthService } from '../../core/auth';
import { LoteService } from '../../core/services/lote';
import { UbicacionService } from '../../core/services/ubicacion';
import { Lote } from '../../core/models/lote.model';
import {
  IntegridadUbicacion,
  LoteUbicacion,
  TipoUbicacion,
  Ubicacion
} from '../../core/models/ubicacion.model';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../core/components/leyenda-estados/leyenda-estados';

interface ContenidoUbicacion {
  loteId: number;
  loteNumero: string;
  productoNombre: string;
  fechaVencimiento?: string | null;
  cantidad: number;
  estado?: string;
}

@Component({
  selector: 'app-ubicaciones',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, ReactiveFormsModule, LeyendaEstadosComponent],
  templateUrl: './ubicaciones.html',
  styleUrls: ['./ubicaciones.css']
})
export class UbicacionesComponent implements OnInit, OnDestroy {
  readonly leyendaTipos: LeyendaItem[] = [
    crearLeyenda('Almacén', 'info', 'Guardado general de mercadería'),
    crearLeyenda('Vitrina', 'exito', 'Exhibición y venta directa'),
    crearLeyenda('Estante', 'violeta', 'Estantería de apoyo'),
    crearLeyenda('Refrigerado', 'cyan', 'Productos de cadena de frío')
  ];
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Activa', 'exito', 'Disponible para almacenar stock'),
    crearLeyenda('Inactiva', 'neutro', 'Fuera de uso')
  ];
  vista: 'ubicaciones' | 'integridad' = 'ubicaciones';
  isAdmin = false;
  public Math = Math;

  cargando = false;
  ubicaciones: Ubicacion[] = [];

  filtroTexto = '';
  filtroTipo: TipoUbicacion | '' = '';
  filtroEstado: '' | 'activa' | 'inactiva' = '';

  paginaActual = 1;
  itemsPorPagina = 8;

  tipos: TipoUbicacion[] = ['ALMACEN', 'VITRINA', 'ESTANTE', 'REFRIGERADO'];
  esqueletoFilas = [1, 2, 3, 4, 5];

  contenido: Record<number, ContenidoUbicacion[]> = {};
  lotesPorUbicacion: Record<number, number> = {};
  cargandoContenido = false;
  progresoContenido = 0;
  totalLotesContenido = 0;

  modalFormAbierto = false;
  guardando = false;
  ubicacionEditando: Ubicacion | null = null;
  formUbicacion: FormGroup;

  modalDetalleAbierto = false;
  ubicacionDetalle: Ubicacion | null = null;
  contenidoDetalle: ContenidoUbicacion[] = [];

  integridad: IntegridadUbicacion[] = [];
  cargandoIntegridad = false;

  private destroy$ = new Subject<void>();
  private destruido = false;

  constructor(
    private ubicacionService: UbicacionService,
    private loteService: LoteService,
    private authService: AuthService,
    private fb: FormBuilder,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {
    this.formUbicacion = this.fb.group({
      codigo: ['', [Validators.required, Validators.maxLength(20)]],
      nombre: ['', [Validators.required, Validators.maxLength(100)]],
      tipo: ['ALMACEN', Validators.required],
      descripcion: ['', [Validators.maxLength(255)]],
      activa: [true],
      esDefecto: [false]
    });
  }

  ngOnInit(): void {
    this.isAdmin = this.authService.isAdmin();
    this.cargarUbicaciones();
  }

  ngOnDestroy(): void {
    this.destruido = true;
    this.destroy$.next();
    this.destroy$.complete();
  }

  // ==================== LISTADO ====================

  cargarUbicaciones(): void {
    if (this.cargando) return;
    this.cargando = true;
    this.ubicacionService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.ubicaciones = data || [];
          this.cargando = false;
          if (this.paginaActual > this.totalPaginas) this.paginaActual = this.totalPaginas;
          this.iniciarContenido();
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.cargando = false;
          this.mostrarError(err?.error?.mensaje || 'No se pudieron cargar las ubicaciones.');
          this.cdr.detectChanges();
        }
      });
  }

  get ubicacionesFiltradas(): Ubicacion[] {
    const term = this.filtroTexto.trim().toLowerCase();
    return this.ubicaciones.filter(u => {
      if (this.filtroTipo && u.tipo !== this.filtroTipo) return false;
      if (this.filtroEstado === 'activa' && !u.activa) return false;
      if (this.filtroEstado === 'inactiva' && u.activa) return false;
      if (term) {
        const texto = `${u.codigo} ${u.nombre} ${u.descripcion || ''}`.toLowerCase();
        if (!texto.includes(term)) return false;
      }
      return true;
    });
  }

  get totalPaginas(): number {
    return Math.max(1, Math.ceil(this.ubicacionesFiltradas.length / this.itemsPorPagina));
  }

  get ubicacionesPagina(): Ubicacion[] {
    const inicio = (this.paginaActual - 1) * this.itemsPorPagina;
    return this.ubicacionesFiltradas.slice(inicio, inicio + this.itemsPorPagina);
  }

  cambiarFiltros(): void {
    this.paginaActual = 1;
  }

  limpiarFiltros(): void {
    this.filtroTexto = '';
    this.filtroTipo = '';
    this.filtroEstado = '';
    this.paginaActual = 1;
  }

  anteriorPagina(): void {
    if (this.paginaActual > 1) this.paginaActual--;
  }

  siguientePagina(): void {
    if (this.paginaActual < this.totalPaginas) this.paginaActual++;
  }

  // ==================== CONTENIDO POR UBICACIÓN ====================

  private iniciarContenido(): void {
    if (this.cargandoContenido) return;
    this.cargandoContenido = true;
    this.progresoContenido = 0;
    this.contenido = {};
    this.lotesPorUbicacion = {};
    this.loteService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (lotes) => {
          if (this.destruido) return;
          const conStock = (lotes || []).filter(l => l.id != null && (l.cantidad || 0) > 0);
          this.totalLotesContenido = conStock.length;
          if (!conStock.length) {
            this.cargandoContenido = false;
            this.cdr.detectChanges();
            return;
          }
          this.procesarLotes(conStock, 0);
        },
        error: () => {
          this.cargandoContenido = false;
          this.cdr.detectChanges();
        }
      });
  }

  private procesarLotes(lotes: Lote[], inicio: number): void {
    if (this.destruido) return;
    if (inicio >= lotes.length) {
      this.cargandoContenido = false;
      this.recalcularConteos();
      this.cdr.detectChanges();
      return;
    }
    const chunk = lotes.slice(inicio, inicio + 5);
    forkJoin(chunk.map(lote => this.ubicacionService.obtenerLoteUbicaciones(lote.id!).pipe(
      map(rows => ({ lote, rows })),
      catchError(() => of({ lote, rows: [] as LoteUbicacion[] }))
    ))).subscribe({
      next: (resultados) => {
        if (this.destruido) return;
        for (const { lote: actual, rows } of resultados) {
          for (const row of rows) {
            if (!row.cantidad) continue;
            if (!this.contenido[row.ubicacionId]) this.contenido[row.ubicacionId] = [];
            this.contenido[row.ubicacionId].push({
              loteId: actual.id!,
              loteNumero: actual.lote,
              productoNombre: actual.productoNombre || `Producto #${actual.productoId}`,
              fechaVencimiento: actual.fechaVencimiento,
              cantidad: row.cantidad,
              estado: actual.estado
            });
          }
        }
        this.progresoContenido = Math.min(inicio + chunk.length, lotes.length);
        this.recalcularConteos();
        this.cdr.detectChanges();
        this.procesarLotes(lotes, inicio + chunk.length);
      },
      error: () => {
        this.cargandoContenido = false;
        this.cdr.detectChanges();
      }
    });
  }

  private recalcularConteos(): void {
    const conteos: Record<number, number> = {};
    for (const id of Object.keys(this.contenido)) {
      conteos[Number(id)] = this.contenido[Number(id)].length;
    }
    for (const u of this.ubicaciones) {
      if (u.id != null && conteos[u.id] == null) conteos[u.id] = 0;
    }
    this.lotesPorUbicacion = conteos;
    if (this.modalDetalleAbierto && this.ubicacionDetalle?.id != null) {
      this.contenidoDetalle = this.ordenarContenido(this.contenido[this.ubicacionDetalle.id] || []);
    }
  }

  private ordenarContenido(items: ContenidoUbicacion[]): ContenidoUbicacion[] {
    return [...items].sort((a, b) => {
      const va = a.fechaVencimiento ? new Date(a.fechaVencimiento).getTime() : Number.MAX_SAFE_INTEGER;
      const vb = b.fechaVencimiento ? new Date(b.fechaVencimiento).getTime() : Number.MAX_SAFE_INTEGER;
      if (va !== vb) return va - vb;
      return a.loteNumero.localeCompare(b.loteNumero);
    });
  }

  lotesDe(u: Ubicacion): number | null {
    if (u.id == null) return null;
    return this.lotesPorUbicacion[u.id] ?? null;
  }

  unidadesDe(u: Ubicacion | null | undefined): number {
    return Number(u?.saldoTotal || 0);
  }

  verContenido(u: Ubicacion): void {
    this.ubicacionDetalle = u;
    this.contenidoDetalle = this.ordenarContenido(this.contenido[u.id!] || []);
    this.modalDetalleAbierto = true;
    this.cdr.detectChanges();
  }

  cerrarDetalle(): void {
    this.modalDetalleAbierto = false;
    this.ubicacionDetalle = null;
    this.contenidoDetalle = [];
    this.cdr.detectChanges();
  }

  // ==================== FORMULARIO ====================

  abrirModalNueva(): void {
    this.ubicacionEditando = null;
    this.formUbicacion.reset({
      codigo: '',
      nombre: '',
      tipo: 'ALMACEN',
      descripcion: '',
      activa: true,
      esDefecto: false
    });
    this.modalFormAbierto = true;
    this.cdr.detectChanges();
  }

  abrirModalEditar(u: Ubicacion): void {
    this.ubicacionEditando = u;
    this.formUbicacion.reset({
      codigo: u.codigo,
      nombre: u.nombre,
      tipo: u.tipo,
      descripcion: u.descripcion || '',
      activa: u.activa,
      esDefecto: u.esDefecto
    });
    this.modalFormAbierto = true;
    this.cdr.detectChanges();
  }

  cerrarModalForm(): void {
    this.modalFormAbierto = false;
    this.guardando = false;
    this.ubicacionEditando = null;
    this.formUbicacion.reset();
    this.cdr.detectChanges();
  }

  guardarUbicacion(): void {
    if (this.formUbicacion.invalid) {
      this.formUbicacion.markAllAsTouched();
      return;
    }
    if (this.guardando) return;
    const value = this.formUbicacion.value;
    const request = {
      codigo: String(value.codigo).trim().toUpperCase(),
      nombre: String(value.nombre).trim(),
      tipo: value.tipo as TipoUbicacion,
      descripcion: value.descripcion ? String(value.descripcion).trim() : null,
      activa: !!value.activa,
      esDefecto: !!value.esDefecto
    };
    this.guardando = true;
    const editando = this.ubicacionEditando;
    const peticion = editando?.id
      ? this.ubicacionService.actualizar(editando.id, request)
      : this.ubicacionService.crear(request);

    peticion.pipe(takeUntil(this.destroy$)).subscribe({
      next: () => {
        this.guardando = false;
        this.cerrarModalForm();
        this.cargarUbicaciones();
        Swal.fire('Guardado', editando ? 'Ubicación actualizada correctamente.' : 'Ubicación creada correctamente.', 'success');
      },
      error: (err) => {
        this.guardando = false;
        this.mostrarError(err?.error?.mensaje || 'No se pudo guardar la ubicación.');
        this.cdr.detectChanges();
      }
    });
  }

  desactivar(u: Ubicacion): void {
    if (!this.isAdmin || u.id == null) return;
    if (this.unidadesDe(u) > 0) {
      this.mostrarError('No se puede desactivar una ubicación que aún contiene stock. Traslade o redistribuya las unidades primero.');
      return;
    }
    Swal.fire({
      icon: 'warning',
      title: 'Desactivar ubicación',
      html: `¿Deseas desactivar <strong>${u.codigo}</strong>? Indica el motivo.`,
      input: 'text',
      inputPlaceholder: 'Motivo de la desactivación',
      inputValidator: (value) => (!value || !value.trim()) ? 'El motivo es obligatorio.' : null,
      showCancelButton: true,
      confirmButtonText: 'Desactivar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#dc2626',
      cancelButtonColor: '#6b7280'
    }).then(result => {
      if (!result.isConfirmed) return;
      this.ubicacionService.desactivar(u.id!)
        .pipe(takeUntil(this.destroy$))
        .subscribe({
          next: (resp) => {
            this.cargarUbicaciones();
            Swal.fire('Desactivada', resp?.mensaje || 'Ubicación desactivada correctamente.', 'success');
          },
          error: (err) => this.mostrarError(err?.error?.mensaje || 'No se pudo desactivar la ubicación.')
        });
    });
  }

  // ==================== INTEGRIDAD ====================

  cambiarVista(v: 'ubicaciones' | 'integridad'): void {
    if (v === 'integridad' && !this.isAdmin) return;
    this.vista = v;
    if (v === 'integridad') this.cargarIntegridad();
  }

  cargarIntegridad(): void {
    if (this.cargandoIntegridad) return;
    this.cargandoIntegridad = true;
    this.ubicacionService.integridad()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.integridad = data || [];
          this.cargandoIntegridad = false;
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.cargandoIntegridad = false;
          this.mostrarError(err?.error?.mensaje || 'No se pudo verificar la integridad del stock.');
          this.cdr.detectChanges();
        }
      });
  }

  irAlLote(loteNumero: string): void {
    this.router.navigate(['/lotes'], { queryParams: { lote: loteNumero } });
  }

  // ==================== UTILIDADES ====================

  tipoLabel(tipo: TipoUbicacion): string {
    const labels: Record<TipoUbicacion, string> = {
      ALMACEN: 'Almacén',
      VITRINA: 'Vitrina',
      ESTANTE: 'Estante',
      REFRIGERADO: 'Refrigerado'
    };
    return labels[tipo] || tipo;
  }

  tipoIcono(tipo: TipoUbicacion): string {
    const iconos: Record<TipoUbicacion, string> = {
      ALMACEN: 'bi-box-seam',
      VITRINA: 'bi-window',
      ESTANTE: 'bi-grid-3x3-gap',
      REFRIGERADO: 'bi-snow2'
    };
    return iconos[tipo] || 'bi-geo-alt';
  }

  tipoBadge(tipo: TipoUbicacion): string {
    const clases: Record<TipoUbicacion, string> = {
      ALMACEN: 'ubi-badge-almacen',
      VITRINA: 'ubi-badge-vitrina',
      ESTANTE: 'ubi-badge-estante',
      REFRIGERADO: 'ubi-badge-refrigerado'
    };
    return clases[tipo] || '';
  }

  diasParaVencer(fecha?: string | null): number {
    if (!fecha) return Number.MAX_SAFE_INTEGER;
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    const venc = new Date(fecha);
    venc.setHours(0, 0, 0, 0);
    return Math.ceil((venc.getTime() - hoy.getTime()) / (1000 * 60 * 60 * 24));
  }

  vencimientoCritico(fecha?: string | null): boolean {
    const dias = this.diasParaVencer(fecha);
    return dias !== Number.MAX_SAFE_INTEGER && dias <= 30;
  }

  vencimientoVencido(fecha?: string | null): boolean {
    return this.diasParaVencer(fecha) < 0;
  }

  fechaVencimientoTexto(fecha?: string | null): string {
    if (!fecha) return 'Sin vencimiento';
    const dias = this.diasParaVencer(fecha);
    if (dias < 0) return 'Vencido';
    if (dias === 0) return 'Vence hoy';
    return `${dias} día(s)`;
  }

  private mostrarError(mensaje: string): void {
    Swal.fire('Error', mensaje, 'error');
  }
}
