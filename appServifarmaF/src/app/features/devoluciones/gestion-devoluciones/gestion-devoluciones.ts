import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { forkJoin, of, catchError } from 'rxjs';
import { AuthService } from '../../../core/auth';
import { DevolucionService } from '../../../core/services/devolucion';
import { ProductoService } from '../../../core/services/producto';
import { VentaService } from '../../../core/services/venta';
import { Producto } from '../../../core/models/producto.model';
import { CobroPago, Venta } from '../../../core/models/venta.model';
import {
  Devolucion,
  DevolucionItemRequest,
  DevolucionRequest,
  EstadoProductoDevolucion,
  ItemDevolucionDisponible,
  MedioPagoDevolucion,
  VentaDevolucionDisponible
} from '../../../core/models/devolucion.model';
import Swal from 'sweetalert2';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';

import * as jsPDF from 'jspdf';
import html2canvas from 'html2canvas';

const NOMBRE_BOTICA = 'ServiFarma';
const DIRECCION_BOTICA = 'Av. Sinchi Roca, Abancay - Apurímac';
const RUC_BOTICA = '10474101156';
const TELEFONO_BOTICA = '992859321';
const LOGO_BOTICA = '/logoServifarma.jpeg';

type TipoBusqueda = 'comprobante' | 'fecha' | 'cliente';
type VistaDevoluciones = 'nueva' | 'historial';

interface FilaDevolucion {
  item: ItemDevolucionDisponible;
  seleccionado: boolean;
  cantidad: number;
  estado: EstadoProductoDevolucion;
}

interface RepartoPago {
  medioPago: MedioPagoDevolucion;
  monto: number;
  esSimulado: boolean;
}

@Component({
  selector: 'app-gestion-devoluciones',
  standalone: true,
  imports: [CommonModule, FormsModule, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './gestion-devoluciones.html',
  styleUrls: ['./gestion-devoluciones.css']
})
export class GestionDevolucionesComponent implements OnInit {

  readonly leyendaEstadosVenta: LeyendaItem[] = [
    crearLeyenda('Completada', 'exito', 'Venta cobrada, apta para devolución'),
    crearLeyenda('Pendiente', 'alerta', 'Cobro aún no confirmado'),
    crearLeyenda('Anulada', 'peligro', 'Venta anulada, no admite devolución')
  ];
  readonly leyendaEstadosPago: LeyendaItem[] = [
    crearLeyenda('Confirmado', 'exito', 'Pago aceptado'),
    crearLeyenda('Pendiente', 'alerta', 'Pago en espera de confirmación'),
    crearLeyenda('Rechazado', 'peligro', 'Pago rechazado'),
    crearLeyenda('Expirado', 'neutro', 'Tiempo de pago agotado')
  ];
  readonly leyendaEstadosDevolucion: LeyendaItem[] = [
    crearLeyenda('Aprobada', 'exito', 'Devolución autorizada y registrada'),
    crearLeyenda('Pendiente', 'alerta', 'En espera de autorización'),
    crearLeyenda('Rechazada', 'peligro', 'Devolución no autorizada')
  ];
  readonly leyendaTiposDevolucion: LeyendaItem[] = [
    crearLeyenda('Total', 'peligro', 'Se devuelve toda la venta'),
    crearLeyenda('Parcial', 'info', 'Se devuelve solo parte de los productos')
  ];

  readonly motivosFrecuentes = [
    'Producto en mal estado',
    'Producto vencido',
    'Error de cobro o cobro duplicado',
    'El cliente cambió de opinión',
    'Producto entregado incorrecto',
    'Otro'
  ];

  readonly esqueletoFilas = [1, 2, 3, 4];

  vista: VistaDevoluciones = 'nueva';
  paso: 1 | 2 | 3 = 1;

  // ===== Paso 1: búsqueda de venta =====
  tipoBusqueda: TipoBusqueda = 'comprobante';
  busquedaComprobante = '';
  busquedaCliente = '';
  busquedaInicio = '';
  busquedaFin = '';
  ventas: Venta[] = [];
  ventasFiltradas: Venta[] = [];
  cargandoVentas = false;
  errorBusqueda = '';

  // ===== Paso 2: venta seleccionada y devolución =====
  ventaSeleccionada: Venta | null = null;
  disponible: VentaDevolucionDisponible | null = null;
  pagos: CobroPago[] = [];
  filas: FilaDevolucion[] = [];
  cargandoVenta = false;
  errorVenta = '';
  esAnulacionCompleta = false;

  motivoSeleccionado = '';
  motivoOtro = '';
  errorSeleccion = '';

  // ===== Paso 3: autorización =====
  esAdmin = false;
  modalAutorizacionAbierto = false;
  usuarioAutorizador = '';
  contrasenaAutorizador = '';
  errorAutorizacion = '';
  autorizando = false;

  // ===== Resultado =====
  resultado: Devolucion | null = null;
  generandoPDF = false;

  // ===== Historial =====
  filtroHistorial = {
    inicio: '',
    fin: '',
    estado: '',
    productoId: null as number | null,
    usuarioId: null as number | null,
    texto: ''
  };
  paginaHistorial = 0;
  tamanoHistorial = 10;
  totalPaginasHistorial = 0;
  totalRegistrosHistorial = 0;
  devolucionesHistorial: Devolucion[] = [];
  cargandoHistorial = false;
  errorHistorial = '';
  productos: Producto[] = [];
  devolucionDetalle: Devolucion | null = null;

  constructor(
    private ventaService: VentaService,
    private devolucionService: DevolucionService,
    private productoService: ProductoService,
    private authService: AuthService,
    private route: ActivatedRoute,
    private cdr: ChangeDetectorRef
  ) { }

  ngOnInit(): void {
    this.esAdmin = this.authService.isAdmin();
    this.cargarVentas();
    this.cargarProductos();

    const ventaId = Number(this.route.snapshot.queryParamMap.get('ventaId'));
    if (ventaId && Number.isFinite(ventaId) && ventaId > 0) {
      this.cargarDatosVenta(ventaId);
    }
  }

  // ============================================================
  // PASO 1: BÚSQUEDA DE VENTA
  // ============================================================

  cambiarTipoBusqueda(tipo: TipoBusqueda): void {
    this.tipoBusqueda = tipo;
    this.errorBusqueda = '';
  }

  cargarVentas(): void {
    if (this.cargandoVentas) return;

    this.cargandoVentas = true;
    this.ventaService.listar().subscribe({
      next: (data: Venta[]) => {
        this.ventas = data || [];
        this.cargandoVentas = false;
        this.aplicarBusqueda();
        this.cdr.detectChanges();
      },
      error: (err: unknown) => {
        console.error('Error al cargar ventas:', err);
        this.cargandoVentas = false;
        this.errorBusqueda = 'No se pudieron cargar las ventas. Intenta nuevamente.';
        this.cdr.detectChanges();
      }
    });
  }

  cargarProductos(): void {
    this.productoService.listar().subscribe({
      next: (data: Producto[]) => {
        this.productos = data || [];
        this.cdr.detectChanges();
      },
      error: (err: unknown) => console.error('Error al cargar productos:', err)
    });
  }

  aplicarBusqueda(): void {
    const texto = this.busquedaComprobante.trim();
    const cliente = this.busquedaCliente.trim().toLowerCase();
    let filtradas = [...this.ventas];

    if (this.tipoBusqueda === 'comprobante' && texto) {
      filtradas = filtradas.filter(v => String(v.id ?? '').includes(texto));
    }

    if (this.tipoBusqueda === 'cliente' && cliente) {
      filtradas = filtradas.filter(v =>
        (v.clienteNombre || '').toLowerCase().includes(cliente)
      );
    }

    if (this.tipoBusqueda === 'fecha') {
      if (this.busquedaInicio) {
        const inicio = new Date(`${this.busquedaInicio}T00:00:00`).getTime();
        filtradas = filtradas.filter(v => new Date(v.fecha).getTime() >= inicio);
      }
      if (this.busquedaFin) {
        const fin = new Date(`${this.busquedaFin}T23:59:59`).getTime();
        filtradas = filtradas.filter(v => new Date(v.fecha).getTime() <= fin);
      }
    }

    this.ventasFiltradas = filtradas.sort(
      (a, b) => new Date(b.fecha).getTime() - new Date(a.fecha).getTime()
    );
    this.errorBusqueda = '';
    this.cdr.detectChanges();
  }

  limpiarBusqueda(): void {
    this.busquedaComprobante = '';
    this.busquedaCliente = '';
    this.busquedaInicio = '';
    this.busquedaFin = '';
    this.aplicarBusqueda();
  }

  seleccionarVenta(venta: Venta): void {
    if (!venta.id || venta.estado === 'anulada') return;
    this.cargarDatosVenta(venta.id);
  }

  private cargarDatosVenta(ventaId: number): void {
    this.cargandoVenta = true;
    this.errorVenta = '';
    this.errorSeleccion = '';
    this.errorAutorizacion = '';
    this.resultado = null;

    forkJoin({
      venta: this.ventaService.obtener(ventaId),
      disponible: this.devolucionService.consultarVenta(ventaId),
      pagos: this.ventaService.listarPagos(ventaId).pipe(
        catchError(() => of([] as CobroPago[]))
      )
    }).subscribe({
      next: ({ venta, disponible, pagos }) => {
        this.ventaSeleccionada = venta;
        this.disponible = disponible;
        this.pagos = pagos || [];
        this.construirFilas();
        this.motivoSeleccionado = '';
        this.motivoOtro = '';
        this.esAnulacionCompleta = false;
        this.cargandoVenta = false;
        this.paso = 2;
        this.cdr.detectChanges();
      },
      error: (err: unknown) => {
        console.error('Error al consultar la venta:', err);
        this.cargandoVenta = false;
        this.errorVenta = this.mensajeError(err, 'No se pudo consultar la venta seleccionada.');
        this.cdr.detectChanges();
      }
    });
  }

  private construirFilas(): void {
    const items = this.disponible?.items || [];
    this.filas = items.map(item => ({
      item,
      seleccionado: false,
      cantidad: item.cantidadDevolvible,
      estado: item.loteVencido ? 'VENCIDO' : 'APTO'
    }));
  }

  volverBuscar(): void {
    this.paso = 1;
    this.ventaSeleccionada = null;
    this.disponible = null;
    this.pagos = [];
    this.filas = [];
    this.errorSeleccion = '';
    this.esAnulacionCompleta = false;
    this.cdr.detectChanges();
  }

  // ============================================================
  // PASO 2: SELECCIÓN DE PRODUCTOS Y MOTIVO
  // ============================================================

  onSeleccionChange(fila: FilaDevolucion): void {
    this.esAnulacionCompleta = false;
    if (fila.seleccionado && (fila.cantidad == null || fila.cantidad < 1)) {
      fila.cantidad = fila.item.cantidadDevolvible;
    }
    this.errorSeleccion = '';
  }

  onCantidadChange(fila: FilaDevolucion): void {
    const maximo = fila.item.cantidadDevolvible;
    let cantidad = Number(fila.cantidad);

    if (!Number.isFinite(cantidad) || cantidad < 1) {
      cantidad = 1;
    }
    if (cantidad > maximo) {
      cantidad = maximo;
    }
    fila.cantidad = Math.trunc(cantidad);
    this.errorSeleccion = '';
  }

  onEstadoChange(fila: FilaDevolucion): void {
    if (fila.item.loteVencido) {
      fila.estado = 'VENCIDO';
    }
  }

  anularVentaCompleta(): void {
    if (!this.disponible || this.disponible.anulada) return;

    let seleccionados = 0;
    for (const fila of this.filas) {
      if (fila.item.cantidadDevolvible > 0) {
        fila.seleccionado = true;
        fila.cantidad = fila.item.cantidadDevolvible;
        fila.estado = fila.item.loteVencido ? 'VENCIDO' : 'APTO';
        seleccionados++;
      }
    }

    this.esAnulacionCompleta = seleccionados > 0;
    this.errorSeleccion = seleccionados === 0
      ? 'La venta ya no tiene productos por devolver.'
      : '';
    this.cdr.detectChanges();
  }

  limpiarSeleccion(): void {
    for (const fila of this.filas) {
      fila.seleccionado = false;
      fila.cantidad = fila.item.cantidadDevolvible;
      fila.estado = fila.item.loteVencido ? 'VENCIDO' : 'APTO';
    }
    this.esAnulacionCompleta = false;
    this.errorSeleccion = '';
    this.cdr.detectChanges();
  }

  get motivoEfectivo(): string {
    return this.motivoSeleccionado === 'Otro'
      ? this.motivoOtro.trim()
      : this.motivoSeleccionado;
  }

  get filasSeleccionadas(): FilaDevolucion[] {
    return this.filas.filter(f => f.seleccionado && f.cantidad > 0);
  }

  get montoSeleccionado(): number {
    return this.redondear(
      this.filasSeleccionadas.reduce(
        (total, fila) => total + fila.cantidad * Number(fila.item.precioUnitarioVenta || 0),
        0
      )
    );
  }

  get repartoPagos(): RepartoPago[] {
    const monto = this.montoSeleccionado;
    if (monto <= 0) return [];

    const confirmados = this.pagos.filter(p => p.estado === 'CONFIRMADO');
    const base: RepartoPago[] = confirmados.length > 0
      ? confirmados.map(p => ({
        medioPago: p.medioPago,
        monto: Number(p.monto || 0),
        esSimulado: !!p.esSimulado
      }))
      : [{
        medioPago: (this.ventaSeleccionada?.medioPago || 'efectivo') as MedioPagoDevolucion,
        monto: Number(this.ventaSeleccionada?.total || monto),
        esSimulado: false
      }];

    const totalOriginal = base.reduce((suma, p) => suma + p.monto, 0) || monto;
    let acumulado = 0;

    const partes = base.map((pago, indice) => {
      let parte: number;
      if (indice === base.length - 1) {
        parte = this.redondear(monto - acumulado);
      } else {
        parte = this.redondear((monto * pago.monto) / totalOriginal);
      }
      if (parte < 0) parte = 0;
      acumulado = this.redondear(acumulado + parte);
      return {
        medioPago: pago.medioPago,
        monto: parte,
        esSimulado: pago.esSimulado
      } as RepartoPago;
    });

    return partes.filter(p => p.monto > 0);
  }

  get efectivoCaja(): number {
    return this.redondear(
      this.repartoPagos
        .filter(p => p.medioPago === 'efectivo' && !p.esSimulado)
        .reduce((total, p) => total + p.monto, 0)
    );
  }

  get unidadesStock(): number {
    return this.filasSeleccionadas
      .filter(f => f.estado === 'APTO')
      .reduce((total, f) => total + f.cantidad, 0);
  }

  get unidadesMerma(): number {
    return this.filasSeleccionadas
      .filter(f => f.estado !== 'APTO')
      .reduce((total, f) => total + f.cantidad, 0);
  }

  get plazoVencido(): boolean {
    if (!this.disponible) return false;
    return this.diasTranscurridos > Number(this.disponible.diasLimite || 0);
  }

  get diasTranscurridos(): number {
    const referencia = this.disponible?.fechaVenta || this.ventaSeleccionada?.fecha;
    if (!referencia) return 0;
    const desde = new Date(referencia);
    desde.setHours(0, 0, 0, 0);
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    return Math.max(0, Math.floor((hoy.getTime() - desde.getTime()) / 86400000));
  }

  get diasRestantes(): number {
    if (!this.disponible) return 0;
    return Math.max(0, Number(this.disponible.diasLimite || 0) - this.diasTranscurridos);
  }

  get textoPlazo(): string {
    if (!this.disponible) return '';
    if (this.plazoVencido) {
      return `El plazo de ${this.disponible.diasLimite} días venció hace ${this.diasTranscurridos - this.disponible.diasLimite} día(s).`;
    }
    if (this.diasRestantes === 0) {
      return 'Hoy es el último día disponible para registrar la devolución.';
    }
    return `Quedan ${this.diasRestantes} día(s) de plazo (límite: ${this.disponible.diasLimite} días).`;
  }

  get sinProductosDevolvibles(): boolean {
    return !!this.disponible && this.disponible.items.every(i => i.cantidadDevolvible <= 0);
  }

  get puedeContinuar(): boolean {
    return !!this.disponible
      && !this.disponible.anulada
      && !this.plazoVencido
      && !this.sinProductosDevolvibles
      && this.filasSeleccionadas.length > 0
      && this.motivoEfectivo.length > 0
      && this.motivoEfectivo.length <= 255;
  }

  seleccionarMotivo(motivo: string): void {
    this.motivoSeleccionado = motivo;
    this.errorSeleccion = '';
  }

  // ============================================================
  // PASO 3: AUTORIZACIÓN
  // ============================================================

  abrirAutorizacion(): void {
    if (this.autorizando) return;

    const error = this.validarDevolucion();
    if (error) {
      this.errorSeleccion = error;
      this.cdr.detectChanges();
      return;
    }

    this.errorSeleccion = '';
    this.errorAutorizacion = '';
    this.usuarioAutorizador = '';
    this.contrasenaAutorizador = '';
    this.modalAutorizacionAbierto = true;
    this.paso = 3;
    this.cdr.detectChanges();
  }

  cerrarAutorizacion(): void {
    if (this.autorizando) return;
    this.modalAutorizacionAbierto = false;
    this.limpiarCredenciales();
    this.paso = this.resultado ? 3 : 2;
    this.cdr.detectChanges();
  }

  get puedeConfirmarAutorizacion(): boolean {
    if (this.autorizando) return false;
    if (!this.contrasenaAutorizador) return false;
    if (!this.esAdmin && !this.usuarioAutorizador.trim()) return false;
    return true;
  }

  confirmarAutorizacion(): void {
    if (this.autorizando || !this.validarDevolucion()) return;
    if (!this.puedeConfirmarAutorizacion) {
      this.errorAutorizacion = this.esAdmin
        ? 'Ingresa tu contraseña de administrador.'
        : 'Ingresa el usuario y la contraseña de un administrador.';
      return;
    }

    const request = this.construirRequest();
    if (!request) return;

    this.autorizando = true;
    this.errorAutorizacion = '';

    this.devolucionService.registrar(request).subscribe({
      next: (respuesta: Devolucion) => {
        this.autorizando = false;
        this.resultado = respuesta;
        this.modalAutorizacionAbierto = false;
        this.paso = 3;
        this.limpiarCredenciales();
        this.cdr.detectChanges();
      },
      error: (err: unknown) => {
        this.autorizando = false;
        this.contrasenaAutorizador = '';
        this.errorAutorizacion = this.mensajeError(
          err,
          'No se pudo registrar la devolución. Verifica los datos e inténtalo nuevamente.'
        );
        this.cdr.detectChanges();
      }
    });
  }

  private validarDevolucion(): string {
    if (!this.ventaSeleccionada || !this.disponible) {
      return 'Selecciona una venta antes de continuar.';
    }
    if (this.disponible.anulada) {
      return 'Esta venta ya fue anulada y no admite nuevas devoluciones.';
    }
    if (this.plazoVencido) {
      return 'El plazo máximo para devolver esta venta ya venció.';
    }
    if (this.sinProductosDevolvibles) {
      return 'La venta ya no tiene productos por devolver.';
    }
    if (this.filasSeleccionadas.length === 0) {
      return 'Selecciona al menos un producto y su cantidad a devolver.';
    }

    for (const fila of this.filasSeleccionadas) {
      if (!Number.isInteger(fila.cantidad) || fila.cantidad < 1) {
        return `La cantidad de "${fila.item.productoNombre}" debe ser mayor a cero.`;
      }
      if (fila.cantidad > fila.item.cantidadDevolvible) {
        return `La cantidad de "${fila.item.productoNombre}" supera lo devolvible (${fila.item.cantidadDevolvible}).`;
      }
    }

    if (!this.motivoEfectivo) {
      return 'Selecciona o escribe el motivo de la devolución.';
    }
    if (this.motivoEfectivo.length > 255) {
      return 'El motivo no puede superar los 255 caracteres.';
    }

    return '';
  }

  private construirRequest(): DevolucionRequest | null {
    if (!this.ventaSeleccionada?.id) return null;

    const items: DevolucionItemRequest[] = this.filasSeleccionadas.map(fila => ({
      detalleVentaId: fila.item.detalleVentaId,
      cantidad: fila.cantidad,
      estadoProducto: fila.estado
    }));

    return {
      ventaId: this.ventaSeleccionada.id,
      motivo: this.motivoEfectivo,
      usuarioAutorizador: this.esAdmin ? null : this.usuarioAutorizador.trim(),
      contrasenaAutorizador: this.contrasenaAutorizador,
      items
    };
  }

  private limpiarCredenciales(): void {
    this.usuarioAutorizador = '';
    this.contrasenaAutorizador = '';
    this.errorAutorizacion = '';
  }

  // ============================================================
  // RESULTADO
  // ============================================================

  nuevaDevolucion(): void {
    this.vista = 'nueva';
    this.paso = 1;
    this.resultado = null;
    this.ventaSeleccionada = null;
    this.disponible = null;
    this.pagos = [];
    this.filas = [];
    this.motivoSeleccionado = '';
    this.motivoOtro = '';
    this.esAnulacionCompleta = false;
    this.errorSeleccion = '';
    this.errorVenta = '';
    this.errorAutorizacion = '';
    this.limpiarCredenciales();
    this.cdr.detectChanges();
  }

  irHistorial(): void {
    this.vista = 'historial';
    this.paso = 1;
    this.cargarHistorial();
    this.cdr.detectChanges();
  }

  irNueva(): void {
    if (this.resultado) {
      this.nuevaDevolucion();
      return;
    }
    this.vista = 'nueva';
    this.paso = this.ventaSeleccionada ? 2 : 1;
    this.cdr.detectChanges();
  }

  // ============================================================
  // HISTORIAL
  // ============================================================

  cargarHistorial(): void {
    if (this.cargandoHistorial) return;

    this.cargandoHistorial = true;
    this.errorHistorial = '';

    this.devolucionService.listar({
      inicio: this.filtroHistorial.inicio ? `${this.filtroHistorial.inicio}T00:00:00` : undefined,
      fin: this.filtroHistorial.fin ? `${this.filtroHistorial.fin}T23:59:59` : undefined,
      estado: this.filtroHistorial.estado || undefined,
      productoId: this.filtroHistorial.productoId,
      usuarioId: this.filtroHistorial.usuarioId,
      pagina: this.paginaHistorial,
      tamano: this.tamanoHistorial
    }).subscribe({
      next: (pagina) => {
        this.devolucionesHistorial = pagina.contenido || [];
        this.totalRegistrosHistorial = Number(pagina.totalRegistros || 0);
        this.totalPaginasHistorial = Number(pagina.totalPaginas || 0);
        this.cargandoHistorial = false;
        this.cdr.detectChanges();
      },
      error: (err: unknown) => {
        console.error('Error al cargar devoluciones:', err);
        this.cargandoHistorial = false;
        this.errorHistorial = this.mensajeError(err, 'No se pudo cargar el historial de devoluciones.');
        this.cdr.detectChanges();
      }
    });
  }

  aplicarFiltrosHistorial(): void {
    this.paginaHistorial = 0;
    this.cargarHistorial();
  }

  limpiarFiltrosHistorial(): void {
    this.filtroHistorial = {
      inicio: '',
      fin: '',
      estado: '',
      productoId: null,
      usuarioId: null,
      texto: ''
    };
    this.aplicarFiltrosHistorial();
  }

  cambiarPaginaHistorial(pagina: number): void {
    if (pagina < 0 || (this.totalPaginasHistorial > 0 && pagina >= this.totalPaginasHistorial)) {
      return;
    }
    this.paginaHistorial = pagina;
    this.cargarHistorial();
  }

  get devolucionesFiltradas(): Devolucion[] {
    const texto = this.filtroHistorial.texto.trim().toLowerCase();
    if (!texto) return this.devolucionesHistorial;

    return this.devolucionesHistorial.filter(d => {
      const productos = (d.detalles || []).map(x => x.productoNombre).join(' ');
      const contenido = [
        d.id,
        d.ventaId,
        d.motivo,
        d.tipo,
        d.estado,
        d.usuarioSolicitanteNombre,
        d.usuarioAutorizadorNombre || '',
        productos
      ].join(' ').toLowerCase();
      return contenido.includes(texto);
    });
  }

  get rangoHistorialTexto(): string {
    if (this.totalRegistrosHistorial === 0) return 'Sin resultados';
    const desde = this.paginaHistorial * this.tamanoHistorial + 1;
    const hasta = desde + this.devolucionesHistorial.length - 1;
    return `Mostrando ${desde} - ${hasta} de ${this.totalRegistrosHistorial} devoluciones`;
  }

  verDetalle(devolucion: Devolucion): void {
    this.devolucionDetalle = devolucion;
    this.devolucionService.obtener(devolucion.id).subscribe({
      next: (detalle) => {
        this.devolucionDetalle = detalle;
        this.cdr.detectChanges();
      },
      error: () => {
        this.devolucionDetalle = devolucion;
        this.cdr.detectChanges();
      }
    });
  }

  cerrarDetalle(): void {
    this.devolucionDetalle = null;
  }

  // ============================================================
  // HELPERS DE PRESENTACIÓN
  // ============================================================

  numeroVenta(ventaId: number): string {
    return String(ventaId ?? 0).padStart(6, '0');
  }

  numeroComprobante(venta: Venta): string {
    return this.numeroVenta(venta.id ?? 0);
  }

  nombreClienteVenta(venta: Venta | null): string {
    return venta?.clienteNombre || 'Público general';
  }

  estadoVentaBadge(estado: string): string {
    const mapa: Record<string, string> = {
      completada: 'text-bg-success',
      anulada: 'text-bg-danger',
      pendiente: 'text-bg-warning'
    };
    return mapa[estado] || 'text-bg-secondary';
  }

  estadoDevolucionBadge(estado: string): string {
    const mapa: Record<string, string> = {
      APROBADA: 'text-bg-success',
      PENDIENTE: 'text-bg-warning',
      RECHAZADA: 'text-bg-danger'
    };
    return mapa[(estado || '').toUpperCase()] || 'text-bg-secondary';
  }

  estadoDevolucionTexto(estado: string): string {
    const mapa: Record<string, string> = {
      APROBADA: 'Aprobada',
      PENDIENTE: 'Pendiente',
      RECHAZADA: 'Rechazada'
    };
    return mapa[(estado || '').toUpperCase()] || 'Sin estado';
  }

  medioTexto(medio: string): string {
    const mapa: Record<string, string> = {
      efectivo: 'Efectivo',
      tarjeta: 'Tarjeta',
      transferencia: 'Transferencia',
      yape: 'Yape'
    };
    return mapa[medio] || medio;
  }

  medioIcono(medio: string): string {
    switch (medio) {
      case 'yape': return 'bi-phone';
      case 'transferencia': return 'bi-bank';
      case 'tarjeta': return 'bi-credit-card';
      default: return 'bi-cash-coin';
    }
  }

  estadoProductoTexto(estado: string): string {
    const mapa: Record<string, string> = {
      APTO: 'Apto',
      DANADO: 'Dañado / Vencido',
      VENCIDO: 'Vencido'
    };
    return mapa[(estado || '').toUpperCase()] || estado;
  }

  destinoTexto(destino: string): string {
    return (destino || '').toUpperCase() === 'STOCK' ? 'Vuelve a stock' : 'Va a merma';
  }

  estadoPagoBadge(estado?: string): string {
    const mapa: Record<string, string> = {
      PENDIENTE: 'text-bg-warning',
      CONFIRMADO: 'text-bg-success',
      RECHAZADO: 'text-bg-danger',
      EXPIRADO: 'text-bg-secondary'
    };
    return mapa[estado || ''] || 'text-bg-secondary';
  }

  estadoPagoTexto(estado?: string): string {
    const mapa: Record<string, string> = {
      PENDIENTE: 'Pendiente',
      CONFIRMADO: 'Confirmado',
      RECHAZADO: 'Rechazado',
      EXPIRADO: 'Expirado'
    };
    return mapa[estado || ''] || 'Sin estado';
  }

  private redondear(valor: number): number {
    return Math.round((Number(valor) + Number.EPSILON) * 100) / 100;
  }

  private mensajeError(err: unknown, respaldo: string): string {
    const error = err as { status?: number; error?: { mensaje?: string; message?: string } };
    const mensaje = error?.error?.mensaje || error?.error?.message;

    if (mensaje) return mensaje;
    if (error?.status === 401 || error?.status === 403) {
      return 'Credenciales de administrador inválidas o sin permiso para autorizar la devolución.';
    }
    if (error?.status === 0) {
      return 'No se pudo conectar con el servidor. Verifica tu conexión.';
    }
    return respaldo;
  }

  // ============================================================
  // COMPROBANTE PDF
  // ============================================================

  exportarComprobantePDF(devolucion?: Devolucion): void {
    if (this.generandoPDF) return;

    const datos = devolucion ?? this.resultado;
    if (!datos) return;

    this.generandoPDF = true;
    const content = document.createElement('div');
    content.innerHTML = this.construirHtmlComprobante(datos);
    content.style.position = 'absolute';
    content.style.left = '-9999px';
    content.style.top = '0';
    content.style.width = '340px';
    document.body.appendChild(content);

    html2canvas(content, {
      scale: 2,
      useCORS: true,
      backgroundColor: '#ffffff',
      logging: false
    }).then((canvas) => {
      const imgData = canvas.toDataURL('image/png');
      const doc = new jsPDF.jsPDF('p', 'mm', 'a4');
      const imgWidth = 120;
      const imgHeight = (canvas.height * imgWidth) / canvas.width;

      doc.addImage(imgData, 'PNG', 10, 10, imgWidth, imgHeight);
      const pdfBlob = doc.output('blob');
      const url = URL.createObjectURL(pdfBlob);
      window.open(url, '_blank');
      URL.revokeObjectURL(url);

      if (content.parentNode) document.body.removeChild(content);
      this.generandoPDF = false;
      this.cdr.detectChanges();
    }).catch((error) => {
      console.error('Error al generar el comprobante:', error);
      if (content.parentNode) document.body.removeChild(content);
      this.generandoPDF = false;
      this.cdr.detectChanges();
      Swal.fire({
        title: 'Error',
        text: 'No se pudo generar el comprobante de la devolución.',
        icon: 'error',
        customClass: { popup: 'swal-farmaceutico' }
      });
    });
  }

  private construirHtmlComprobante(d: Devolucion): string {
    const fecha = d.fecha ? new Date(d.fecha) : new Date();
    const filas = (d.detalles || []).map(item => `
      <tr>
        <td style="padding:4px 2px;text-align:center;">${item.cantidad}</td>
        <td style="padding:4px 2px;">${this.escapar(item.productoNombre)}<br><span style="font-size:0.62rem;color:#64748b;">Lote ${this.escapar(item.lote)} · ${this.estadoProductoTexto(item.estadoProducto)}</span></td>
        <td style="padding:4px 2px;text-align:right;">${Number(item.montoDevuelto || 0).toFixed(2)}</td>
      </tr>
    `).join('');

    const pagos = (d.pagos || []).map(pago => `
      <div style="display:flex;justify-content:space-between;">
        <span>${this.medioTexto(pago.medioPago)}${pago.esSimulado ? ' (simulado)' : ''}</span>
        <span>S/ ${Number(pago.monto || 0).toFixed(2)}</span>
      </div>
    `).join('');

    return `
      <div style="width:340px;font-family:'Courier New',monospace;padding:18px;background:#ffffff;color:#1e293b;">
        <div style="text-align:center;margin-bottom:10px;">
          <img src="${LOGO_BOTICA}" style="max-width:70px;max-height:70px;object-fit:contain;margin-bottom:6px;" />
          <div style="font-size:1.15rem;font-weight:bold;letter-spacing:1px;color:#0d9488;">${NOMBRE_BOTICA}</div>
          <div style="font-size:0.7rem;color:#475569;">${DIRECCION_BOTICA}</div>
          <div style="font-size:0.7rem;color:#475569;">RUC: ${RUC_BOTICA} · Telf: ${TELEFONO_BOTICA}</div>
        </div>

        <div style="border-top:1px dashed #94a3b8;margin:8px 0;"></div>

        <div style="text-align:center;font-weight:bold;font-size:0.85rem;letter-spacing:0.08em;">COMPROBANTE DE DEVOLUCIÓN</div>

        <div style="font-size:0.78rem;line-height:1.6;margin-top:8px;">
          <div><strong>Devolución:</strong> #${String(d.id ?? 0).padStart(6, '0')}</div>
          <div><strong>Venta:</strong> #${String(d.ventaId ?? 0).padStart(6, '0')}</div>
          <div><strong>Fecha:</strong> ${fecha.toLocaleString('es-PE')}</div>
          <div><strong>Tipo:</strong> ${this.escapar(d.tipo)}</div>
          <div><strong>Solicitó:</strong> ${this.escapar(d.usuarioSolicitanteNombre || '-')}</div>
          <div><strong>Autorizó:</strong> ${this.escapar(d.usuarioAutorizadorNombre || '-')}</div>
        </div>

        <div style="border-top:1px dashed #94a3b8;margin:8px 0;"></div>

        <table style="width:100%;border-collapse:collapse;font-size:0.75rem;">
          <thead>
            <tr style="border-bottom:1px solid #1e293b;">
              <th style="text-align:center;padding:4px 2px;">Cant.</th>
              <th style="text-align:left;padding:4px 2px;">Producto</th>
              <th style="text-align:right;padding:4px 2px;">Importe</th>
            </tr>
          </thead>
          <tbody>${filas}</tbody>
        </table>

        <div style="border-top:1px dashed #94a3b8;margin:8px 0;"></div>

        <div style="font-size:0.8rem;">
          <div style="display:flex;justify-content:space-between;font-weight:bold;font-size:0.95rem;">
            <span>TOTAL DEVUELTO</span><span>S/ ${Number(d.montoDevuelto || 0).toFixed(2)}</span>
          </div>
        </div>

        <div style="border-top:1px dashed #94a3b8;margin:8px 0;"></div>

        <div style="font-size:0.76rem;">
          <div style="font-weight:bold;margin-bottom:4px;">Reintegro por medio de pago</div>
          ${pagos || '<div>Sin pagos registrados</div>'}
        </div>

        <div style="border-top:1px dashed #94a3b8;margin:8px 0;"></div>

        <div style="font-size:0.74rem;">
          <div><strong>Nota de crédito:</strong> ${this.escapar(d.notaCredito?.numero || 'No aplica')}</div>
          <div><strong>Motivo:</strong> ${this.escapar(d.motivo || '-')}</div>
        </div>

        <div style="text-align:center;margin-top:14px;">
          <div style="font-size:0.82rem;font-weight:bold;color:#0d9488;">Comprobante interno de devolución</div>
          <div style="font-size:0.66rem;color:#94a3b8;margin-top:2px;">Conserve este documento</div>
        </div>
      </div>
    `;
  }

  private escapar(valor: string): string {
    return String(valor ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
  }
}
