import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterModule, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs/operators';

interface SeccionReporte {
  ruta: string;
  titulo: string;
  detalle: string;
  icono: string;
}

@Component({
  selector: 'app-reportes',
  standalone: true,
  imports: [CommonModule, RouterModule, RouterOutlet],
  templateUrl: './reportes.html',
  styleUrls: ['./reportes.css']
})
export class ReportesComponent {
  readonly secciones: SeccionReporte[] = [
    {
      ruta: 'rentabilidad',
      titulo: 'Rentabilidad',
      detalle: 'Ingresos, costos y márgenes',
      icono: 'bi bi-graph-up-arrow'
    },
    {
      ruta: 'digemit',
      titulo: 'DIGEMID',
      detalle: 'Reporte mensual normativo',
      icono: 'bi bi-file-earmark-richtext'
    },
    {
      ruta: 'rotacion-permanencia',
      titulo: 'Rotación y Permanencia',
      detalle: 'Productos, lotes y días en almacén',
      icono: 'bi bi-arrow-repeat'
    },
    {
      ruta: 'estadisticas',
      titulo: 'Estadísticas',
      detalle: 'Ventas, tickets y medios de pago',
      icono: 'bi bi-bar-chart-line'
    }
  ];

  readonly seccionActivaRuta = signal<string>('rentabilidad');

  constructor(private router: Router) {
    this.seccionActivaRuta.set(this.rutaDesdeUrl(this.router.url));
    this.router.events.pipe(
      filter((evento): evento is NavigationEnd => evento instanceof NavigationEnd),
      takeUntilDestroyed()
    ).subscribe((evento) => {
      this.seccionActivaRuta.set(this.rutaDesdeUrl(evento.urlAfterRedirects));
    });
  }

  get seccionActiva(): SeccionReporte {
    return this.secciones.find((seccion) => seccion.ruta === this.seccionActivaRuta())
      ?? this.secciones[0];
  }

  activar(seccion: SeccionReporte): void {
    this.seccionActivaRuta.set(seccion.ruta);
  }

  private rutaDesdeUrl(url: string): string {
    return this.secciones.find((seccion) => url.startsWith(`/reportes/${seccion.ruta}`))?.ruta
      ?? 'rentabilidad';
  }
}
