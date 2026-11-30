import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import Swal from 'sweetalert2';
import { AuthService } from '../../../core/auth';
import { OrdenCompra, RegistroCompraLineaRequest } from '../../../core/models/orden-compra.model';
import { Producto } from '../../../core/models/producto.model';
import { Proveedor } from '../../../core/models/proveedor.model';
import { OrdenCompraService } from '../../../core/services/orden-compra';
import { ProductoService } from '../../../core/services/producto';
import { ProveedorService } from '../../../core/services/proveedor';

interface LineaForm extends RegistroCompraLineaRequest {
  productoNombre: string;
}

@Component({
  selector: 'app-registro-compra',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './registro-compra.html',
  styleUrls: ['./registro-compra.css']
})
export class RegistroCompraComponent implements OnInit {
  vista: 'registrar' | 'recepcionar' = 'registrar';
  cargando = false;
  guardando = false;
  umbralMeses = 6;

  proveedores: Proveedor[] = [];
  productos: Producto[] = [];
  comprasPendientes: OrdenCompra[] = [];
  compraSeleccionada: OrdenCompra | null = null;

  proveedorId: number | null = null;
  numeroFactura = '';
  notas = '';
  lineas: LineaForm[] = [];
  recepcionCantidades: Record<number, number> = {};
  recepcionPrecios: Record<number, number | null> = {};

  constructor(
    private ordenCompraService: OrdenCompraService,
    private proveedorService: ProveedorService,
    private productoService: ProductoService,
    public authService: AuthService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.cargarCatalogos();
    this.cargarUmbral();
    this.agregarLinea();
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
      next: (data) => { this.productos = (data || []).filter(p => p.id); this.cdr.detectChanges(); },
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

  agregarLinea(): void {
    this.lineas.push({
      productoId: 0, productoNombre: '', lote: '', fechaVencimiento: '',
      cantidad: 1, costoUnitario: 0, precioVenta: undefined
    });
  }

  quitarLinea(i: number): void {
    if (this.lineas.length === 1) return;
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
          Swal.fire({ icon: 'success', title: 'Compra registrada', text: `Compra ${oc.numero || ''} registrada correctamente.` });
          this.limpiarFormulario();
          this.cdr.detectChanges();
        },
        error: (err) => {
          this.guardando = false;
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

  validarFormulario(): string | null {
    if (!this.proveedorId) return 'Seleccione un proveedor.';
    if (!this.lineas.length) return 'Agregue al menos un producto.';
    for (let i = 0; i < this.lineas.length; i++) {
      const l = this.lineas[i];
      const n = i + 1;
      if (!l.productoId) return `Línea ${n}: seleccione un producto.`;
      if (!l.lote?.trim()) return `Línea ${n}: ingrese el código de lote.`;
      if (!l.fechaVencimiento) return `Línea ${n}: ingrese la fecha de vencimiento.`;
      if (this.mesesHasta(l.fechaVencimiento)! < 0) return `Línea ${n}: la fecha de vencimiento ya pasó.`;
      if (!l.cantidad || Number(l.cantidad) <= 0) return `Línea ${n}: la cantidad debe ser mayor a cero.`;
      if (!l.costoUnitario || Number(l.costoUnitario) <= 0) return `Línea ${n}: el costo unitario debe ser mayor a cero.`;
      if (l.precioVenta !== undefined && l.precioVenta !== null && Number(l.precioVenta) < 0) {
        return `Línea ${n}: el precio de venta no puede ser negativo.`;
      }
    }
    return null;
  }

  limpiarFormulario(): void {
    this.proveedorId = null;
    this.numeroFactura = '';
    this.notas = '';
    this.lineas = [];
    this.agregarLinea();
  }

  cargarComprasPendientes(): void {
    this.cargando = true;
    this.ordenCompraService.listarCompras().subscribe({
      next: (data) => {
        this.comprasPendientes = (data || []).filter(c => c.estado !== 'anulada' && c.estadoRecepcion !== 'recibida');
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
  }

  recepcionar(): void {
    if (!this.compraSeleccionada) return;
    const lineas = (this.compraSeleccionada.detalles || [])
      .filter(d => (Number(this.recepcionCantidades[d.id]) || 0) > 0)
      .map(d => ({
        detalleId: d.id,
        cantidadRecibida: Number(this.recepcionCantidades[d.id]),
        precioVenta: this.normalizarPrecio(this.recepcionPrecios[d.id])
      }));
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

  badgeRecepcion(estado?: string): string {
    switch (estado) {
      case 'recibida': return 'bg-success';
      case 'parcial': return 'bg-warning text-dark';
      default: return 'bg-secondary';
    }
  }

  private mostrarError(msg: string): void {
    Swal.fire({ icon: 'error', title: 'Error', text: msg });
  }
}