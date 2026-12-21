import { Component, OnInit, OnDestroy, ChangeDetectorRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, ActivatedRoute, Router } from '@angular/router';
import { FormsModule, ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { LoteService } from '../../../core/services/lote';
import { ProductoService } from '../../../core/services/producto';
import { ProveedorService } from '../../../core/services/proveedor';
import { UbicacionService } from '../../../core/services/ubicacion';
import { AuthService } from '../../../core/auth';
import { Lote } from '../../../core/models/lote.model';
import { Producto } from '../../../core/models/producto.model';
import { Proveedor } from '../../../core/models/proveedor.model';
import { LoteUbicacion, TrasladoUbicacion, Ubicacion } from '../../../core/models/ubicacion.model';
import { environment } from '../../../../environments/environment';
import Swal from 'sweetalert2';
import { Subject, forkJoin, of, takeUntil } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';

@Component({
  selector: 'app-listar-lotes',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, ReactiveFormsModule, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './listar.html',
  styleUrls: ['./listar.css']
})
export class ListarComponent implements OnInit, OnDestroy {
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Activo', 'exito', 'Disponible para la venta'),
    crearLeyenda('Deteriorado', 'alerta', 'No apto para venta, pendiente de baja'),
    crearLeyenda('Vencido', 'peligro', 'Fecha de vencimiento superada'),
    crearLeyenda('Agotado', 'neutro', 'Sin unidades disponibles')
  ];
  lotes: Lote[] = [];
  lotesFiltrados: Lote[] = [];
  lotesMostrados: Lote[] = [];

  filtroProducto: string = '';
  filtroEstado: string = '';
  filtroVencimiento: string = '';
  filtroUbicacionId: number | null = null;
  fechaIngresoActual: string = '';

  ubicacionesActivas: Ubicacion[] = [];
  distribuciones: Record<number, LoteUbicacion[]> = {};
  private distribucionesEnProceso = new Set<number>();

  cargando: boolean = false;
  isAdmin: boolean = false;
  private destroy$ = new Subject<void>();

  itemsPorPagina: number = 8;
  paginaActual: number = 1;
  cargandoMas: boolean = false;
  todosCargados: boolean = false;

  stockBajo: Lote[] = [];
  proximoVencer: Lote[] = [];

  productos: Producto[] = [];
  proveedores: Proveedor[] = [];

  modalIngresoAjusteAbierto: boolean = false;
  guardandoIngresoAjuste: boolean = false;
  formIngresoAjuste: FormGroup;

  modalEditarAbierto: boolean = false;
  guardandoEditar: boolean = false;
  formEditar: FormGroup;
  loteIdEditar!: number;

  modalAjustarAbierto: boolean = false;
  guardandoAjustar: boolean = false;
  formAjustar: FormGroup;
  loteAjustar: Lote | null = null;
  loteIdAjustar!: number;
  usuarioId: number = 0;

  modalDetalleAbierto: boolean = false;
  loteDetalle: Lote | null = null;

  modalUbicacionesAbierto: boolean = false;
  loteUbicaciones: Lote | null = null;
  distribucionesPanel: LoteUbicacion[] = [];
  cargandoPanel: boolean = false;
  historialTraslados: TrasladoUbicacion[] = [];
  cargandoHistorial: boolean = false;

  redistribucionCantidades: Record<number, number> = {};
  motivoRedistribucion: string = '';
  guardandoRedistribucion: boolean = false;

  ubicacionAjusteId: number | null = null;
  distribucionesAjustar: LoteUbicacion[] = [];

  private destruido: boolean = false;

  constructor(
    private loteService: LoteService,
    private productoService: ProductoService,
    private proveedorService: ProveedorService,
    private ubicacionService: UbicacionService,
    private authService: AuthService,
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {
    this.formIngresoAjuste = this.fb.group({
      productoId: [null, Validators.required],
      lote: ['', [Validators.required, Validators.maxLength(50)]],
      fechaVencimiento: ['', Validators.required],
      cantidad: [1, [Validators.required, Validators.min(1)]],
      precioCompra: [null, [Validators.min(0)]],
      precioVenta: [null, [Validators.min(0)]],
      motivo: ['', [Validators.required, Validators.maxLength(255)]]
    });

    this.formEditar = this.fb.group({
      productoId: [null, Validators.required],
      proveedorId: [null],
      lote: ['', [Validators.required, Validators.maxLength(50)]],
      fechaIngreso: ['', Validators.required],
      fechaVencimiento: ['', Validators.required],
      cantidad: [1, [Validators.required, Validators.min(1)]],
      precioCompra: [0, [Validators.required, Validators.min(0)]],
      precioVenta: [0, [Validators.required, Validators.min(0)]]
    });

    this.formAjustar = this.fb.group({
      tipoMovimiento: ['ajuste', Validators.required],
      cantidad: ['', [Validators.required, Validators.min(1)]],
      observacion: ['', [Validators.required, Validators.maxLength(255)]]
    });
  }

  ngOnInit(): void {
    this.isAdmin = this.authService.isAdmin();
    this.usuarioId = Number(this.authService.getUsuarioId()) || 0;
    this.actualizarFechas();
    this.cargarProductos();
    this.cargarProveedores();
    this.cargarUbicacionesActivas();

    this.route.url.pipe(takeUntil(this.destroy$)).subscribe(url => {
      const path = url.map(seg => seg.path).join('/');
      this.filtroVencimiento = path.includes('proximos-a-vencer') ? 'proximo' : '';
      this.cargarLotes();
    });

    this.route.queryParamMap.pipe(takeUntil(this.destroy$)).subscribe(params => {
      const lote = params.get('lote');
      if (lote) {
        this.filtroProducto = lote;
        this.buscar();
      }
    });

    this.cdr.detectChanges();
  }

  ngOnDestroy(): void {
    this.destruido = true;
    this.destroy$.next();
    this.destroy$.complete();
  }

  private actualizarFechas(): void {
    const hoy = new Date();
    const dd = String(hoy.getDate()).padStart(2, '0');
    const mm = String(hoy.getMonth() + 1).padStart(2, '0');
    const yyyy = hoy.getFullYear();
    this.fechaIngresoActual = `${dd}/${mm}/${yyyy}`;
  }

  cargarLotes(): void {
    if (this.cargando) return;
    this.cargando = true;

    this.loteService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data: Lote[]) => {
          let filtrados = data;
          if (this.filtroVencimiento === 'proximo') {
            const hoy = new Date();
            hoy.setHours(0, 0, 0, 0);
            const limite = new Date(hoy);
            limite.setDate(limite.getDate() + 30);
            filtrados = data.filter(l =>
              l.estado === 'activo' &&
              new Date(l.fechaVencimiento) >= hoy &&
              new Date(l.fechaVencimiento) <= limite
            );
          }
          this.lotes = filtrados;
          this.cargarDistribucionesLotes(filtrados);
          this.aplicarFiltros();
          this.calcularAlertas();
          this.cargando = false;
          this.cdr.detectChanges();
        },
        error: (err) => {
          console.error(err);
          this.cargando = false;
          Swal.fire('Error', 'No se pudieron cargar los lotes', 'error');
          this.cdr.detectChanges();
        }
      });
  }

  cargarProductos(): void {
    this.productoService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => this.productos = data || [],
        error: (err) => console.error('Error cargando productos:', err)
      });
  }

  cargarProveedores(): void {
    this.proveedorService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => this.proveedores = data || [],
        error: (err) => console.error('Error cargando proveedores:', err)
      });
  }

  // ==================== UBICACIONES (RF36) ====================

  cargarUbicacionesActivas(): void {
    this.ubicacionService.listar(true)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.ubicacionesActivas = data || [];
          // Si el panel por lote ya estaba abierto, completa sus opciones.
          if (this.modalUbicacionesAbierto && this.loteUbicaciones
            && !Object.keys(this.redistribucionCantidades).length) {
            this.inicializarPanelTrasladoRedistribucion();
          }
          this.cdr.detectChanges();
        },
        error: (err) => console.error('Error cargando ubicaciones:', err)
      });
  }

  cargarDistribucionesLotes(lotes: Lote[]): void {
    const pendientes = (lotes || []).filter(l => l.id != null
      && !(l.id in this.distribuciones)
      && !this.distribucionesEnProceso.has(l.id));
    if (!pendientes.length) return;
    pendientes.forEach(l => this.distribucionesEnProceso.add(l.id!));
    this.procesarDistribuciones(pendientes, 0);
  }

  private procesarDistribuciones(lotes: Lote[], inicio: number): void {
    if (this.destruido) return;
    if (inicio >= lotes.length) {
      if (this.filtroUbicacionId) this.aplicarFiltros();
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
        for (const { lote, rows } of resultados) {
          if (lote.id != null) {
            this.distribuciones[lote.id] = rows || [];
            this.distribucionesEnProceso.delete(lote.id);
          }
        }
        this.cdr.detectChanges();
        this.procesarDistribuciones(lotes, inicio + chunk.length);
      },
      error: () => {
        lotes.forEach(l => { if (l.id != null) this.distribucionesEnProceso.delete(l.id); });
        if (this.destruido) return;
        this.cdr.detectChanges();
      }
    });
  }

  getDistribuciones(lote: Lote): LoteUbicacion[] | undefined {
    return lote.id != null ? this.distribuciones[lote.id] : [];
  }

  esCadenaFrio(lote: Lote | null | undefined): boolean {
    if (!lote) return false;
    const producto = this.productos.find(p => p.id === lote.productoId);
    return !!producto?.requiereCadenaFrio;
  }

  ubicacionesPermitidas(lote: Lote | null | undefined): Ubicacion[] {
    if (!lote || !this.esCadenaFrio(lote)) return this.ubicacionesActivas;
    return this.ubicacionesActivas.filter(u => u.tipo === 'REFRIGERADO');
  }

  get sumaDistribucionPanel(): number {
    return this.distribucionesPanel.reduce((acc, d) => acc + (Number(d.cantidad) || 0), 0);
  }

  get sinAsignar(): number {
    return (this.loteUbicaciones?.cantidad || 0) - this.sumaDistribucionPanel;
  }

  get sumaRedistribucion(): number {
    return Object.values(this.redistribucionCantidades)
      .reduce((acc, v) => acc + (Number(v) || 0), 0);
  }

  get redistribucionValida(): boolean {
    const total = this.loteUbicaciones?.cantidad || 0;
    return total > 0 && Math.trunc(this.sumaRedistribucion) === Math.trunc(total);
  }

  abrirPanelUbicaciones(lote: Lote): void {
    this.loteUbicaciones = lote;
    this.modalUbicacionesAbierto = true;
    this.motivoRedistribucion = '';
    this.redistribucionCantidades = {};
    this.recargarPanel();
    this.cargarHistorial(lote.id!);
    this.cdr.detectChanges();
  }

  cerrarPanelUbicaciones(): void {
    this.modalUbicacionesAbierto = false;
    this.loteUbicaciones = null;
    this.distribucionesPanel = [];
    this.historialTraslados = [];
    this.cdr.detectChanges();
  }

  private recargarPanel(): void {
    const lote = this.loteUbicaciones;
    if (!lote?.id) return;
    this.cargandoPanel = true;
    this.ubicacionService.obtenerLoteUbicaciones(lote.id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (rows) => {
          this.distribuciones[lote.id!] = rows || [];
          this.distribucionesPanel = rows || [];
          this.cargandoPanel = false;
          this.inicializarPanelTrasladoRedistribucion();
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.cargandoPanel = false;
          Swal.fire('Error', err.error?.mensaje || 'No se pudo cargar la distribuciÃ³n del lote', 'error');
          this.cdr.detectChanges();
        }
      });
  }

  private inicializarPanelTrasladoRedistribucion(): void {
    const permitidas = this.ubicacionesPermitidas(this.loteUbicaciones);
    const cantidades: Record<number, number> = {};
    for (const u of permitidas) {
      if (u.id == null) continue;
      const fila = this.distribucionesPanel.find(d => d.ubicacionId === u.id);
      cantidades[u.id] = fila ? fila.cantidad : 0;
    }
    this.redistribucionCantidades = cantidades;
  }

  abrirTransferencia(lote: Lote | null): void {
    if (!lote?.id) return;
    const loteId = lote.id;
    this.cerrarPanelUbicaciones();
    this.router.navigate(['/transferencias'], { queryParams: { loteId, nueva: 1 } });
  }

  cargarHistorial(loteId: number): void {
    this.cargandoHistorial = true;
    this.ubicacionService.listarTraslados(loteId)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.historialTraslados = data || [];
          this.cargandoHistorial = false;
          this.cdr.detectChanges();
        },
        error: () => {
          this.historialTraslados = [];
          this.cargandoHistorial = false;
          this.cdr.detectChanges();
        }
      });
  }

  guardarRedistribucion(): void {
    const lote = this.loteUbicaciones;
    if (!lote?.id || this.guardandoRedistribucion) return;
    if (!this.redistribucionValida) {
      Swal.fire('AtenciÃ³n', 'La suma de la distribuciÃ³n debe ser exactamente el stock total del lote.', 'warning');
      return;
    }
    const distribucion = Object.entries(this.redistribucionCantidades)
      .map(([ubicacionId, cantidad]) => ({
        ubicacionId: Number(ubicacionId),
        cantidad: Math.trunc(Number(cantidad) || 0)
      }))
      .filter(d => d.cantidad > 0);
    if (!distribucion.length) {
      Swal.fire('AtenciÃ³n', 'Indica al menos una ubicaciÃ³n con cantidad mayor a cero.', 'warning');
      return;
    }
    this.guardandoRedistribucion = true;
    this.ubicacionService.redistribuir({
      loteId: lote.id,
      distribucion,
      motivo: this.motivoRedistribucion?.trim() || null
    }).pipe(takeUntil(this.destroy$)).subscribe({
      next: () => {
        this.guardandoRedistribucion = false;
        this.motivoRedistribucion = '';
        this.recargarPanel();
        this.cargarHistorial(lote.id!);
        Swal.fire('Ã‰xito', 'DistribuciÃ³n actualizada correctamente', 'success');
      },
      error: (err) => {
        this.guardandoRedistribucion = false;
        Swal.fire('Error', err.error?.mensaje || 'No se pudo actualizar la distribuciÃ³n', 'error');
        this.cdr.detectChanges();
      }
    });
  }

  cantidadRedistribucion(u: Ubicacion): number {
    return u.id != null ? (Number(this.redistribucionCantidades[u.id]) || 0) : 0;
  }

  actualizarCantidadRedistribucion(u: Ubicacion, valor: number | string | null): void {
    if (u.id == null) return;
    const cantidad = Math.trunc(Number(valor) || 0);
    this.redistribucionCantidades[u.id] = cantidad < 0 ? 0 : cantidad;
  }

  aplicarFiltros(): void {
    let filtrados = this.lotes;
    if (this.filtroEstado) {
      filtrados = filtrados.filter(l => l.estado === this.filtroEstado);
    }
    if (this.filtroUbicacionId) {
      const ubicacionId = this.filtroUbicacionId;
      filtrados = filtrados.filter(l => {
        const dists = l.id != null ? this.distribuciones[l.id] : undefined;
        return !!dists?.some(d => d.ubicacionId === ubicacionId && d.cantidad > 0);
      });
    }
    this.lotesFiltrados = filtrados;
    this.paginaActual = 1;
    this.todosCargados = false;
    this.cargarMasLotes();
    this.cdr.detectChanges();
  }

  buscar(): void {
    if (this.filtroProducto.trim()) {
      const id = Number(this.filtroProducto);
      if (!isNaN(id)) {
        this.loteService.listarPorProducto(id)
          .pipe(takeUntil(this.destroy$))
          .subscribe({
            next: (data) => {
              this.lotes = data;
              this.cargarDistribucionesLotes(data);
              this.aplicarFiltros();
              this.cdr.detectChanges();
            },
            error: (err) => console.error(err)
          });
      } else {
        this.loteService.buscarPorLote(this.filtroProducto)
          .pipe(takeUntil(this.destroy$))
          .subscribe({
            next: (data) => {
              this.lotes = [data];
              this.cargarDistribucionesLotes([data]);
              this.aplicarFiltros();
              this.cdr.detectChanges();
            },
            error: (err) => {
              if (err.status === 404) {
                this.lotes = [];
                this.aplicarFiltros();
                this.cdr.detectChanges();
              } else {
                console.error(err);
              }
            }
          });
      }
    } else {
      this.cargarLotes();
    }
  }

  limpiarFiltros(): void {
    this.filtroProducto = '';
    this.filtroEstado = '';
    this.filtroUbicacionId = null;
    this.filtroVencimiento = '';
    this.cargarLotes();
  }

  cargarMasLotes(): void {
    if (this.todosCargados || this.cargandoMas) return;
    const fin = this.paginaActual * this.itemsPorPagina;
    this.lotesMostrados = this.lotesFiltrados.slice(0, fin);
    if (fin >= this.lotesFiltrados.length) {
      this.todosCargados = true;
    }
    this.cdr.detectChanges();
  }

  @HostListener('window:scroll')
  onScroll(): void {
    if (this.cargando || this.todosCargados || this.cargandoMas || this.lotesFiltrados.length === 0) return;
    const scrollTop = window.scrollY || document.documentElement.scrollTop;
    const windowHeight = window.innerHeight;
    const documentHeight = document.documentElement.scrollHeight;
    if (scrollTop + windowHeight >= documentHeight - 150) {
      this.cargandoMas = true;
      setTimeout(() => {
        this.paginaActual++;
        this.cargarMasLotes();
        this.cargandoMas = false;
        this.cdr.detectChanges();
      }, 300);
    }
  }

  registrarIngreso(): void {
    this.router.navigate(['/compras', 'recepcion']);
  }

  generarNumeroLoteAjuste(): string {
    const anio = new Date().getFullYear();
    const lotesAnio = this.lotes.filter(l => l.lote.startsWith(`LOT${anio}`));
    let numero = 1;
    if (lotesAnio.length > 0) {
      const ultimoLote = lotesAnio.sort((a, b) => b.lote.localeCompare(a.lote))[0];
      const partes = ultimoLote.lote.split('-');
      if (partes.length === 2) {
        numero = parseInt(partes[1], 10) + 1;
      }
    }
    return `LOT${anio}-${String(numero).padStart(3, '0')}`;
  }

  abrirModalIngresoAjuste(): void {
    this.formIngresoAjuste.reset({
      productoId: null,
      lote: this.generarNumeroLoteAjuste(),
      fechaVencimiento: '',
      cantidad: 1,
      precioCompra: null,
      precioVenta: null,
      motivo: ''
    });
    this.modalIngresoAjusteAbierto = true;
    this.cdr.detectChanges();
  }

  cerrarModalIngresoAjuste(): void {
    this.modalIngresoAjusteAbierto = false;
    this.guardandoIngresoAjuste = false;
    this.formIngresoAjuste.reset();
  }

  onProductoAjusteChange(): void {
    const id = this.formIngresoAjuste.get('productoId')?.value;
    const precio = this.precioVentaSugerido(Number(id));
    if (precio > 0 && !this.formIngresoAjuste.get('precioVenta')?.value) {
      this.formIngresoAjuste.patchValue({ precioVenta: precio });
    }
  }

  precioVentaSugerido(productoId: number): number {
    return Number(this.productos.find(p => p.id === productoId)?.precioVentaActual) || 0;
  }

  guardarIngresoAjuste(): void {
    if (this.formIngresoAjuste.invalid) {
      this.formIngresoAjuste.markAllAsTouched();
      Swal.fire('Formulario incompleto', 'Completa todos los campos obligatorios.', 'warning');
      return;
    }
    const value = this.formIngresoAjuste.value;
    this.guardandoIngresoAjuste = true;
    this.loteService.registrarAjusteIngreso({
      productoId: Number(value.productoId),
      lote: String(value.lote).trim(),
      fechaVencimiento: value.fechaVencimiento,
      cantidad: Number(value.cantidad),
      precioCompra: this.normalizarPrecio(value.precioCompra),
      precioVenta: this.normalizarPrecio(value.precioVenta),
      motivo: String(value.motivo).trim()
    })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => {
          this.guardandoIngresoAjuste = false;
          this.cerrarModalIngresoAjuste();
          this.cargarLotes();
          Swal.fire('Ã‰xito', 'Ingreso por ajuste registrado correctamente', 'success');
        },
        error: (err) => {
          this.guardandoIngresoAjuste = false;
          Swal.fire('Error', err.error?.mensaje || 'No se pudo registrar el ajuste', 'error');
        }
      });
  }

  private normalizarPrecio(valor: number | string | null | undefined): number | null {
    if (valor === undefined || valor === null || valor === '') return null;
    const numero = Number(valor);
    return Number.isFinite(numero) && numero >= 0 ? numero : null;
  }

  eliminar(id: number): void {
    Swal.fire({
      title: 'Â¿Eliminar lote?',
      text: 'Esta acciÃ³n no se puede deshacer',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#dc2626',
      cancelButtonColor: '#6b7280',
      confirmButtonText: 'SÃ­, eliminar',
      cancelButtonText: 'Cancelar',
      reverseButtons: true,
      customClass: { popup: 'swal-farmaceutico' }
    }).then((result) => {
      if (result.isConfirmed) {
        this.loteService.eliminar(id)
          .pipe(takeUntil(this.destroy$))
          .subscribe({
            next: () => {
              this.lotes = this.lotes.filter(l => l.id !== id);
              this.aplicarFiltros();
              this.calcularAlertas();
              Swal.fire('Eliminado', 'Lote eliminado correctamente', 'success');
              this.cdr.detectChanges();
            },
            error: (err) => {
              Swal.fire('Error', err.error?.mensaje || 'No se pudo eliminar el lote', 'error');
            }
          });
      }
    });
  }

  marcarDeteriorado(id: number): void {
    Swal.fire({
      title: 'Â¿Marcar como deteriorado?',
      text: 'Este lote pasarÃ¡ a estado "deteriorado" y no podrÃ¡ ser vendido.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#f59e0b',
      cancelButtonColor: '#6b7280',
      confirmButtonText: 'SÃ­, marcar',
      cancelButtonText: 'Cancelar',
      reverseButtons: true,
      customClass: { popup: 'swal-farmaceutico' }
    }).then((result) => {
      if (result.isConfirmed) {
        this.loteService.marcarDeteriorado(id)
          .pipe(takeUntil(this.destroy$))
          .subscribe({
            next: () => {
              const lote = this.lotes.find(l => l.id === id);
              if (lote) lote.estado = 'deteriorado';
              this.aplicarFiltros();
              this.calcularAlertas();
              Swal.fire('Actualizado', 'Lote marcado como deteriorado', 'success');
              this.cdr.detectChanges();
            },
            error: (err) => {
              Swal.fire('Error', err.error?.mensaje || 'Error al marcar deteriorado', 'error');
            }
          });
      }
    });
  }

  calcularAlertas(): void {
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    const limite = new Date(hoy);
    limite.setDate(limite.getDate() + 30);
    this.stockBajo = this.lotes.filter(l => l.estado === 'activo' && l.cantidad <= 10);
    this.proximoVencer = this.lotes.filter(l => {
      if (l.estado !== 'activo') return false;
      const venc = new Date(l.fechaVencimiento);
      venc.setHours(0, 0, 0, 0);
      return venc >= hoy && venc <= limite;
    });
  }

  diasParaVencer(fechaVencimiento: string): number {
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    const venc = new Date(fechaVencimiento);
    venc.setHours(0, 0, 0, 0);
    return Math.ceil((venc.getTime() - hoy.getTime()) / (1000 * 60 * 60 * 24));
  }

  getEstadoBadge(estado: string): string {
    const map: Record<string, string> = {
      'activo': 'bg-success text-white',
      'deteriorado': 'bg-warning text-dark',
      'vencido': 'bg-danger text-white',
      'agotado': 'bg-secondary text-white'
    };
    return map[estado] || 'bg-secondary text-white';
  }

  obtenerUrlCompleta(ruta: string): string {
    if (!ruta) return '';
    if (ruta.startsWith('http://') || ruta.startsWith('https://')) return ruta;
    const hostBase = environment.apiUrl.replace(/\/api\/?$/, '');
    const rutaLimpia = ruta.startsWith('/') ? ruta : `/${ruta}`;
    return `${hostBase}${rutaLimpia}`;
  }

  obtenerImagenProducto(lote: Lote): string {
    return lote.productoImagen || 'assets/placeholder-producto.svg';
  }

  onImageError(event: Event): void {
    const img = event.target as HTMLImageElement;
    img.src = 'assets/placeholder-producto.svg';
  }

  getProductoNombre(id: number | null | undefined): string {
    if (id == null) return 'Seleccionar producto...';
    const p = this.productos.find(x => x.id === id);
    return p ? p.nombre : 'Producto no encontrado';
  }

  getProveedorNombre(id: number | null | undefined): string {
    if (id == null) return 'Sin proveedor';
    const p = this.proveedores.find(x => x.id === id);
    return p ? p.razonSocial : 'Proveedor no encontrado';
  }

  abrirModalEditar(id: number): void {
    this.loteIdEditar = id;
    this.modalEditarAbierto = true;
    this.cargando = true;
    this.loteService.obtener(id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data: Lote) => {
          this.formEditar.patchValue({
            productoId: data.productoId,
            proveedorId: data.proveedorId ?? null,
            lote: data.lote,
            fechaIngreso: data.fechaIngreso,
            fechaVencimiento: data.fechaVencimiento,
            cantidad: data.cantidad,
            precioCompra: data.precioCompra,
            precioVenta: data.precioVenta
          });
          this.cargando = false;
          this.cdr.detectChanges();
        },
        error: (err) => {
          console.error(err);
          this.cargando = false;
          this.cerrarModalEditar();
          Swal.fire('Error', 'No se pudo cargar el lote', 'error');
        }
      });
  }

  cerrarModalEditar(): void {
    this.modalEditarAbierto = false;
    this.guardandoEditar = false;
    this.formEditar.reset();
  }

  actualizarLote(): void {
    if (this.formEditar.invalid) {
      this.formEditar.markAllAsTouched();
      Swal.fire('Formulario incompleto', 'Completa todos los campos correctamente.', 'warning');
      return;
    }
    this.guardandoEditar = true;
    this.loteService.actualizar(this.loteIdEditar, this.formEditar.value)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => {
          this.guardandoEditar = false;
          this.cerrarModalEditar();
          this.cargarLotes();
          Swal.fire('Ã‰xito', 'Lote actualizado correctamente', 'success');
        },
        error: (err) => {
          this.guardandoEditar = false;
          Swal.fire('Error', err.error?.mensaje || 'Error al actualizar lote', 'error');
        }
      });
  }

  abrirModalAjustar(id: number): void {
    this.loteIdAjustar = id;
    this.modalAjustarAbierto = true;
    this.cargando = true;
    this.loteService.obtener(id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data: Lote) => {
          this.loteAjustar = data;
          this.formAjustar.patchValue({ tipoMovimiento: 'ajuste', cantidad: '', observacion: '' });
          this.ubicacionAjusteId = null;
          this.distribucionesAjustar = data.id != null ? (this.distribuciones[data.id] || []) : [];
          this.cargando = false;
          this.cdr.detectChanges();
          if (data.id != null && !this.distribuciones[data.id]) {
            this.ubicacionService.obtenerLoteUbicaciones(data.id)
              .pipe(takeUntil(this.destroy$))
              .subscribe({
                next: (rows) => {
                  this.distribuciones[data.id!] = rows || [];
                  this.distribucionesAjustar = rows || [];
                  this.cdr.detectChanges();
                },
                error: () => undefined
              });
          }
        },
        error: (err) => {
          console.error(err);
          this.cargando = false;
          this.cerrarModalAjustar();
          Swal.fire('Error', 'No se pudo cargar el lote', 'error');
        }
      });
  }

  cerrarModalAjustar(): void {
    this.modalAjustarAbierto = false;
    this.guardandoAjustar = false;
    this.loteAjustar = null;
    this.ubicacionAjusteId = null;
    this.distribucionesAjustar = [];
    this.formAjustar.reset({ tipoMovimiento: 'ajuste' });
  }

  guardarAjusteStock(): void {
    if (this.formAjustar.invalid) {
      this.formAjustar.markAllAsTouched();
      Swal.fire('Formulario incompleto', 'Ingresa la cantidad y el motivo del ajuste.', 'warning');
      return;
    }
    const request = {
      cantidad: this.formAjustar.value.cantidad,
      tipoMovimiento: this.formAjustar.value.tipoMovimiento,
      observacion: String(this.formAjustar.value.observacion).trim(),
      usuarioId: this.usuarioId,
      ubicacionId: this.ubicacionAjusteId || null
    };
    this.guardandoAjustar = true;
    this.loteService.ajustarStock(this.loteIdAjustar, request)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (response) => {
          this.guardandoAjustar = false;
          this.cerrarModalAjustar();
          this.cargarLotes();
          Swal.fire('Ã‰xito', response.mensaje || 'Stock ajustado correctamente', 'success');
        },
        error: (err) => {
          this.guardandoAjustar = false;
          Swal.fire('Error', err.error?.mensaje || 'Error al ajustar stock', 'error');
        }
      });
  }

  abrirModalDetalle(id: number): void {
    this.modalDetalleAbierto = true;
    this.cargando = true;
    this.loteService.obtener(id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data: Lote) => {
          this.loteDetalle = data;
          this.cargarDistribucionesLotes([data]);
          this.cargando = false;
          this.cdr.detectChanges();
        },
        error: (err) => {
          console.error(err);
          this.cargando = false;
          this.cerrarDetalle();
          Swal.fire('Error', 'No se pudo cargar el detalle del lote', 'error');
        }
      });
  }

  cerrarDetalle(): void {
    this.modalDetalleAbierto = false;
    this.loteDetalle = null;
    this.cdr.detectChanges();
  }

  trackByLoteId(index: number, lote: Lote): number {
    return lote.id!;
  }
}

