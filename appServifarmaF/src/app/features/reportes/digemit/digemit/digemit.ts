import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { ReporteDigemit } from '../../../../core/models/digemit.model';
import { ReporteService } from '../../../../core/services/reporte';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../../core/components/leyenda-estados/leyenda-estados';

type EstadoReporte = 'sin-generar' | 'generando' | 'listo' | 'sin-datos' | 'error';
type FormatoExportacion = 'excel' | 'pdf' | 'csv';

@Component({
  selector: 'app-digemit',
  standalone: true,
  imports: [CommonModule, FormsModule, LeyendaEstadosComponent],
  templateUrl: './digemit.html',
  styleUrls: ['./digemit.css']
})
export class DigemitComponent implements OnInit, OnDestroy {

  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Sin generar', 'neutro', 'Aún no se solicita la vista previa'),
    crearLeyenda('Generando', 'alerta', 'Consultando la información del mes'),
    crearLeyenda('Listo', 'exito', 'Vista previa disponible para exportar'),
    crearLeyenda('Sin datos', 'violeta', 'El mes no tiene movimientos registrados'),
    crearLeyenda('Error', 'peligro', 'No se pudo generar la vista previa')
  ];

  private peticionVistaPrevia?: Subscription;
  private peticionExportacion?: Subscription;

  mesDigemit = '';
  estadoReporte: EstadoReporte = 'sin-generar';
  reporte: ReporteDigemit | null = null;
  exportando: FormatoExportacion | null = null;
  error = '';
  mensaje = '';

  readonly filasSkeleton = [1, 2, 3, 4, 5];

  constructor(
    private reporteService: ReporteService,
    private cdr: ChangeDetectorRef
  ) {
    const hoy = new Date();
    this.mesDigemit = `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}`;
  }

  ngOnInit(): void {
    this.prepararVistaPrevia();
  }

  ngOnDestroy(): void {
    this.peticionVistaPrevia?.unsubscribe();
    this.peticionExportacion?.unsubscribe();
  }

  get periodoTexto(): string {
    const [anio, mes] = this.mesDigemit.split('-');
    const nombres = [
      'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
      'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'
    ];
    const indice = Number(mes) - 1;
    return mes && anio && indice >= 0 && indice < 12
      ? `${nombres[indice]} ${anio}`
      : 'Sin periodo seleccionado';
  }

  get estadoTexto(): string {
    switch (this.estadoReporte) {
      case 'generando': return 'Generando';
      case 'listo': return 'Listo';
      case 'sin-datos': return 'Sin datos';
      case 'error': return 'Error';
      default: return 'Sin generar';
    }
  }

  get puedeDescargar(): boolean {
    return this.estadoReporte === 'listo' && this.exportando === null;
  }

  get items() {
    return this.reporte?.items ?? [];
  }

  get totalRegistros(): number {
    return this.items.length;
  }

  get productosDiferentes(): number {
    return new Set(this.items.map((item) => item.codigoProducto)).size;
  }

  get totalUnidades(): number {
    return this.items.reduce((total, item) => total + (item.cantidad || 0), 0);
  }

  get lotesVencidos(): number {
    const hoy = this.formatearFecha(new Date());
    return this.items.filter((item) => item.fechaVencimiento && item.fechaVencimiento < hoy).length;
  }

  onMesCambio(): void {
    this.prepararVistaPrevia();
  }

  prepararVistaPrevia(): void {
    if (!/^\d{4}-\d{2}$/.test(this.mesDigemit)) {
      this.peticionVistaPrevia?.unsubscribe();
      this.estadoReporte = 'error';
      this.error = 'Selecciona un mes válido en formato YYYY-MM.';
      this.mensaje = '';
      this.cdr.markForCheck();
      return;
    }

    this.peticionVistaPrevia?.unsubscribe();
    this.estadoReporte = 'generando';
    this.reporte = null;
    this.error = '';
    this.mensaje = '';
    this.cdr.markForCheck();

    this.peticionVistaPrevia = this.reporteService.obtenerDigemit(this.mesDigemit).subscribe({
      next: (reporte) => {
        this.reporte = reporte;
        this.mensaje = 'Vista previa generada con los datos del mes seleccionado.';
        this.estadoReporte = reporte.items.length > 0 ? 'listo' : 'sin-datos';
        if (reporte.items.length === 0) {
          this.mensaje = 'No hay datos en el mes seleccionado.';
        }
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.reporte = null;
        this.estadoReporte = 'error';
        this.error = this.mensajeError(err, 'No se pudo generar la vista previa DIGEMID.');
        this.mensaje = '';
        this.cdr.markForCheck();
      }
    });
  }

  exportar(formato: FormatoExportacion): void {
    if (!this.puedeDescargar) {
      return;
    }
    this.peticionExportacion?.unsubscribe();
    this.exportando = formato;
    this.error = '';
    this.cdr.markForCheck();

    this.peticionExportacion = this.reporteService.generarDigemit(this.mesDigemit, formato).subscribe({
      next: (blob) => {
        const extension = formato === 'pdf' ? 'pdf' : (formato === 'csv' ? 'csv' : 'xlsx');
        this.descargarArchivo(blob, `digemit_${this.mesDigemit}.${extension}`);
        this.mensaje = 'El archivo oficial se descargó correctamente.';
      },
      error: (err) => {
        this.error = this.mensajeError(err, 'No se pudo exportar el reporte DIGEMID.');
      },
      complete: () => {
        this.exportando = null;
        this.cdr.markForCheck();
      }
    });
  }

  private descargarArchivo(blob: Blob, nombreArchivo: string): void {
    const url = URL.createObjectURL(blob);
    const enlace = document.createElement('a');
    enlace.href = url;
    enlace.download = nombreArchivo;
    document.body.appendChild(enlace);
    enlace.click();
    document.body.removeChild(enlace);
    URL.revokeObjectURL(url);
  }

  private formatearFecha(fecha: Date): string {
    const anio = fecha.getFullYear();
    const mes = String(fecha.getMonth() + 1).padStart(2, '0');
    const dia = String(fecha.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }

  private mensajeError(error: unknown, porDefecto: string): string {
    return error instanceof Error && error.message ? error.message : porDefecto;
  }
}
