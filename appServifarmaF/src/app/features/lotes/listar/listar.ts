import { Component, OnInit, OnDestroy, ChangeDetectorRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, ActivatedRoute, Router } from '@angular/router';
import { FormsModule, ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { LoteService } from '../../../core/services/lote';
import { ProductoService } from '../../../core/services/producto';
import { ProveedorService } from '../../../core/services/proveedor';
import { AuthService } from '../../../core/auth';
import { Lote } from '../../../core/models/lote.model';
import { Producto } from '../../../core/models/producto.model';
import { Proveedor } from '../../../core/models/proveedor.model';
import { environment } from '../../../../environments/environment';
import Swal from 'sweetalert2';
import { Subject, takeUntil } from 'rxjs';

@Component({
  selector: 'app-listar-lotes',
  standalone: true,
  imports: [CommonModule, RouterModule, FormsModule, ReactiveFormsModule],
  templateUrl: './listar.html',
  styleUrls: ['./listar.css']
})
export class ListarComponent implements OnInit, OnDestroy {
  lotes: Lote[] = [];
  lotesFiltrados: Lote[] = [];
  lotesMostrados: Lote[] = [];

  filtroProducto: string = '';
  filtroEstado: string = '';
  filtroVencimiento: string = '';
  fechaIngresoActual: string = '';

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

  constructor(
    private loteService: LoteService,
    private productoService: ProductoService,
    private proveedorService: ProveedorService,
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

  aplicarFiltros(): void {
    let filtrados = this.lotes;
    if (this.filtroEstado) {
      filtrados = filtrados.filter(l => l.estado === this.filtroEstado);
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
    this.router.navigate(['/inventario']);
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
          Swal.fire('Éxito', 'Ingreso por ajuste registrado correctamente', 'success');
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
      title: '¿Eliminar lote?',
      text: 'Esta acción no se puede deshacer',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#dc2626',
      cancelButtonColor: '#6b7280',
      confirmButtonText: 'Sí, eliminar',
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
      title: '¿Marcar como deteriorado?',
      text: 'Este lote pasará a estado "deteriorado" y no podrá ser vendido.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#f59e0b',
      cancelButtonColor: '#6b7280',
      confirmButtonText: 'Sí, marcar',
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
          Swal.fire('Éxito', 'Lote actualizado correctamente', 'success');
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
          this.cargando = false;
          this.cdr.detectChanges();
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
      usuarioId: this.usuarioId
    };
    this.guardandoAjustar = true;
    this.loteService.ajustarStock(this.loteIdAjustar, request)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (response) => {
          this.guardandoAjustar = false;
          this.cerrarModalAjustar();
          this.cargarLotes();
          Swal.fire('Éxito', response.mensaje || 'Stock ajustado correctamente', 'success');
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
