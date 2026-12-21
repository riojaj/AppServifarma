import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterModule } from '@angular/router';
import { Subject, Subscription, firstValueFrom, forkJoin, of, takeUntil } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import Swal from 'sweetalert2';
import { AuthService } from '../../core/auth';
import { LoteService } from '../../core/services/lote';
import { ProductoService } from '../../core/services/producto';
import { UbicacionService } from '../../core/services/ubicacion';
import { UsuarioService } from '../../core/services/usuario';
import { TransferenciaService } from '../../core/services/transferencia';
import { Lote } from '../../core/models/lote.model';
import { Producto } from '../../core/models/producto.model';
import { LoteUbicacion, Ubicacion } from '../../core/models/ubicacion.model';
import { Usuario } from '../../core/models/usuario.model';
import {
  EstadoTransferencia,
  TransferenciaStock,
  TransferenciaUbicacionStock
} from '../../core/models/transferencia.model';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../core/components/searchable-select/searchable-select';

@Component({
  selector: 'app-transferencias',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './transferencias.html',
  styleUrls: ['./transferencias.css']
})
export class TransferenciasComponent implements OnInit, OnDestroy {
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Solicitada', 'alerta', 'Pendiente de completar o anular'),
    crearLeyenda('Completada', 'exito', 'Stock trasladado entre ubicaciones'),
    crearLeyenda('Anulada', 'neutro', 'Solicitud cancelada sin mover stock')
  ];
  isAdmin = false;
  usuarioId = 0;
  public Math = Math;

  // Resumen
  resumenSolicitadas = 0;
  resumenCompletadasHoy = 0;
  resumenAnuladas = 0;

  // Bandeja de pendientes (admin)
  bandeja: TransferenciaStock[] = [];
  cargandoBandeja = false;
  bandejaInicializada = false;
  seleccionados = new Set<number>();
  completandoMasivo = false;

  // Listado paginado (servidor)
  contenido: TransferenciaStock[] = [];
  totalRegistros = 0;
  pagina = 0;
  tamano = 20;
  totalPaginas = 0;
  cargandoListado = false;
  esqueletoFilas = [1, 2, 3, 4, 5];

  filtroEstado: EstadoTransferencia | '' = '';
  filtroUbicacionId: number | null = null;
  filtroUsuarioId: number | null = null;
  filtroDesde = '';
  filtroHasta = '';
  busqueda = '';
  private busquedaLoteId: number | null = null;
  private temporizadorBusqueda: ReturnType<typeof setTimeout> | null = null;

  ubicacionesFiltro: Ubicacion[] = [];
  usuariosFiltro: Usuario[] = [];

  // Detalle (panel lateral)
  detalleAbierto = false;
  detalle: TransferenciaStock | null = null;
  cargandoDetalle = false;
  distribucionDetalle: LoteUbicacion[] = [];

  // Acciones por fila
  completandoId: number | null = null;
  anulandoId: number | null = null;

  // Formulario de nueva solicitud
  modalFormularioAbierto = false;
  guardandoFormulario = false;
  lotes: Lote[] = [];
  productos: Producto[] = [];
  busquedaLote = '';
  loteSeleccionado: Lote | null = null;
  ubicacionesLote: TransferenciaUbicacionStock[] = [];
  cargandoUbicacionesLote = false;
  origenId: number | null = null;
  destinoId: number | null = null;
  cantidad: number | null = null;
  motivoSeleccionado = '';
  motivoOtro = '';
  motivosFrecuentes = [
    'Reposición de vitrina',
    'Reordenamiento por vencimiento',
    'Traslado por exhibición',
    'Mantenimiento de ubicación',
    'Pedido interno'
  ];
  motivosSeleccion = [...this.motivosFrecuentes, 'Otro'];

  private destroy$ = new Subject<void>();
  private suscripcionBandeja: Subscription | null = null;
  private intervaloBandeja: ReturnType<typeof setInterval> | null = null;
  private lotePrecargadoId: number | null = null;
  private readonly alCambiarVisibilidad = (): void => {
    if (!this.isAdmin) {
      return;
    }
    if (document.visibilityState === 'visible') {
      this.cargarBandeja(true);
      this.detenerIntervaloBandeja();
      this.intervaloBandeja = setInterval(() => this.cargarBandeja(true), 20000);
    } else {
      this.detenerIntervaloBandeja();
      this.suscripcionBandeja?.unsubscribe();
      this.suscripcionBandeja = null;
    }
  };

  constructor(
    private transferenciaService: TransferenciaService,
    private loteService: LoteService,
    private productoService: ProductoService,
    private ubicacionService: UbicacionService,
    private usuarioService: UsuarioService,
    private authService: AuthService,
    private route: ActivatedRoute,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    this.isAdmin = this.authService.isAdmin();
    this.usuarioId = Number(this.authService.getUsuarioId()) || 0;

    const loteParam = this.route.snapshot.queryParamMap.get('loteId');
    this.lotePrecargadoId = loteParam ? Number(loteParam) : null;

    this.cargarUbicacionesFiltro();
    if (this.isAdmin) {
      this.cargarUsuariosFiltro();
    }
    this.cargarResumen();
    this.cargarListado(true);
    if (this.lotePrecargadoId != null) {
      this.abrirFormulario();
    }
    if (this.isAdmin) {
      this.cargarBandeja(false);
      document.addEventListener('visibilitychange', this.alCambiarVisibilidad);
      this.intervaloBandeja = setInterval(() => this.cargarBandeja(true), 20000);
    }
    this.cdr.detectChanges();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    this.detenerIntervaloBandeja();
    this.suscripcionBandeja?.unsubscribe();
    document.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
    if (this.temporizadorBusqueda) {
      clearTimeout(this.temporizadorBusqueda);
    }
  }

  private detenerIntervaloBandeja(): void {
    if (this.intervaloBandeja !== null) {
      clearInterval(this.intervaloBandeja);
      this.intervaloBandeja = null;
    }
  }

  // ==================== RESUMEN Y LISTADO ====================

  cargarResumen(): void {
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    const desde = this.fechaHoraLocal(hoy);
    const conteo = (filtros: { estado: EstadoTransferencia; desde?: string }) => this.transferenciaService
      .listar({ ...filtros, pagina: 0, tamano: 1 })
      .pipe(
        map(r => r.totalRegistros),
        catchError(() => of(0))
      );
    forkJoin([
      conteo({ estado: 'SOLICITADA' }),
      conteo({ estado: 'COMPLETADA', desde }),
      conteo({ estado: 'ANULADA' })
    ]).pipe(takeUntil(this.destroy$)).subscribe({
      next: ([solicitadas, completadasHoy, anuladas]) => {
        this.resumenSolicitadas = solicitadas;
        this.resumenCompletadasHoy = completadasHoy;
        this.resumenAnuladas = anuladas;
        this.cdr.detectChanges();
      }
    });
  }

  cargarListado(reiniciarPagina = false): void {
    if (reiniciarPagina) {
      this.pagina = 0;
    }
    this.cargandoListado = true;
    this.transferenciaService.listar({
      estado: this.filtroEstado || undefined,
      loteId: this.busquedaLoteId,
      ubicacionId: this.filtroUbicacionId,
      usuarioSolicitaId: this.isAdmin ? this.filtroUsuarioId : null,
      desde: this.filtroDesde ? `${this.filtroDesde}T00:00:00` : undefined,
      hasta: this.filtroHasta ? `${this.filtroHasta}T23:59:59` : undefined,
      pagina: this.pagina,
      tamano: this.tamano
    }).pipe(takeUntil(this.destroy$)).subscribe({
      next: (resp) => {
        this.contenido = resp.contenido || [];
        this.totalRegistros = resp.totalRegistros || 0;
        this.totalPaginas = resp.totalPaginas || 0;
        this.pagina = resp.pagina || 0;
        this.cargandoListado = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoListado = false;
        this.mostrarError(err?.error?.mensaje || 'No se pudieron cargar las transferencias.');
        this.cdr.detectChanges();
      }
    });
  }

  get contenidoVisible(): TransferenciaStock[] {
    const term = this.busqueda.trim().toLowerCase();
    if (!term) {
      return this.contenido;
    }
    return this.contenido.filter(t =>
      `${t.codigo} ${t.loteNumero} ${t.productoNombre} ${t.usuarioSolicitaNombre || ''} ${t.usuarioResuelveNombre || ''}`
        .toLowerCase().includes(term));
  }

  aplicarFiltros(): void {
    this.pagina = 0;
    this.cargarListado();
  }

  onBuscarInput(): void {
    if (this.temporizadorBusqueda) {
      clearTimeout(this.temporizadorBusqueda);
    }
    this.temporizadorBusqueda = setTimeout(() => {
      const term = this.busqueda.trim();
      if (!term) {
        this.busquedaLoteId = null;
        this.aplicarFiltros();
        return;
      }
      this.loteService.buscarPorLoteContaining(term)
        .pipe(takeUntil(this.destroy$))
        .subscribe({
          next: (data) => {
            this.busquedaLoteId = data?.length ? data[0].id ?? null : null;
            this.aplicarFiltros();
          },
          error: () => {
            this.busquedaLoteId = null;
            this.aplicarFiltros();
          }
        });
    }, 500);
  }

  limpiarFiltros(): void {
    this.filtroEstado = '';
    this.filtroUbicacionId = null;
    this.filtroUsuarioId = null;
    this.filtroDesde = '';
    this.filtroHasta = '';
    this.busqueda = '';
    this.busquedaLoteId = null;
    this.aplicarFiltros();
  }

  filtrarPorTarjeta(estado: EstadoTransferencia): void {
    this.filtroEstado = this.filtroEstado === estado ? '' : estado;
    this.aplicarFiltros();
  }

  cambiarTamano(): void {
    this.pagina = 0;
    this.cargarListado();
  }

  anteriorPagina(): void {
    if (this.pagina > 0) {
      this.pagina--;
      this.cargarListado();
    }
  }

  siguientePagina(): void {
    if (this.pagina + 1 < this.totalPaginas) {
      this.pagina++;
      this.cargarListado();
    }
  }

  refrescarTodo(): void {
    this.cargarResumen();
    this.cargarListado();
    if (this.isAdmin) {
      this.cargarBandeja(true);
    }
    this.transferenciaService.refrescarContador();
  }

  // ==================== BANDEJA DE PENDIENTES ====================

  cargarBandeja(silenciosa: boolean): void {
    if (!this.isAdmin) {
      return;
    }
    this.suscripcionBandeja?.unsubscribe();
    if (!silenciosa) {
      this.cargandoBandeja = true;
    }
    this.suscripcionBandeja = this.transferenciaService
      .listar({ estado: 'SOLICITADA', pagina: 0, tamano: 100 })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (resp) => {
          this.bandeja = [...(resp.contenido || [])].sort((a, b) =>
            new Date(a.fechaSolicitud).getTime() - new Date(b.fechaSolicitud).getTime());
          const vigentes = new Set(this.bandeja.map(t => t.id));
          this.seleccionados = new Set([...this.seleccionados].filter(id => vigentes.has(id)));
          this.resumenSolicitadas = resp.totalRegistros || 0;
          this.cargandoBandeja = false;
          this.bandejaInicializada = true;
          this.cdr.detectChanges();
        },
        error: () => {
          this.cargandoBandeja = false;
          this.bandejaInicializada = true;
          this.cdr.detectChanges();
        }
      });
  }

  estaSeleccionada(id: number): boolean {
    return this.seleccionados.has(id);
  }

  alternarSeleccion(t: TransferenciaStock, event: Event): void {
    const activo = (event.target as HTMLInputElement).checked;
    if (activo) {
      this.seleccionados.add(t.id);
    } else {
      this.seleccionados.delete(t.id);
    }
  }

  alternarSeleccionTodas(event: Event): void {
    const activo = (event.target as HTMLInputElement).checked;
    this.seleccionados = activo ? new Set(this.bandeja.map(t => t.id)) : new Set();
  }

  get todasSeleccionadas(): boolean {
    return this.bandeja.length > 0 && this.seleccionados.size === this.bandeja.length;
  }

  async completarSeleccionadas(): Promise<void> {
    if (this.completandoMasivo || this.seleccionados.size === 0) {
      return;
    }
    const ids = [...this.seleccionados];
    const confirm = await Swal.fire({
      icon: 'question',
      title: 'Completar transferencias seleccionadas',
      text: `Se intentará completar ${ids.length} transferencia(s). Cada una se revalida en el servidor.`,
      showCancelButton: true,
      confirmButtonText: 'Completar todas',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#0d9488',
      cancelButtonColor: '#6b7280'
    });
    if (!confirm.isConfirmed) {
      return;
    }

    this.completandoMasivo = true;
    const resultados: { codigo: string; ok: boolean; mensaje: string }[] = [];
    for (const id of ids) {
      const fila = this.bandeja.find(t => t.id === id);
      const codigo = fila?.codigo || `TRF-${id}`;
      try {
        await firstValueFrom(this.transferenciaService.completar(id));
        resultados.push({ codigo, ok: true, mensaje: 'Completada' });
      } catch (err: any) {
        resultados.push({ codigo, ok: false, mensaje: err?.error?.mensaje || 'No se pudo completar' });
      }
    }
    this.completandoMasivo = false;
    this.seleccionados = new Set();
    this.refrescarTodo();

    const ok = resultados.filter(r => r.ok);
    const fallidas = resultados.filter(r => !r.ok);
    await Swal.fire({
      icon: fallidas.length ? 'warning' : 'success',
      title: 'Resultado de la aprobación en lote',
      html: `<div style="text-align:left;font-size:.85rem;">
        <p><strong>Completadas (${ok.length}):</strong> ${ok.map(r => r.codigo).join(', ') || 'ninguna'}</p>
        ${fallidas.length ? `<p style="margin-top:.5rem;"><strong>Fallaron (${fallidas.length}):</strong></p><ul>${
          fallidas.map(r => `<li>${r.codigo}: ${r.mensaje}</li>`).join('')}</ul>` : ''}
      </div>`,
      confirmButtonText: 'Entendido'
    });
  }

  // ==================== FORMULARIO DE NUEVA SOLICITUD ====================

  async abrirFormulario(): Promise<void> {
    this.modalFormularioAbierto = true;
    this.busquedaLote = '';
    this.loteSeleccionado = null;
    this.ubicacionesLote = [];
    this.origenId = null;
    this.destinoId = null;
    this.cantidad = null;
    this.motivoSeleccionado = '';
    this.motivoOtro = '';
    this.cdr.detectChanges();
    await this.cargarLotesFormulario();
    this.cdr.detectChanges();
  }

  cerrarFormulario(): void {
    if (this.guardandoFormulario) {
      return;
    }
    this.modalFormularioAbierto = false;
    this.cdr.detectChanges();
  }

  private cargarLotesFormulario(): Promise<void> {
    if (this.lotes.length && this.productos.length) {
      this.precargarLoteSiCorresponde();
      return Promise.resolve();
    }
    return firstValueFrom(forkJoin({
      lotes: this.loteService.listar().pipe(catchError(() => of([] as Lote[]))),
      productos: this.productoService.listar().pipe(catchError(() => of([] as Producto[])))
    })).then(({ lotes, productos }) => {
      this.lotes = (lotes || []).filter(l => (l.cantidad || 0) > 0);
      this.productos = productos || [];
      this.precargarLoteSiCorresponde();
    }).catch(() => undefined);
  }

  private precargarLoteSiCorresponde(): void {
    if (this.lotePrecargadoId == null) {
      return;
    }
    const lote = this.lotes.find(l => l.id === this.lotePrecargadoId);
    this.lotePrecargadoId = null;
    if (lote) {
      this.seleccionarLote(lote);
    }
  }

  get resultadosLote(): Lote[] {
    const term = this.busquedaLote.trim().toLowerCase();
    if (!term) {
      return [];
    }
    return this.lotes.filter(l =>
      l.lote.toLowerCase().includes(term)
      || this.productoDeLote(l).toLowerCase().includes(term)
    ).slice(0, 8);
  }

  productoDeLote(lote: Lote | null | undefined): string {
    if (!lote) {
      return '';
    }
    return lote.productoNombre
      || this.productos.find(p => p.id === lote.productoId)?.nombre
      || `Producto #${lote.productoId}`;
  }

  esCadenaFrioLote(lote: Lote | null | undefined): boolean {
    if (!lote) {
      return false;
    }
    return !!this.productos.find(p => p.id === lote.productoId)?.requiereCadenaFrio;
  }

  seleccionarLote(lote: Lote): void {
    this.loteSeleccionado = lote;
    this.busquedaLote = '';
    this.origenId = null;
    this.destinoId = null;
    this.cantidad = null;
    this.cargarUbicacionesLote(lote.id!);
  }

  limpiarLoteSeleccionado(): void {
    this.loteSeleccionado = null;
    this.ubicacionesLote = [];
    this.origenId = null;
    this.destinoId = null;
    this.cantidad = null;
  }

  cargarUbicacionesLote(loteId: number): void {
    this.cargandoUbicacionesLote = true;
    this.transferenciaService.ubicacionesDeLote(loteId)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.ubicacionesLote = data || [];
          this.cargandoUbicacionesLote = false;
          this.origenId = this.origenesDisponibles[0]?.ubicacionId ?? null;
          this.destinoId = this.destinosDisponibles[0]?.ubicacionId ?? null;
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.cargandoUbicacionesLote = false;
          this.mostrarError(err?.error?.mensaje || 'No se pudieron cargar las ubicaciones del lote.');
          this.cdr.detectChanges();
        }
      });
  }

  get origenesDisponibles(): TransferenciaUbicacionStock[] {
    return this.ubicacionesLote.filter(u => u.stockDisponible > 0);
  }

  get destinosDisponibles(): TransferenciaUbicacionStock[] {
    const frio = this.esCadenaFrioLote(this.loteSeleccionado);
    return this.ubicacionesLote.filter(u =>
      u.ubicacionId !== this.origenId && (!frio || u.ubicacionTipo === 'REFRIGERADO'));
  }

  get stockOrigenSeleccionado(): number {
    return this.ubicacionesLote.find(u => u.ubicacionId === this.origenId)?.stockDisponible ?? 0;
  }

  get motivoFinal(): string {
    return this.motivoSeleccionado === 'Otro'
      ? this.motivoOtro.trim()
      : this.motivoSeleccionado.trim();
  }

  get errorCantidad(): string {
    if (this.cantidad === null || this.cantidad === undefined || (this.cantidad as any) === '') {
      return 'Ingresa la cantidad a transferir.';
    }
    const valor = Number(this.cantidad);
    if (!Number.isInteger(valor) || valor <= 0) {
      return 'La cantidad debe ser un entero mayor a cero.';
    }
    if (this.origenId != null && valor > this.stockOrigenSeleccionado) {
      return `El origen solo tiene ${this.stockOrigenSeleccionado} unidad(es) disponible(s).`;
    }
    return '';
  }

  get errorFormulario(): string {
    if (!this.loteSeleccionado) return 'Selecciona un lote.';
    if (this.cargandoUbicacionesLote) return 'Cargando ubicaciones del lote...';
    if (this.origenId == null) return 'Selecciona la ubicación de origen (debe tener stock).';
    if (this.destinoId == null) return 'Selecciona la ubicación de destino.';
    if (this.origenId === this.destinoId) return 'El origen y el destino no pueden ser la misma ubicación.';
    const errorCantidad = this.errorCantidad;
    if (errorCantidad) return errorCantidad;
    if (!this.motivoFinal) return 'El motivo es obligatorio.';
    return '';
  }

  get formularioValido(): boolean {
    return !this.errorFormulario;
  }

  get resumenFormulario(): string {
    const lote = this.loteSeleccionado;
    const origen = this.ubicacionesLote.find(u => u.ubicacionId === this.origenId);
    const destino = this.ubicacionesLote.find(u => u.ubicacionId === this.destinoId);
    if (!lote || !origen || !destino || !this.cantidad) {
      return 'Completa el lote, las ubicaciones y la cantidad para ver el resumen.';
    }
    return `Mover ${Math.trunc(Number(this.cantidad))} u. del lote ${lote.lote}`
      + ` (vence ${this.fechaMesAnio(lote.fechaVencimiento)})`
      + ` de ${origen.ubicacionCodigo} a ${destino.ubicacionCodigo}`;
  }

  async enviarFormulario(modo: 'solicitar' | 'directo'): Promise<void> {
    if (this.guardandoFormulario) {
      return;
    }
    if (!this.formularioValido) {
      Swal.fire('Revisa el formulario', this.errorFormulario, 'warning');
      return;
    }
    const request = {
      loteId: this.loteSeleccionado!.id!,
      ubicacionOrigenId: this.origenId!,
      ubicacionDestinoId: this.destinoId!,
      cantidad: Math.trunc(Number(this.cantidad)),
      motivo: this.motivoFinal
    };

    if (modo === 'directo') {
      const confirm = await Swal.fire({
        icon: 'question',
        title: 'Transferir ahora',
        html: `Se creará y completará la solicitud en un solo paso:<br><strong>${this.resumenFormulario}</strong>`,
        showCancelButton: true,
        confirmButtonText: 'Sí, transferir ahora',
        cancelButtonText: 'Cancelar',
        confirmButtonColor: '#0d9488',
        cancelButtonColor: '#6b7280'
      });
      if (!confirm.isConfirmed) {
        return;
      }
    }

    this.guardandoFormulario = true;
    const peticion = modo === 'directo'
      ? this.transferenciaService.crearYCompletar(request)
      : this.transferenciaService.solicitar(request);
    peticion.pipe(takeUntil(this.destroy$)).subscribe({
      next: (resp) => {
        this.guardandoFormulario = false;
        this.modalFormularioAbierto = false;
        this.refrescarTodo();
        Swal.fire(
          'Éxito',
          modo === 'directo'
            ? `Transferencia ${resp.codigo} completada correctamente.`
            : `Solicitud ${resp.codigo} registrada correctamente.`,
          'success');
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.guardandoFormulario = false;
        this.mostrarError(err?.error?.mensaje || 'No se pudo registrar la transferencia.');
        this.cdr.detectChanges();
      }
    });
  }

  // ==================== COMPLETAR / ANULAR ====================

  async completar(t: TransferenciaStock): Promise<void> {
    if (this.completandoId != null) {
      return;
    }
    const confirm = await Swal.fire({
      icon: 'question',
      title: 'Completar transferencia',
      html: `Se moverán <strong>${t.cantidad} u.</strong> del lote <strong>${t.loteNumero}</strong>`
        + ` de <strong>${t.ubicacionOrigenCodigo}</strong> a <strong>${t.ubicacionDestinoCodigo}</strong>.<br>`
        + 'El servidor revalidará el stock disponible.',
      showCancelButton: true,
      confirmButtonText: 'Sí, completar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#0d9488',
      cancelButtonColor: '#6b7280'
    });
    if (!confirm.isConfirmed) {
      return;
    }
    this.completandoId = t.id;
    this.transferenciaService.completar(t.id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (resp) => {
          this.completandoId = null;
          this.seleccionados.delete(t.id);
          if (this.detalle?.id === t.id) {
            this.detalle = resp;
          }
          this.refrescarTodo();
          Swal.fire('Completada', `La transferencia ${resp.codigo} se completó correctamente.`, 'success');
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.completandoId = null;
          this.mostrarError(err?.error?.mensaje || 'No se pudo completar la transferencia.');
          this.refrescarTodo();
          this.cdr.detectChanges();
        }
      });
  }

  async anular(t: TransferenciaStock): Promise<void> {
    if (this.anulandoId != null) {
      return;
    }
    const result = await Swal.fire({
      icon: 'warning',
      title: 'Anular transferencia',
      html: `La solicitud <strong>${t.codigo}</strong> pasará a ANULADA y no se moverá stock.<br>Indica el motivo:`,
      input: 'text',
      inputPlaceholder: 'Motivo de la anulación',
      inputValidator: (value) => (!value || !value.trim()) ? 'El motivo de anulación es obligatorio.' : null,
      showCancelButton: true,
      confirmButtonText: 'Sí, anular',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#dc2626',
      cancelButtonColor: '#6b7280'
    });
    if (!result.isConfirmed) {
      return;
    }
    this.anulandoId = t.id;
    this.transferenciaService.anular(t.id, { motivoAnulacion: String(result.value).trim() })
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (resp) => {
          this.anulandoId = null;
          this.seleccionados.delete(t.id);
          if (this.detalle?.id === t.id) {
            this.detalle = resp;
          }
          this.refrescarTodo();
          Swal.fire('Anulada', `La transferencia ${resp.codigo} fue anulada.`, 'success');
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.anulandoId = null;
          this.mostrarError(err?.error?.mensaje || 'No se pudo anular la transferencia.');
          this.refrescarTodo();
          this.cdr.detectChanges();
        }
      });
  }

  puedeAnular(t: TransferenciaStock): boolean {
    return t.estado === 'SOLICITADA' && (this.isAdmin || t.usuarioSolicitaId === this.usuarioId);
  }

  puedeCompletar(t: TransferenciaStock): boolean {
    return this.isAdmin && t.estado === 'SOLICITADA';
  }

  // ==================== DETALLE ====================

  abrirDetalle(t: TransferenciaStock): void {
    this.detalle = t;
    this.detalleAbierto = true;
    this.cargandoDetalle = true;
    this.distribucionDetalle = [];
    this.transferenciaService.obtener(t.id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (resp) => {
          this.detalle = resp;
          this.cargandoDetalle = false;
          this.cargarDistribucionDetalle(resp.loteId);
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.cargandoDetalle = false;
          this.mostrarError(err?.error?.mensaje || 'No se pudo cargar el detalle.');
          this.cdr.detectChanges();
        }
      });
    this.cdr.detectChanges();
  }

  cerrarDetalle(): void {
    this.detalleAbierto = false;
    this.detalle = null;
    this.distribucionDetalle = [];
    this.cdr.detectChanges();
  }

  private cargarDistribucionDetalle(loteId: number): void {
    this.ubicacionService.obtenerLoteUbicaciones(loteId)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (rows) => {
          this.distribucionDetalle = rows || [];
          this.cdr.detectChanges();
        },
        error: () => {
          this.distribucionDetalle = [];
          this.cdr.detectChanges();
        }
      });
  }

  // ==================== AYUDAS DE PRESENTACIÓN ====================

  getEstadoBadge(estado: EstadoTransferencia): string {
    const map: Record<EstadoTransferencia, string> = {
      SOLICITADA: 'trf-badge-solicitada',
      COMPLETADA: 'trf-badge-completada',
      ANULADA: 'trf-badge-anulada'
    };
    return map[estado] || 'trf-badge-anulada';
  }

  getEstadoTexto(estado: EstadoTransferencia): string {
    const map: Record<EstadoTransferencia, string> = {
      SOLICITADA: 'Solicitada',
      COMPLETADA: 'Completada',
      ANULADA: 'Anulada'
    };
    return map[estado] || estado;
  }

  antiguedad(fecha?: string | null): string {
    if (!fecha) {
      return '';
    }
    const minutos = Math.max(0, Math.floor((Date.now() - new Date(fecha).getTime()) / 60000));
    if (minutos < 1) return 'recién solicitada';
    if (minutos < 60) return `hace ${minutos} min`;
    const horas = Math.floor(minutos / 60);
    const restoMin = minutos % 60;
    if (horas < 24) return restoMin ? `hace ${horas} h ${restoMin} min` : `hace ${horas} h`;
    const dias = Math.floor(horas / 24);
    return `hace ${dias} día(s)`;
  }

  antiguedadCritica(fecha?: string | null): boolean {
    if (!fecha) {
      return false;
    }
    return Date.now() - new Date(fecha).getTime() > 4 * 60 * 60 * 1000;
  }

  diasParaVencer(fecha?: string | null): number {
    if (!fecha) {
      return Number.MAX_SAFE_INTEGER;
    }
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    const venc = new Date(fecha);
    venc.setHours(0, 0, 0, 0);
    return Math.ceil((venc.getTime() - hoy.getTime()) / (1000 * 60 * 60 * 24));
  }

  vencimientoVencido(fecha?: string | null): boolean {
    return this.diasParaVencer(fecha) < 0;
  }

  vencimientoProximo(fecha?: string | null): boolean {
    const dias = this.diasParaVencer(fecha);
    return dias >= 0 && dias <= 30;
  }

  fechaMesAnio(fecha?: string | null): string {
    if (!fecha) {
      return 'sin vencimiento';
    }
    const f = new Date(fecha);
    const mm = String(f.getMonth() + 1).padStart(2, '0');
    return `${mm}/${f.getFullYear()}`;
  }

  private cargarUbicacionesFiltro(): void {
    this.ubicacionService.listar(true)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.ubicacionesFiltro = data || [];
          this.cdr.detectChanges();
        },
        error: () => undefined
      });
  }

  private cargarUsuariosFiltro(): void {
    this.usuarioService.listar()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (data) => {
          this.usuariosFiltro = data || [];
          this.cdr.detectChanges();
        },
        error: () => undefined
      });
  }

  private fechaHoraLocal(fecha: Date): string {
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${fecha.getFullYear()}-${pad(fecha.getMonth() + 1)}-${pad(fecha.getDate())}T${pad(fecha.getHours())}:${pad(fecha.getMinutes())}:${pad(fecha.getSeconds())}`;
  }

  private mostrarError(mensaje: string): void {
    Swal.fire('Error', mensaje, 'error');
  }
}
