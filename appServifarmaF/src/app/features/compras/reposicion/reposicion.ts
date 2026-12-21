import { Component, ChangeDetectorRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged } from 'rxjs';
import { ReposicionService } from '../../../core/services/reposicion';
import {
  EstadoSugerencia,
  FiltrosReposicion,
  ReposicionPagina,
  ReposicionSugerida
} from '../../../core/models/reposicion.model';
import { OrdenCompra } from '../../../core/models/orden-compra.model';
import Swal from 'sweetalert2';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';
import { SearchableSelectComponent } from '../../../core/components/searchable-select/searchable-select';

@Component({
  selector: 'app-reposicion',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, LeyendaEstadosComponent, SearchableSelectComponent],
  templateUrl: './reposicion.html',
  styleUrls: ['./reposicion.css']
})
export class ReposicionComponent implements OnInit {
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Pendiente', 'alerta', 'Sugerencia por revisar o editar'),
    crearLeyenda('Aprobada', 'info', 'Sugerencia aprobada para generar orden'),
    crearLeyenda('Convertida', 'exito', 'Ya se generó una orden de compra en borrador'),
    crearLeyenda('Descartada', 'neutro', 'Sugerencia descartada')
  ];
  sugerencias: ReposicionSugerida[] = [];
  pagina: ReposicionPagina | null = null;
  filtros: FiltrosReposicion = {
    estado: '',
    proveedorId: null,
    busqueda: '',
    pagina: 0,
    tamano: 10
  };
  estados: EstadoSugerencia[] = ['PENDIENTE', 'APROBADA', 'CONVERTIDA', 'DESCARTADA'];
  cargando = true;
  generando = false;
  guardandoId: number | null = null;
  seleccionados = new Set<number>();
  ordenesGeneradas: OrdenCompra[] = [];
  esqueleto = [0, 1, 2, 3, 4];
  private busqueda$ = new Subject<string>();

  constructor(
    private reposicionService: ReposicionService,
    private router: Router,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.busqueda$.pipe(debounceTime(300), distinctUntilChanged()).subscribe(valor => {
      this.filtros.busqueda = valor;
      this.filtros.pagina = 0;
      this.cargar();
    });
    this.cargar();
  }

  get proveedores() {
    return this.pagina?.proveedores ?? [];
  }

  get seleccion(): ReposicionSugerida[] {
    return this.sugerencias.filter(s => this.seleccionados.has(s.id));
  }

  get seleccionValida(): ReposicionSugerida[] {
    return this.seleccion.filter(s => s.proveedorId != null && s.cantidadEditada > 0);
  }

  get puedeGenerar(): boolean {
    return this.seleccion.length > 0
      && this.seleccion.length === this.seleccionValida.length
      && !this.generando
      && !this.cargando;
  }

  get totalSeleccionado(): number {
    return this.seleccionValida.reduce((acc, s) => acc + this.subtotal(s), 0);
  }

  get hayFiltros(): boolean {
    return !!this.filtros.estado || this.filtros.proveedorId != null || !!this.filtros.busqueda.trim();
  }

  cargar(): void {
    this.cargando = true;
    this.seleccionados.clear();
    this.reposicionService.listar(this.filtros).subscribe({
      next: data => {
        this.pagina = data;
        this.sugerencias = data.contenido;
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: err => {
        this.cargando = false;
        this.cdr.detectChanges();
        Swal.fire('Error', this.mensajeError(err, 'No se pudieron cargar las sugerencias de reposición.'), 'error');
      }
    });
  }

  onBusqueda(valor: string): void {
    this.busqueda$.next(valor);
  }

  cambiarEstado(estado: EstadoSugerencia | ''): void {
    this.filtros.estado = estado;
    this.filtros.pagina = 0;
    this.cargar();
  }

  cambiarProveedor(proveedorId: number | null): void {
    this.filtros.proveedorId = proveedorId;
    this.filtros.pagina = 0;
    this.cargar();
  }

  cambiarTamano(valor: number | string): void {
    this.filtros.tamano = Number(valor) || 10;
    this.filtros.pagina = 0;
    this.cargar();
  }

  irPagina(pagina: number): void {
    if (pagina < 0 || (this.pagina && pagina >= this.pagina.totalPaginas)) return;
    this.filtros.pagina = pagina;
    this.cargar();
  }

  paginas(): number[] {
    const total = this.pagina?.totalPaginas ?? 0;
    return Array.from({ length: total }, (_, i) => i);
  }

  limpiarFiltros(): void {
    this.filtros.estado = '';
    this.filtros.proveedorId = null;
    this.filtros.busqueda = '';
    this.filtros.pagina = 0;
    this.cargar();
  }

  subtotal(item: ReposicionSugerida): number {
    return (item.cantidadEditada || 0) * (item.precioEstimado || 0);
  }

  esEditable(item: ReposicionSugerida): boolean {
    return item.estado === 'PENDIENTE';
  }

  puedeSeleccionar(item: ReposicionSugerida): boolean {
    return item.estado === 'PENDIENTE' || item.estado === 'APROBADA';
  }

  toggleSeleccion(item: ReposicionSugerida, event: Event): void {
    const marcado = (event.target as HTMLInputElement).checked;
    if (marcado) this.seleccionados.add(item.id);
    else this.seleccionados.delete(item.id);
  }

  seleccionarPendientes(): void {
    this.seleccionados.clear();
    this.sugerencias
      .filter(s => this.esEditable(s) && s.proveedorId != null && s.cantidadEditada > 0)
      .forEach(s => this.seleccionados.add(s.id));
  }

  onCantidadChange(item: ReposicionSugerida): void {
    this.guardarFila(item);
  }

  onProveedorChange(item: ReposicionSugerida): void {
    const opcion = item.opciones.find(o => o.id === item.proveedorId);
    if (opcion) {
      item.proveedorNombre = opcion.razonSocial;
      item.precioEstimado = opcion.precio ?? item.precioEstimado;
    }
    this.guardarFila(item);
  }

  guardarFila(item: ReposicionSugerida): void {
    if (!this.esEditable(item)) return;
    const cantidad = Number(item.cantidadEditada);
    if (!Number.isInteger(cantidad) || cantidad < 0) {
      Swal.fire('Cantidad no válida', 'Ingresa un número entero mayor o igual a cero.', 'warning');
      this.cargar();
      return;
    }
    if (cantidad > 0 && item.proveedorId == null) {
      Swal.fire('Falta el proveedor', 'Selecciona un proveedor antes de guardar la cantidad.', 'warning');
      this.cargar();
      return;
    }

    this.guardandoId = item.id;
    this.reposicionService.editar(item.id, { cantidad, proveedorId: item.proveedorId }).subscribe({
      next: () => {
        this.guardandoId = null;
        Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Sugerencia actualizada', showConfirmButton: false, timer: 1400 });
        this.cargar();
      },
      error: err => {
        this.guardandoId = null;
        Swal.fire('Error', this.mensajeError(err, 'No se pudo guardar la sugerencia.'), 'error');
        this.cargar();
      }
    });
  }

  descartarFila(item: ReposicionSugerida): void {
    Swal.fire({
      title: '¿Descartar esta sugerencia?',
      text: item.nombreProducto,
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Descartar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#dc2626'
    }).then(result => {
      if (!result.isConfirmed) return;
      this.reposicionService.descartar([item.id]).subscribe({
        next: () => {
          Swal.fire({ toast: true, position: 'top-end', icon: 'success', title: 'Sugerencia descartada', showConfirmButton: false, timer: 1400 });
          this.cargar();
        },
        error: err => Swal.fire('Error', this.mensajeError(err, 'No se pudo descartar la sugerencia.'), 'error')
      });
    });
  }

  generarAhora(): void {
    Swal.fire({
      title: '¿Generar sugerencias ahora?',
      text: 'Se actualizarán las sugerencias pendientes sin afectar las aprobadas ni convertidas.',
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: 'Generar ahora',
      cancelButtonText: 'Cancelar'
    }).then(result => {
      if (!result.isConfirmed) return;
      this.generando = true;
      this.cdr.detectChanges();
      this.reposicionService.generarAhora().subscribe({
        next: res => {
          this.generando = false;
          Swal.fire({
            toast: true,
            position: 'top-end',
            icon: 'success',
            title: `${res.creadas} nueva(s) y ${res.actualizadas} actualizada(s)`,
            showConfirmButton: false,
            timer: 2200
          });
          this.cargar();
        },
        error: err => {
          this.generando = false;
          Swal.fire('Error', this.mensajeError(err, 'No se pudo generar la reposición sugerida.'), 'error');
        }
      });
    });
  }

  aprobarYGenerar(): void {
    const seleccion = this.seleccion;
    if (seleccion.length === 0) {
      Swal.fire('Aviso', 'Selecciona al menos una sugerencia.', 'info');
      return;
    }
    const invalidas = seleccion.filter(s => s.proveedorId == null || s.cantidadEditada <= 0);
    if (invalidas.length > 0) {
      Swal.fire('Revisa la selección',
        `Falta cantidad o proveedor en: ${invalidas.map(s => s.nombreProducto).join(', ')}`, 'warning');
      return;
    }

    const resumen = new Map<string, { productos: number; unidades: number; total: number }>();
    seleccion.forEach(s => {
      const proveedor = s.proveedorNombre || 'Sin proveedor';
      const actual = resumen.get(proveedor) ?? { productos: 0, unidades: 0, total: 0 };
      actual.productos++;
      actual.unidades += s.cantidadEditada;
      actual.total += this.subtotal(s);
      resumen.set(proveedor, actual);
    });

    const filas = [...resumen.entries()].map(([proveedor, dato]) =>
      `<tr><td class="text-start">${this.escapeHtml(proveedor)}</td>` +
      `<td>${dato.productos}</td><td>${dato.unidades}</td>` +
      `<td>S/ ${dato.total.toFixed(2)}</td></tr>`).join('');

    Swal.fire({
      title: 'Confirmar compra',
      html:
        `<p class="mb-2">Se crearán <b>${resumen.size}</b> orden(es) en borrador.</p>` +
        `<table class="table table-sm table-bordered mb-2"><thead><tr>` +
        `<th>Proveedor</th><th>Productos</th><th>Unidades</th><th>Total</th>` +
        `</tr></thead><tbody>${filas}</tbody></table>` +
        `<small class="text-muted">Total general: <b>S/ ${this.totalSeleccionado.toFixed(2)}</b></small>`,
      icon: 'question',
      width: 640,
      showCancelButton: true,
      confirmButtonText: 'Aprobar y generar orden',
      cancelButtonText: 'Cancelar'
    }).then(result => {
      if (!result.isConfirmed) return;
      this.generando = true;
      this.cdr.detectChanges();
      this.reposicionService.aprobarYGenerar(seleccion.map(s => s.id)).subscribe({
        next: res => {
          this.generando = false;
          this.ordenesGeneradas = res.ordenes;
          this.seleccionados.clear();
          Swal.fire({
            title: '¡Orden(es) generadas!',
            html: `${this.escapeHtml(res.mensaje)}<br><small>Revisa el detalle en la pestaña Órdenes de compra.</small>`,
            icon: 'success'
          });
          this.cargar();
        },
        error: err => {
          this.generando = false;
          Swal.fire('Error', this.mensajeError(err, 'No se pudieron generar las órdenes de compra.'), 'error');
        }
      });
    });
  }

  etiquetaEstado(estado: EstadoSugerencia): string {
    return {
      PENDIENTE: 'Pendiente',
      APROBADA: 'Aprobada',
      CONVERTIDA: 'Convertida',
      DESCARTADA: 'Descartada'
    }[estado];
  }

  claseEstado(estado: EstadoSugerencia): string {
    return {
      PENDIENTE: 'badge-pendiente',
      APROBADA: 'badge-aprobada',
      CONVERTIDA: 'badge-convertida',
      DESCARTADA: 'badge-descartada'
    }[estado];
  }

  trackById(_: number, item: ReposicionSugerida): number {
    return item.id;
  }

  private escapeHtml(valor: string): string {
    const entidades: Record<string, string> = {
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    };
    return valor.replace(/[&<>"']/g, carácter => entidades[carácter] ?? carácter);
  }

  private mensajeError(err: any, porDefecto: string): string {
    return err?.error?.mensaje || err?.error?.message || porDefecto;
  }
}
