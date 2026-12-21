import { ChangeDetectorRef, Component, HostListener, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import Swal from 'sweetalert2';
import { AuthService } from '../../../core/auth';
import { OrdenCompra, OrdenCompraDetalle, RegistroCompraLineaRequest } from '../../../core/models/orden-compra.model';
import { Producto } from '../../../core/models/producto.model';
import { Proveedor } from '../../../core/models/proveedor.model';
import { Ubicacion, UbicacionCantidad } from '../../../core/models/ubicacion.model';
import { OrdenCompraService } from '../../../core/services/orden-compra';
import { ProductoService } from '../../../core/services/producto';
import { ProveedorService } from '../../../core/services/proveedor';
import { UbicacionService } from '../../../core/services/ubicacion';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';

interface LineaForm extends RegistroCompraLineaRequest {
  productoNombre: string;
  productoBusqueda: string;
  productoAbierto: boolean;
  productoResaltado: number;
}

const MAX_SUGERENCIAS = 12;

@Component({
  selector: 'app-registro-compra',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './registro-compra.html',
  styleUrls: ['./registro-compra.css']
})
export class RegistroCompraComponent implements OnInit {
  vista: 'registrar' | 'recepcionar' = 'recepcionar';
  cargando = false;
  guardando = false;
  umbralMeses = 6;

  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Borrador', 'alerta', 'Registrada, aún no enviada al proveedor'),
    crearLeyenda('Enviada', 'info', 'Enviada al proveedor, pendiente de recepción'),
    crearLeyenda('Recibida', 'exito', 'Mercadería recibida e ingresada al stock'),
    crearLeyenda('Anulada', 'neutro', 'Compra cancelada, no afecta al stock')
  ];
  readonly leyendaRecepcion: LeyendaItem[] = [
    crearLeyenda('Pendiente', 'alerta', 'Aún no se ha recibido mercadería'),
    crearLeyenda('Parcial', 'info', 'Se recibió solo parte de la mercadería'),
    crearLeyenda('Recibida', 'exito', 'Mercadería recibida por completo')
  ];

  proveedores: Proveedor[] = [];
  productos: Producto[] = [];
  comprasPendientes: OrdenCompra[] = [];
  compraSeleccionada: OrdenCompra | null = null;

  proveedorId: number | null = null;
  proveedorSeleccionado: Proveedor | null = null;
  proveedorBusqueda = '';
  proveedorAbierto = false;
  proveedorResaltado = 0;
  numeroFactura = '';
  notas = '';
  lineas: LineaForm[] = [];
  recepcionCantidades: Record<number, number> = {};
  recepcionPrecios: Record<number, number | null> = {};
  ubicacionesActivas: Ubicacion[] = [];
  recepcionUbicaciones: Record<number, number | null> = {};
  recepcionRepartoActivo: Record<number, boolean> = {};
  recepcionDistribuciones: Record<number, UbicacionCantidad[]> = {};
  loteModalAbierto = false;
  loteEditandoIndice: number | null = null;
  loteForm: LineaForm | null = null;
  formularioEnviado = false;
  loteModalEnviado = false;
  siguienteSecuenciaLote: number | null = null;

  constructor(
    private ordenCompraService: OrdenCompraService,
    private proveedorService: ProveedorService,
    private productoService: ProductoService,
    private ubicacionService: UbicacionService,
    public authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.cargarCatalogos();
    this.cargarUmbral();
    this.cargarUbicacionesActivas();
    this.cargarSiguienteFactura();
    this.cargarSiguienteCodigoLote();
    this.cargarComprasPendientes();
  }

  @HostListener('document:keydown.escape')
  cerrarModalConEscape(): void {
    if (this.loteModalAbierto) this.cerrarModalLote();
  }

  cargarSiguienteFactura(): void {
    this.ordenCompraService.obtenerSiguienteFactura().subscribe({
      next: (r) => { this.numeroFactura = r?.numeroFactura || ''; this.cdr.detectChanges(); },
      error: () => { this.numeroFactura = ''; }
    });
  }

  cargarSiguienteCodigoLote(): void {
    this.ordenCompraService.obtenerSiguienteCodigoLote().subscribe({
      next: (r) => {
        this.siguienteSecuenciaLote = this.secuenciaDeCodigoLote(r?.codigoLote);
        this.cdr.detectChanges();
      },
      error: () => { this.siguienteSecuenciaLote = null; }
    });
  }

  private secuenciaDeCodigoLote(codigo: string | null | undefined): number | null {
    const m = /^LOTE-\d{4}-(\d+)$/.exec((codigo || '').trim());
    return m ? Number(m[1]) : null;
  }

  private formatoCodigoLote(secuencia: number): string {
    return `LOTE-${new Date().getFullYear()}-${String(secuencia).padStart(6, '0')}`;
  }

  /** Código propuesto para un lote nuevo: nunca repite uno ya agregado en el formulario. */
  private proponerCodigoLote(): string {
    if (this.siguienteSecuenciaLote === null) return '';
    const existentes = this.lineas
      .map(l => this.secuenciaDeCodigoLote(l.lote))
      .filter((n): n is number => n !== null);
    const secuencia = existentes.length
      ? Math.max(this.siguienteSecuenciaLote, Math.max(...existentes) + 1)
      : this.siguienteSecuenciaLote;
    return this.formatoCodigoLote(secuencia);
  }

  cargarUbicacionesActivas(): void {
    this.ubicacionService.listar(true).subscribe({
      next: (data) => {
        this.ubicacionesActivas = data || [];
        if (this.compraSeleccionada) this.inicializarRecepcionUbicaciones();
        this.cdr.detectChanges();
      },
      error: () => { this.ubicacionesActivas = []; }
    });
  }

  get esAdmin(): boolean {
    return (this.authService.getRol() || '').toLowerCase() === 'admin';
  }

  get totalCompra(): number {
    return this.lineas.reduce((acc, l) => acc + (Number(l.cantidad) || 0) * (Number(l.costoUnitario) || 0), 0);
  }

  subtotal(l: LineaForm): number {
    return (Number(l.cantidad) || 0) * (Number(l.costoUnitario) || 0);
  }

  cargarCatalogos(): void {
    this.proveedorService.listar().subscribe({
      next: (data) => { this.proveedores = data || []; this.cdr.detectChanges(); },
      error: () => this.mostrarError('No se pudieron cargar los proveedores.')
    });
    this.productoService.listar().subscribe({
      next: (data) => {
        this.productos = (data || []).filter(p => p.id);
        if (this.compraSeleccionada) this.inicializarRecepcionUbicaciones();
        this.cdr.detectChanges();
      },
      error: () => this.mostrarError('No se pudieron cargar los productos.')
    });
  }

  cargarUmbral(): void {
    this.ordenCompraService.obtenerUmbralVencimiento().subscribe({
      next: (r) => { this.umbralMeses = r?.mesesMinimos ?? 6; this.cdr.detectChanges(); },
      error: () => { this.umbralMeses = 6; }
    });
  }

  cambiarVista(v: 'registrar' | 'recepcionar'): void {
    this.vista = v;
    if (v === 'recepcionar') this.cargarComprasPendientes();
  }

  crearLineaVacia(): LineaForm {
    return {
      productoId: 0, productoNombre: '', productoBusqueda: '', productoAbierto: false,
      productoResaltado: 0, lote: '', fechaVencimiento: '',
      cantidad: 1, costoUnitario: 0, precioVenta: undefined
    };
  }

  agregarLinea(): void {
    this.lineas.push(this.crearLineaVacia());
  }

  // ------------------------------------------- modal "Nuevo lote" (centrado)

  abrirModalNuevoLote(): void {
    this.loteModalEnviado = false;
    this.loteForm = this.crearLineaVacia();
    this.loteForm.lote = this.proponerCodigoLote();
    this.loteEditandoIndice = null;
    this.loteModalAbierto = true;
  }

  nuevoLoteDesdeRecepcion(): void {
    this.cambiarVista('registrar');
    this.abrirModalNuevoLote();
  }

  abrirModalEditarLote(i: number): void {
    this.loteModalEnviado = false;
    this.loteForm = { ...this.lineas[i], productoAbierto: false };
    this.loteEditandoIndice = i;
    this.loteModalAbierto = true;
  }

  cerrarModalLote(): void {
    this.loteModalEnviado = false;
    this.loteModalAbierto = false;
    this.loteEditandoIndice = null;
    this.loteForm = null;
  }

  guardarLoteModal(): void {
    if (!this.loteForm) return;
    this.loteModalEnviado = true;
    const error = this.validarLinea(this.loteForm);
    if (error) { this.mostrarError(error); return; }
    const linea: LineaForm = { ...this.loteForm, lote: this.loteForm.lote.trim(), productoAbierto: false };
    if (this.loteEditandoIndice !== null) {
      this.lineas[this.loteEditandoIndice] = linea;
    } else {
      this.lineas.push(linea);
    }
    this.cerrarModalLote();
    this.cdr.detectChanges();
  }

  // ------------------------------------------------- autocompletado proveedor / producto

  private normalizarTexto(valor: string | null | undefined): string {
    return (valor || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .trim();
  }

  private coincide(texto: string, ...campos: Array<string | null | undefined>): boolean {
    return campos.some(c => this.normalizarTexto(c).includes(texto));
  }

  get proveedoresVisibles(): Proveedor[] {
    const q = this.normalizarTexto(this.proveedorBusqueda);
    const filtrados = !q
      ? this.proveedores
      : this.proveedores.filter(p => this.coincide(q, p.razonSocial, p.ruc, p.contacto, p.email, p.region));
    return filtrados.slice(0, MAX_SUGERENCIAS);
  }

  alEscribirProveedor(): void {
    this.proveedorAbierto = true;
    this.proveedorResaltado = 0;
    if (this.proveedorBusqueda !== this.proveedorSeleccionado?.razonSocial) {
      this.proveedorSeleccionado = null;
      this.proveedorId = null;
    }
  }

  seleccionarProveedor(p: Proveedor): void {
    this.proveedorSeleccionado = p;
    this.proveedorId = p.id ?? null;
    this.proveedorBusqueda = p.razonSocial;
    this.proveedorAbierto = false;
    this.proveedorResaltado = 0;
  }

  alTeclarProveedor(event: KeyboardEvent): void {
    const visibles = this.proveedoresVisibles;
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      this.proveedorAbierto = true;
      if (!visibles.length) return;
      const paso = event.key === 'ArrowDown' ? 1 : -1;
      this.proveedorResaltado = (this.proveedorResaltado + paso + visibles.length) % visibles.length;
    } else if (event.key === 'Enter' && this.proveedorAbierto && visibles[this.proveedorResaltado]) {
      event.preventDefault();
      this.seleccionarProveedor(visibles[this.proveedorResaltado]);
    } else if (event.key === 'Escape') {
      this.proveedorAbierto = false;
    }
  }

  productosVisibles(linea: LineaForm): Producto[] {
    const q = this.normalizarTexto(linea.productoBusqueda);
    const filtrados = !q
      ? this.productos
      : this.productos.filter(p =>
          this.coincide(q, p.nombre, p.codigoBarras, p.principioActivo, p.fabricanteNombre, p.categoriaNombre));
    return filtrados.slice(0, MAX_SUGERENCIAS);
  }

  hayAutocompleteAbierto(): boolean {
    return this.proveedorAbierto || this.lineas.some(l => l.productoAbierto) || !!this.loteForm?.productoAbierto;
  }

  alEscribirProducto(linea: LineaForm): void {
    linea.productoAbierto = true;
    linea.productoResaltado = 0;
    if (linea.productoBusqueda !== linea.productoNombre) {
      linea.productoId = 0;
      linea.productoNombre = '';
    }
  }

  seleccionarProducto(linea: LineaForm, p: Producto): void {
    linea.productoId = p.id ?? 0;
    linea.productoNombre = p.nombre;
    linea.productoBusqueda = p.nombre;
    linea.productoAbierto = false;
    linea.productoResaltado = 0;
    this.onProductoChange(linea);
  }

  alTeclarProducto(event: KeyboardEvent, linea: LineaForm): void {
    const visibles = this.productosVisibles(linea);
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      linea.productoAbierto = true;
      if (!visibles.length) return;
      const paso = event.key === 'ArrowDown' ? 1 : -1;
      linea.productoResaltado = (linea.productoResaltado + paso + visibles.length) % visibles.length;
    } else if (event.key === 'Enter' && linea.productoAbierto && visibles[linea.productoResaltado]) {
      event.preventDefault();
      this.seleccionarProducto(linea, visibles[linea.productoResaltado]);
    } else if (event.key === 'Escape') {
      linea.productoAbierto = false;
    }
  }

  quitarLinea(i: number): void {
    this.lineas.splice(i, 1);
  }

  onProductoChange(linea: LineaForm): void {
    const p = this.productos.find(x => x.id === Number(linea.productoId));
    linea.productoNombre = p?.nombre || '';
    if (p && !linea.costoUnitario) linea.costoUnitario = Number(p.precioVentaActual) || 0;
    if (p && (linea.precioVenta === undefined || linea.precioVenta === null)) {
      linea.precioVenta = Number(p.precioVentaActual) || undefined;
    }
  }

  productoPrecioActual(productoId: number): number {
    return Number(this.productos.find(x => x.id === productoId)?.precioVentaActual) || 0;
  }

  private normalizarPrecio(valor: number | string | null | undefined): number | null {
    if (valor === undefined || valor === null || valor === '') return null;
    const numero = Number(valor);
    return Number.isFinite(numero) && numero >= 0 ? numero : null;
  }

  mesesHasta(vencimiento: string): number | null {
    if (!vencimiento) return null;
    const hoy = new Date(); hoy.setHours(0,0,0,0);
    const v = new Date(vencimiento + 'T00:00:00');
    return (v.getFullYear() - hoy.getFullYear()) * 12 + (v.getMonth() - hoy.getMonth());
  }

  vencimientoCorto(vencimiento: string): boolean {
    const m = this.mesesHasta(vencimiento);
    return m !== null && m < this.umbralMeses;
  }

  registrarCompra(): void {
    this.formularioEnviado = true;
    const error = this.validarFormulario();
    if (error) { this.mostrarError(error); return; }

    const hayCorto = this.lineas.some(l => this.vencimientoCorto(l.fechaVencimiento));
    if (hayCorto && !this.esAdmin) {
      this.mostrarError(`Hay lotes con menos de ${this.umbralMeses} meses de vigencia. Solo un administrador puede autorizar su registro.`);
      return;
    }

    const ejecutar = () => {
      this.guardando = true;
      this.ordenCompraService.crearCompra({
        proveedorId: Number(this.proveedorId),
        numeroFactura: this.numeroFactura?.trim() || null,
        notas: this.notas?.trim() || null,
        lineas: this.lineas.map(l => ({
          productoId: Number(l.productoId),
          lote: l.lote.trim(),
          fechaVencimiento: l.fechaVencimiento,
          cantidad: Number(l.cantidad),
          costoUnitario: Number(l.costoUnitario),
          precioVenta: this.normalizarPrecio(l.precioVenta)
        }))
      }).subscribe({
        next: (oc) => {
          this.guardando = false;
          Swal.fire({
            icon: 'success', title: 'Compra registrada',
            text: `Compra ${oc.numero || ''} registrada correctamente. Factura/guía: ${oc.numeroFactura || 'automática'}.`
          });
          this.limpiarFormulario();
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.guardando = false;
          this.cargarSiguienteFactura();
          this.cargarSiguienteCodigoLote();
          this.mostrarError(err?.error?.mensaje || 'No se pudo registrar la compra.');
        }
      });
    };

    if (hayCorto && this.esAdmin) {
      Swal.fire({
        icon: 'warning', title: 'Vencimiento corto',
        text: `Uno o más lotes vencen en menos de ${this.umbralMeses} meses. Como administrador, puede autorizar el registro.`,
        showCancelButton: true, confirmButtonText: 'Autorizar y registrar', cancelButtonText: 'Cancelar'
      }).then(r => { if (r.isConfirmed) ejecutar(); });
      return;
    }
    ejecutar();
  }

  private validarLinea(l: LineaForm): string | null {
    if (!l.productoId) return 'Seleccione un producto.';
    // El código de lote es automático (LOTE-año-secuencia) y no editable:
    // si la vista previa no cargó, el backend lo genera al registrar.
    if (!l.fechaVencimiento) return 'Ingrese la fecha de vencimiento.';
    if (this.mesesHasta(l.fechaVencimiento)! < 0) return 'La fecha de vencimiento ya pasó.';
    if (!l.cantidad || Number(l.cantidad) <= 0) return 'La cantidad debe ser mayor a cero.';
    if (!l.costoUnitario || Number(l.costoUnitario) <= 0) return 'El costo unitario debe ser mayor a cero.';
    if (l.precioVenta !== undefined && l.precioVenta !== null && Number(l.precioVenta) < 0) {
      return 'El precio de venta no puede ser negativo.';
    }
    return null;
  }

  validarFormulario(): string | null {
    if (!this.proveedorId || !this.proveedorSeleccionado) return 'Escriba el nombre del proveedor y selecciónelo de la lista.';
    if (!this.lineas.length) return 'Agregue al menos un lote con el botón "Nuevo lote".';
    for (let i = 0; i < this.lineas.length; i++) {
      const error = this.validarLinea(this.lineas[i]);
      if (error) return `Lote ${i + 1}: ${error}`;
    }
    return null;
  }

  limpiarFormulario(): void {
    this.formularioEnviado = false;
    this.proveedorId = null;
    this.proveedorSeleccionado = null;
    this.proveedorBusqueda = '';
    this.proveedorAbierto = false;
    this.proveedorResaltado = 0;
    this.numeroFactura = '';
    this.notas = '';
    this.lineas = [];
    this.cerrarModalLote();
    this.cargarSiguienteFactura();
    this.cargarSiguienteCodigoLote();
  }

  cargarComprasPendientes(): void {
    this.cargando = true;
    this.ordenCompraService.listarCompras().subscribe({
      next: (data) => {
        this.comprasPendientes = (data || []).filter(c => c.estado !== 'anulada' && c.estadoRecepcion !== 'recibida' && !!c.numeroFactura);
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: () => { this.cargando = false; this.mostrarError('No se pudieron cargar las compras.'); }
    });
  }

  seleccionarCompra(c: OrdenCompra): void {
    this.cargando = true;
    this.ordenCompraService.obtenerCompra(c.id).subscribe({
      next: (det) => {
        this.compraSeleccionada = det;
        this.recepcionCantidades = {};
        this.recepcionPrecios = {};
        (det.detalles || []).forEach(d => {
          this.recepcionCantidades[d.id] = d.pendiente ?? 0;
          this.recepcionPrecios[d.id] = d.precioVenta ?? (this.productoPrecioActual(d.productoId) || null);
        });
        this.recepcionUbicaciones = {};
        this.recepcionRepartoActivo = {};
        this.recepcionDistribuciones = {};
        this.inicializarRecepcionUbicaciones();
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: () => { this.cargando = false; this.mostrarError('No se pudo cargar el detalle de la compra.'); }
    });
  }

  cerrarRecepcion(): void {
    this.compraSeleccionada = null;
    this.recepcionCantidades = {};
    this.recepcionPrecios = {};
    this.recepcionUbicaciones = {};
    this.recepcionRepartoActivo = {};
    this.recepcionDistribuciones = {};
  }

  esCadenaFrioProducto(productoId: number): boolean {
    return !!this.productos.find(p => p.id === productoId)?.requiereCadenaFrio;
  }

  ubicacionesPermitidasParaProducto(productoId: number): Ubicacion[] {
    if (this.esCadenaFrioProducto(productoId)) {
      return this.ubicacionesActivas.filter(u => u.tipo === 'REFRIGERADO');
    }
    return this.ubicacionesActivas;
  }

  ubicacionDefectoPara(productoId: number): number | null {
    const tipo = this.esCadenaFrioProducto(productoId) ? 'REFRIGERADO' : 'ALMACEN';
    const candidatas = this.ubicacionesActivas.filter(u => u.tipo === tipo && u.activa);
    const defecto = candidatas.find(u => u.esDefecto);
    return (defecto || candidatas[0])?.id ?? null;
  }

  inicializarRecepcionUbicaciones(): void {
    if (!this.compraSeleccionada) return;
    (this.compraSeleccionada.detalles || []).forEach(d => {
      const permitidas = this.ubicacionesPermitidasParaProducto(d.productoId);
      const actual = this.recepcionUbicaciones[d.id];
      if (actual == null || !permitidas.some(u => u.id === actual)) {
        this.recepcionUbicaciones[d.id] = this.ubicacionDefectoPara(d.productoId);
      }
      if (!this.recepcionDistribuciones[d.id]?.length) {
        this.recepcionDistribuciones[d.id] = [{
          ubicacionId: this.recepcionUbicaciones[d.id] ?? 0,
          cantidad: Math.trunc(Number(this.recepcionCantidades[d.id]) || 0)
        }];
      } else {
        // Si la fila quedó sin ubicación válida (p. ej. las ubicaciones
        // llegaron después de seleccionar la compra), se corrige al defecto.
        const filas = this.recepcionDistribuciones[d.id];
        filas.forEach((fila, idx) => {
          const valida = !!fila.ubicacionId && permitidas.some(u => u.id === fila.ubicacionId);
          if (!valida) {
            const libre = permitidas.find(u => u.id != null
              && !filas.some((otra, oi) => oi !== idx && otra.ubicacionId === u.id));
            fila.ubicacionId = libre?.id ?? this.recepcionUbicaciones[d.id] ?? 0;
          }
        });
      }
    });
  }

  alternarReparto(d: OrdenCompraDetalle): void {
    const activo = !this.recepcionRepartoActivo[d.id];
    this.recepcionRepartoActivo[d.id] = activo;
    if (activo) {
      if (!this.recepcionDistribuciones[d.id]?.length) {
        this.recepcionDistribuciones[d.id] = [{
          ubicacionId: this.recepcionUbicaciones[d.id] ?? this.ubicacionDefectoPara(d.productoId) ?? 0,
          cantidad: Math.trunc(Number(this.recepcionCantidades[d.id]) || 0)
        }];
      } else if (this.recepcionDistribuciones[d.id].length === 1) {
        this.recepcionDistribuciones[d.id][0].cantidad =
          Math.trunc(Number(this.recepcionCantidades[d.id]) || 0);
        if (!this.recepcionDistribuciones[d.id][0].ubicacionId) {
          this.recepcionDistribuciones[d.id][0].ubicacionId =
            this.recepcionUbicaciones[d.id] ?? this.ubicacionDefectoPara(d.productoId) ?? 0;
        }
      }
    }
    this.cdr.detectChanges();
  }

  agregarFilaReparto(d: OrdenCompraDetalle): void {
    if (!this.recepcionDistribuciones[d.id]) this.recepcionDistribuciones[d.id] = [];
    const usadas = new Set(this.recepcionDistribuciones[d.id].map(f => f.ubicacionId));
    const libre = this.ubicacionesPermitidasParaProducto(d.productoId).find(u => u.id != null && !usadas.has(u.id));
    this.recepcionDistribuciones[d.id].push({
      ubicacionId: libre?.id ?? 0,
      cantidad: 0
    });
    this.cdr.detectChanges();
  }

  quitarFilaReparto(d: OrdenCompraDetalle, indice: number): void {
    const filas = this.recepcionDistribuciones[d.id];
    if (!filas || filas.length <= 1) return;
    filas.splice(indice, 1);
    this.cdr.detectChanges();
  }

  onCantidadRecibidaChange(d: OrdenCompraDetalle): void {
    if (!this.recepcionRepartoActivo[d.id]) return;
    const filas = this.recepcionDistribuciones[d.id];
    if (filas?.length === 1) {
      filas[0].cantidad = Math.trunc(Number(this.recepcionCantidades[d.id]) || 0);
    }
  }

  sumaDistribucion(detalleId: number): number {
    return (this.recepcionDistribuciones[detalleId] || [])
      .reduce((acc, f) => acc + Math.trunc(Number(f.cantidad) || 0), 0);
  }

  sumaCuadra(d: OrdenCompraDetalle): boolean {
    return Math.trunc(this.sumaDistribucion(d.id))
      === Math.trunc(Number(this.recepcionCantidades[d.id]) || 0);
  }

  distribucionValida(d: OrdenCompraDetalle): boolean {
    const cantidad = Math.trunc(Number(this.recepcionCantidades[d.id]) || 0);
    if (cantidad <= 0) return true;
    if (!this.recepcionRepartoActivo[d.id]) {
      if (!this.ubicacionesActivas.length) return true;
      const ubicacionId = this.recepcionUbicaciones[d.id];
      if (!ubicacionId) return false;
      const ubicacion = this.ubicacionesActivas.find(u => u.id === ubicacionId);
      return !!ubicacion && (!this.esCadenaFrioProducto(d.productoId) || ubicacion.tipo === 'REFRIGERADO');
    }
    const filas = this.recepcionDistribuciones[d.id] || [];
    if (!filas.length || filas.some(f => !f.ubicacionId || Number(f.cantidad) < 0)) return false;
    if (new Set(filas.map(f => f.ubicacionId)).size !== filas.length) return false;
    if (this.esCadenaFrioProducto(d.productoId)) {
      const idsPermitidos = new Set(this.ubicacionesPermitidasParaProducto(d.productoId).map(u => u.id));
      if (filas.some(f => !idsPermitidos.has(f.ubicacionId))) return false;
    }
    return Math.trunc(this.sumaDistribucion(d.id)) === cantidad;
  }

  hayErroresRecepcion(): boolean {
    if (!this.compraSeleccionada) return false;
    return (this.compraSeleccionada.detalles || []).some(d =>
      (Number(this.recepcionCantidades[d.id]) || 0) > 0 && !this.distribucionValida(d)
    );
  }

  private validarRecepcion(): string | null {
    const detalles = this.compraSeleccionada?.detalles || [];
    for (const d of detalles) {
      const cantidad = Math.trunc(Number(this.recepcionCantidades[d.id]) || 0);
      if (cantidad <= 0) continue;
      if (!this.ubicacionesActivas.length) {
        return 'No hay ubicaciones activas configuradas. Ve a Gestión de ubicaciones y crea al menos una ubicación (ALMACEN y REFRIGERADO si vendes productos de cadena de frío).';
      }
      if (this.recepcionRepartoActivo[d.id]) {
        const suma = this.sumaDistribucion(d.id);
        if (suma !== cantidad) {
          return `${d.productoNombre}: la suma del reparto (${suma}) debe ser igual a la cantidad recibida (${cantidad}).`;
        }
        if (!this.distribucionValida(d)) {
          return `${d.productoNombre}: revisa las ubicaciones del reparto (sin duplicados y válidas para el producto).`;
        }
      } else if (this.ubicacionesActivas.length && !this.distribucionValida(d)) {
        return `${d.productoNombre}: selecciona una ubicación de destino válida${this.esCadenaFrioProducto(d.productoId) ? ' (REFRIGERADO por cadena de frío)' : ''}.`;
      }
    }
    return null;
  }

  recepcionar(): void {
    if (!this.compraSeleccionada) return;
    const errorUbicacion = this.validarRecepcion();
    if (errorUbicacion) { this.mostrarError(errorUbicacion); return; }
    const lineas = (this.compraSeleccionada.detalles || [])
      .filter(d => (Number(this.recepcionCantidades[d.id]) || 0) > 0)
      .map(d => {
        const enReparto = !!this.recepcionRepartoActivo[d.id];
        const distribucion = enReparto
          ? (this.recepcionDistribuciones[d.id] || [])
              .map(f => ({ ubicacionId: Number(f.ubicacionId), cantidad: Math.trunc(Number(f.cantidad) || 0) }))
              .filter(f => f.cantidad > 0)
          : undefined;
        return {
          detalleId: d.id,
          cantidadRecibida: Math.trunc(Number(this.recepcionCantidades[d.id])),
          precioVenta: this.normalizarPrecio(this.recepcionPrecios[d.id]),
          ubicacionId: enReparto ? null : (this.recepcionUbicaciones[d.id] ?? null),
          distribucion: distribucion?.length ? distribucion : undefined
        };
      });
    if (!lineas.length) { this.mostrarError('Ingrese al menos una cantidad a recibir.'); return; }

    const hayCorto = (this.compraSeleccionada.detalles || []).some(d =>
      (Number(this.recepcionCantidades[d.id]) || 0) > 0 && this.vencimientoCorto(d.fechaVencimiento || '')
    );
    if (hayCorto && !this.esAdmin) {
      this.mostrarError(`Hay lotes con menos de ${this.umbralMeses} meses de vigencia. Solo un administrador puede autorizar la recepción.`);
      return;
    }

    const ejecutar = () => {
      this.guardando = true;
      this.ordenCompraService.recepcionarCompra(this.compraSeleccionada!.id, { lineas }).subscribe({
        next: (oc) => {
          this.guardando = false;
          Swal.fire({ icon: 'success', title: 'Recepción registrada', text: `Estado: ${oc.estadoRecepcion || oc.estado}.` });
          this.cerrarRecepcion();
          this.cargarComprasPendientes();
        },
        error: (err) => { this.guardando = false; this.mostrarError(err?.error?.mensaje || 'No se pudo registrar la recepción.'); }
      });
    };

    if (hayCorto && this.esAdmin) {
      Swal.fire({
        icon: 'warning', title: 'Vencimiento corto',
        text: `La recepción incluye lotes con menos de ${this.umbralMeses} meses de vigencia. ¿Autoriza como administrador?`,
        showCancelButton: true, confirmButtonText: 'Autorizar y recibir', cancelButtonText: 'Cancelar'
      }).then(r => { if (r.isConfirmed) ejecutar(); });
      return;
    }
    ejecutar();
  }

  badgeEstado(estado?: string): string {
    switch ((estado || '').toLowerCase()) {
      case 'borrador': return 'sf-estado-alerta';
      case 'enviada': return 'sf-estado-info';
      case 'recibida': return 'sf-estado-exito';
      case 'anulada': return 'sf-estado-neutro';
      case 'parcial': return 'sf-estado-info';
      default: return 'sf-estado-neutro';
    }
  }

  badgeRecepcion(estado?: string): string {
    switch ((estado || '').toLowerCase()) {
      case 'recibida': return 'sf-estado-exito';
      case 'parcial': return 'sf-estado-info';
      default: return 'sf-estado-alerta';
    }
  }

  private mostrarError(msg: string): void {
    Swal.fire({ icon: 'error', title: 'Error', text: msg });
  }
}