import { Component, ElementRef, HostListener, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule, NavigationEnd } from '@angular/router';
import { Subscription } from 'rxjs';
import { AuthService } from '../../auth';
import { AlertaService } from '../../services/alerta';
import { NotificacionService } from '../../services/notificacion';
import { SoundService } from '../../services/sound';
import {
  AlertasResumen,
  AlertaSistema,
  SeveridadAlerta,
  TipoAlerta
} from '../../models/alerta.model';

@Component({
  selector: 'app-header',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './header.html',
  styleUrls: ['./header.css']
})
export class HeaderComponent implements OnInit, OnDestroy {
  usuario = '';
  rol = '';
  resumen: AlertasResumen | null = null;
  panelAbierto = false;
  usuarioAbierto = false;
  procesando = false;
  migas: { etiqueta: string; enlace: string }[] = [];

  private suscripcion?: Subscription;

  private readonly etiquetasRuta: Record<string, string> = {
    dashboard: 'Dashboard',
    'dashboard-gerencial': 'Panel Gerencial',
    alertas: 'Alertas',
    'movimientos-stock': 'Movimientos de Stock',
    ubicaciones: 'Gestión de Ubicaciones',
    transferencias: 'Transferencias',
    clientes: 'Clientes',
    caja: 'Caja',
    devoluciones: 'Devoluciones',
    fabricantes: 'Fabricantes',
    categorias: 'Categorías',
    proveedores: 'Proveedores',
    productos: 'Productos',
    lotes: 'Lotes',
    'lotes/proximos-a-vencer': 'Próximos a Vencer',
    compras: 'Gestión de Compras',
    'compras/reposicion': 'Reposición',
    'compras/ordenes': 'Órdenes de Compra',
    'compras/recepcion': 'Recepción de Compra',
    ventas: 'Ventas',
    'ventas/listar': 'Listar Ventas',
    demanda: 'Demanda',
    'demanda/listar': 'Listar Demanda',
    reportes: 'Reportes',
    'reportes/rentabilidad': 'Rentabilidad',
    'reportes/digemit': 'DIGEMIT',
    'reportes/rotacion-permanencia': 'Rotación y Permanencia',
    'reportes/estadisticas': 'Estadísticas',
    auditoria: 'Auditoría',
    'auditoria/registros': 'Registros',
    'auditoria/resumen': 'Resumen',
    'auditoria/comunicaciones': 'Comunicaciones',
    usuarios: 'Usuarios',
    configuracion: 'Configuración',
    'configuracion/seguridad': 'Seguridad',
    'configuracion/correo': 'Correo'
  };

  private readonly etiquetasSegmento: Record<string, string> = {
    listar: 'Listar',
    nueva: 'Nueva',
    nuevo: 'Nuevo',
    editar: 'Editar',
    detalle: 'Detalle',
    resumen: 'Resumen',
    registros: 'Registros'
  };

  constructor(
    private authService: AuthService,
    private alertaService: AlertaService,
    private notificacionService: NotificacionService,
    private soundService: SoundService,
    private router: Router,
    private elementRef: ElementRef<HTMLElement>
  ) {}

  ngOnInit(): void {
    this.usuario = this.authService.getNombreCompleto() || this.authService.getUsuario() || 'Usuario';
    this.rol = this.authService.getRol() || 'Sin rol';
    this.suscripcion = this.alertaService.resumen$.subscribe(resumen => {
      this.resumen = resumen;
    });
    this.suscripcion.add(
      this.router.events.subscribe(evento => {
        if (evento instanceof NavigationEnd) {
          this.construirMigas(evento.urlAfterRedirects);
        }
      })
    );
    this.construirMigas(this.router.url);
  }

  private construirMigas(url: string): void {
    const ruta = url.split('?')[0].split('#')[0];
    const segmentos = ruta.split('/').filter(Boolean);
    const migas: { etiqueta: string; enlace: string }[] = [];
    let acumulado = '';

    segmentos.forEach(segmento => {
      const anterior = acumulado;
      acumulado = acumulado ? `${acumulado}/${segmento}` : segmento;
      const esId = /^\d+$/.test(segmento);
      let etiqueta: string;

      if (esId) {
        etiqueta = anterior === 'compras/ordenes' ? `Orden #${segmento}` : `#${segmento}`;
      } else {
        etiqueta =
          this.etiquetasRuta[acumulado] ||
          this.etiquetasSegmento[segmento] ||
          this.capitalizar(segmento.replace(/-/g, ' '));
      }

      migas.push({ etiqueta, enlace: '/' + acumulado });
    });

    this.migas = migas;
  }

  private capitalizar(texto: string): string {
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  reproducirClick(): void {
    this.soundService.play('click');
  }

  ngOnDestroy(): void {
    this.suscripcion?.unsubscribe();
  }

  @HostListener('document:click', ['$event'])
  cerrarAlHacerClicFuera(event: MouseEvent): void {
    const objetivo = event.target as Node;
    if (this.panelAbierto) {
      const panel = this.elementRef.nativeElement.querySelector('.notificacion-wrap');
      if (panel && !panel.contains(objetivo)) {
        this.panelAbierto = false;
      }
    }
    if (this.usuarioAbierto) {
      const dropdown = this.elementRef.nativeElement.querySelector('.usuario-dropdown');
      if (dropdown && !dropdown.contains(objetivo)) {
        this.usuarioAbierto = false;
      }
    }
  }

  toggleUsuario(event: Event): void {
    event.stopPropagation();
    this.usuarioAbierto = !this.usuarioAbierto;
    if (this.usuarioAbierto) {
      this.panelAbierto = false;
    }
  }

  togglePanel(event: Event): void {
    event.stopPropagation();
    this.panelAbierto = !this.panelAbierto;
    if (this.panelAbierto) {
      this.usuarioAbierto = false;
      this.alertaService.refrescarResumen();
    }
  }

  refrescar(event: Event): void {
    event.stopPropagation();
    this.alertaService.refrescarResumen();
  }

  marcarTodas(event: Event): void {
    event.stopPropagation();
    if (!this.resumen?.totalNuevas || this.procesando) {
      return;
    }

    this.procesando = true;
    this.alertaService.marcarTodasLeidas().subscribe({
      next: () => {
        this.procesando = false;
        this.notificacionService.exito('Todas las alertas fueron marcadas como leídas.');
      },
      error: () => {
        this.procesando = false;
      }
    });
  }

  abrirAlerta(alerta: AlertaSistema, event: Event): void {
    event.stopPropagation();
    if (alerta.estado === 'nueva') {
      this.alertaService.marcarLeida(alerta.id).subscribe({ error: () => {} });
    }
    this.panelAbierto = false;
    this.navegarSegunAlerta(alerta);
  }

  verTodas(event?: Event): void {
    event?.stopPropagation();
    this.panelAbierto = false;
    this.router.navigate(['/alertas']);
  }

  totalNuevas(): number {
    return this.resumen?.totalNuevas || 0;
  }

  claseContador(): string {
    return this.clasePorSeveridad(this.resumen);
  }

  clasePorSeveridad(resumen: AlertasResumen | null): string {
    if (!resumen) {
      return 'nivel-baja';
    }
    const conteo = resumen.nuevaPorSeveridad || {};
    if ((conteo.CRITICA || 0) > 0) return 'nivel-critica';
    if ((conteo.ALTA || 0) > 0) return 'nivel-alta';
    if ((conteo.MEDIA || 0) > 0) return 'nivel-media';
    return 'nivel-baja';
  }

  claseSeveridad(severidad: SeveridadAlerta): string {
    return `severidad-${severidad.toLowerCase()}`;
  }

  iconoTipo(tipo: TipoAlerta): string {
    const iconos: Record<TipoAlerta, string> = {
      STOCK_BAJO: 'bi-box-seam',
      PROXIMO_VENCIMIENTO: 'bi-hourglass-split',
      LOTE_VENCIDO: 'bi-exclamation-octagon',
      SUGERENCIA_REPOSICION: 'bi-bag-check',
      CAJA_ABIERTA_MAS_DE_24H: 'bi-clock-history'
    };
    return iconos[tipo] || 'bi-bell';
  }

  etiquetaSeveridad(severidad: SeveridadAlerta): string {
    const etiquetas: Record<SeveridadAlerta, string> = {
      BAJA: 'Baja',
      MEDIA: 'Media',
      ALTA: 'Alta',
      CRITICA: 'Crítica'
    };
    return etiquetas[severidad];
  }

  tiempoRelativo(fecha: string | null): string {
    if (!fecha) {
      return '';
    }

    const diferencia = Date.now() - new Date(fecha).getTime();
    if (!Number.isFinite(diferencia) || diferencia < 0) {
      return 'Ahora';
    }

    const minutos = Math.floor(diferencia / 60000);
    if (minutos < 1) return 'Ahora';
    if (minutos < 60) return `Hace ${minutos} min`;

    const horas = Math.floor(minutos / 60);
    if (horas < 24) return `Hace ${horas} h`;

    const dias = Math.floor(horas / 24);
    return `Hace ${dias} d`;
  }

  logout(): void {
    this.soundService.play('click');
    this.usuarioAbierto = false;
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  private navegarSegunAlerta(alerta: AlertaSistema): void {
    switch (alerta.tipo) {
      case 'STOCK_BAJO':
        this.router.navigate([this.authService.isAdmin() ? '/compras/reposicion' : '/productos']);
        break;
      case 'PROXIMO_VENCIMIENTO':
        this.navegarALote(alerta, '/lotes/proximos-a-vencer');
        break;
      case 'LOTE_VENCIDO':
        this.navegarALote(alerta, '/lotes');
        break;
      case 'CAJA_ABIERTA_MAS_DE_24H':
        this.router.navigate(['/caja']);
        break;
      case 'SUGERENCIA_REPOSICION':
        this.router.navigate(['/compras/reposicion']);
        break;
      default:
        this.router.navigate(['/alertas']);
    }
  }

  private navegarALote(alerta: AlertaSistema, destino: string): void {
    const codigoLote = alerta.mensaje?.match(/El lote\s+([^\s]+)\s+del producto/i)?.[1];
    if (codigoLote) {
      this.router.navigate([destino], { queryParams: { lote: codigoLote } });
      return;
    }
    this.router.navigate([destino]);
  }
}
