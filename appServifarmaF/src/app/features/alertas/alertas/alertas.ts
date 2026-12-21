import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { Subject, Subscription, debounceTime, distinctUntilChanged, takeUntil } from 'rxjs';
import { AlertaService } from '../../../core/services/alerta';
import { NotificacionService } from '../../../core/services/notificacion';
import { AuthService } from '../../../core/auth';
import {
  AlertasPagina,
  AlertasResumen,
  AlertaSistema,
  EstadoAlerta,
  FiltrosAlerta,
  OpcionAlerta,
  SeveridadAlerta,
  TipoAlerta
} from '../../../core/models/alerta.model';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';

@Component({
  selector: 'app-alertas',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, LeyendaEstadosComponent],
  templateUrl: './alertas.html',
  styleUrls: ['./alertas.css']
})
export class Alertas implements OnInit, OnDestroy {
  readonly leyendaSeveridades: LeyendaItem[] = [
    crearLeyenda('Baja', 'info', 'Aviso informativo, sin urgencia'),
    crearLeyenda('Media', 'alerta', 'Requiere atención próxima'),
    crearLeyenda('Alta', 'naranja', 'Requiere atención inmediata'),
    crearLeyenda('Crítica', 'peligro', 'Riesgo grave, atender cuanto antes')
  ];
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Nueva', 'info', 'Alerta sin revisar'),
    crearLeyenda('Leída', 'neutro', 'Revisada, aún sin resolver'),
    crearLeyenda('Resuelta', 'exito', 'Problema atendido y cerrado')
  ];
  readonly severidades: OpcionAlerta<SeveridadAlerta | ''>[] = [
    { valor: '', etiqueta: 'Todas las severidades', icono: 'bi-funnel' },
    { valor: 'CRITICA', etiqueta: 'Crítica', icono: 'bi-exclamation-octagon' },
    { valor: 'ALTA', etiqueta: 'Alta', icono: 'bi-exclamation-triangle' },
    { valor: 'MEDIA', etiqueta: 'Media', icono: 'bi-dash-circle' },
    { valor: 'BAJA', etiqueta: 'Baja', icono: 'bi-info-circle' }
  ];

  readonly estados: OpcionAlerta<EstadoAlerta | ''>[] = [
    { valor: '', etiqueta: 'Todos los estados', icono: 'bi-list-check' },
    { valor: 'nueva', etiqueta: 'Nueva', icono: 'bi-bell' },
    { valor: 'leida', etiqueta: 'Leída', icono: 'bi-envelope-open' },
    { valor: 'resuelta', etiqueta: 'Resuelta', icono: 'bi-check2-circle' }
  ];

  readonly tipos: OpcionAlerta<TipoAlerta | ''>[] = [
    { valor: '', etiqueta: 'Todos los tipos', icono: 'bi-grid' },
    { valor: 'STOCK_BAJO', etiqueta: 'Stock bajo', icono: 'bi-box-seam' },
    { valor: 'PROXIMO_VENCIMIENTO', etiqueta: 'Próximo a vencer', icono: 'bi-hourglass-split' },
    { valor: 'LOTE_VENCIDO', etiqueta: 'Lote vencido', icono: 'bi-exclamation-octagon' },
    { valor: 'SUGERENCIA_REPOSICION', etiqueta: 'Sugerencia de reposición', icono: 'bi-bag-check' },
    {
      valor: 'CAJA_ABIERTA_MAS_DE_24H',
      etiqueta: 'Caja abierta más de 24 h',
      icono: 'bi-clock-history'
    }
  ];

  readonly esqueleto = [1, 2, 3, 4, 5, 6];

  alertas: AlertaSistema[] = [];
  pagina: AlertasPagina | null = null;
  resumen: AlertasResumen | null = null;
  resueltasHoy = 0;
  esAdmin = false;

  filtros: FiltrosAlerta = {
    severidad: '',
    estado: '',
    tipo: '',
    busqueda: '',
    pagina: 0,
    tamano: 20
  };

  tiposVisibles: OpcionAlerta<TipoAlerta | ''>[] = [];
  seleccionados = new Set<number>();
  cargando = true;
  procesando = false;

  private readonly busqueda$ = new Subject<string>();
  private readonly destroy$ = new Subject<void>();
  private suscripcionResumen?: Subscription;

  constructor(
    private alertaService: AlertaService,
    private authService: AuthService,
    private notificacionService: NotificacionService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.esAdmin = this.authService.isAdmin();
    const tiposSoloAdmin: TipoAlerta[] = ['SUGERENCIA_REPOSICION', 'CAJA_ABIERTA_MAS_DE_24H'];
    this.tiposVisibles = this.tipos.filter(
      tipo => this.esAdmin || tipo.valor === '' || !tiposSoloAdmin.includes(tipo.valor as TipoAlerta)
    );

    this.busqueda$
      .pipe(debounceTime(350), distinctUntilChanged(), takeUntil(this.destroy$))
      .subscribe(texto => {
        this.filtros.busqueda = texto;
        this.filtros.pagina = 0;
        this.cargarPagina();
      });

    this.suscripcionResumen = this.alertaService.resumen$.subscribe(resumen => {
      this.resumen = resumen;
    });

    this.alertaService.cambios$
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => this.cargarTodo());

    this.route.queryParamMap.pipe(takeUntil(this.destroy$)).subscribe(params => {
      this.filtros.severidad = this.severidadValida(params.get('severidad'));
      this.filtros.estado = this.estadoValido(params.get('estado'));
      this.filtros.tipo = this.tipoValido(params.get('tipo'));
      this.filtros.pagina = 0;
      this.cargarTodo();
    });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
    this.suscripcionResumen?.unsubscribe();
  }

  get hayFiltros(): boolean {
    return !!(
      this.filtros.severidad ||
      this.filtros.estado ||
      this.filtros.tipo ||
      this.filtros.busqueda.trim()
    );
  }

  get totalPaginas(): number {
    return this.pagina?.totalPaginas || 0;
  }

  get totalRegistros(): number {
    return this.pagina?.totalRegistros || 0;
  }

  get desdeRegistro(): number {
    return this.totalRegistros === 0 ? 0 : this.filtros.pagina * this.filtros.tamano + 1;
  }

  get hastaRegistro(): number {
    return Math.min((this.filtros.pagina + 1) * this.filtros.tamano, this.totalRegistros);
  }

  get todosSeleccionados(): boolean {
    const seleccionables = this.alertas.filter(alerta => this.puedeSeleccionar(alerta));
    return seleccionables.length > 0 && seleccionables.every(alerta => this.seleccionados.has(alerta.id));
  }

  get idsSeleccionados(): number[] {
    return Array.from(this.seleccionados);
  }

  totalNuevas(): number {
    return this.resumen?.totalNuevas || 0;
  }

  nuevasPorSeveridad(severidad: SeveridadAlerta): number {
    return this.resumen?.nuevaPorSeveridad?.[severidad] || 0;
  }

  cargarTodo(): void {
    this.cargarPagina();
    this.cargarResueltasHoy();
    this.alertaService.refrescarResumen();
  }

  cargarPagina(): void {
    this.cargando = true;
    this.seleccionados.clear();

    this.alertaService
      .listar(this.filtros)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: pagina => {
          this.pagina = pagina;
          this.alertas = this.ordenarAlertas(pagina.contenido || []);
          this.cargando = false;
        },
        error: () => {
          this.cargando = false;
          this.pagina = null;
          this.alertas = [];
          this.notificacionService.error('No se pudieron cargar las alertas.');
        }
      });
  }

  cargarResueltasHoy(): void {
    const filtros: FiltrosAlerta = {
      severidad: '',
      estado: 'resuelta',
      tipo: '',
      busqueda: '',
      pagina: 0,
      tamano: 100
    };

    this.alertaService
      .listar(filtros)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: pagina => {
          this.resueltasHoy = (pagina.contenido || []).filter(alerta =>
            this.esHoy(alerta.fechaResolucion)
          ).length;
        },
        error: () => {
          this.resueltasHoy = 0;
        }
      });
  }

  onBusqueda(texto: string): void {
    this.busqueda$.next(texto);
  }

  cambiarSeveridad(severidad: SeveridadAlerta | ''): void {
    this.filtros.severidad = severidad;
    this.aplicarFiltros();
  }

  cambiarEstado(estado: EstadoAlerta | ''): void {
    this.filtros.estado = estado;
    this.aplicarFiltros();
  }

  cambiarTipo(tipo: TipoAlerta | ''): void {
    this.filtros.tipo = tipo;
    this.aplicarFiltros();
  }

  cambiarTamano(tamano: number | string): void {
    this.filtros.tamano = Number(tamano) || 20;
    this.aplicarFiltros();
  }

  aplicarFiltros(): void {
    this.filtros.pagina = 0;
    this.cargarPagina();
  }

  limpiarFiltros(): void {
    this.filtros = {
      severidad: '',
      estado: '',
      tipo: '',
      busqueda: '',
      pagina: 0,
      tamano: this.filtros.tamano
    };
    this.cargarPagina();
  }

  irPagina(pagina: number): void {
    if (pagina < 0 || (this.totalPaginas > 0 && pagina >= this.totalPaginas)) {
      return;
    }
    this.filtros.pagina = pagina;
    this.cargarPagina();
  }

  paginas(): number[] {
    const total = this.totalPaginas;
    if (total <= 1) {
      return total === 0 ? [] : [0];
    }

    const inicio = Math.max(0, Math.min(this.filtros.pagina - 2, total - 5));
    const fin = Math.min(total, inicio + 5);
    return Array.from({ length: fin - inicio }, (_, indice) => inicio + indice);
  }

  trackByAlerta(_indice: number, alerta: AlertaSistema): number {
    return alerta.id;
  }

  puedeSeleccionar(alerta: AlertaSistema): boolean {
    return alerta.estado !== 'resuelta';
  }

  toggleSeleccion(alerta: AlertaSistema, event: Event): void {
    const marcado = (event.target as HTMLInputElement).checked;
    if (marcado) {
      this.seleccionados.add(alerta.id);
    } else {
      this.seleccionados.delete(alerta.id);
    }
  }

  toggleTodos(event: Event): void {
    const marcado = (event.target as HTMLInputElement).checked;
    this.seleccionados.clear();
    if (marcado) {
      this.alertas
        .filter(alerta => this.puedeSeleccionar(alerta))
        .forEach(alerta => this.seleccionados.add(alerta.id));
    }
  }

  marcarSeleccionadas(): void {
    if (this.idsSeleccionados.length === 0 || this.procesando) {
      return;
    }
    this.procesando = true;
    this.alertaService.marcarLeidas(this.idsSeleccionados).subscribe({
      next: () => this.finalizarAccion('Alertas marcadas como leídas.'),
      error: () => {
        this.procesando = false;
      }
    });
  }

  marcarTodas(): void {
    if (this.procesando) {
      return;
    }
    this.procesando = true;
    this.alertaService.marcarTodasLeidas().subscribe({
      next: () => this.finalizarAccion('Todas las alertas fueron marcadas como leídas.'),
      error: () => {
        this.procesando = false;
      }
    });
  }

  resolverSeleccionadas(): void {
    if (!this.esAdmin || this.idsSeleccionados.length === 0 || this.procesando) {
      return;
    }
    this.procesando = true;
    this.alertaService.resolverVarias(this.idsSeleccionados).subscribe({
      next: () => this.finalizarAccion('Alertas resueltas correctamente.'),
      error: () => {
        this.procesando = false;
      }
    });
  }

  marcarUna(alerta: AlertaSistema, event: Event): void {
    event.stopPropagation();
    if (alerta.estado !== 'nueva' || this.procesando) {
      return;
    }
    this.procesando = true;
    this.alertaService.marcarLeida(alerta.id).subscribe({
      next: () => this.finalizarAccion('Alerta marcada como leída.'),
      error: () => {
        this.procesando = false;
      }
    });
  }

  resolverUna(alerta: AlertaSistema, event: Event): void {
    event.stopPropagation();
    if (!this.esAdmin || alerta.estado === 'resuelta' || this.procesando) {
      return;
    }
    this.procesando = true;
    this.alertaService.resolver(alerta.id).subscribe({
      next: () => this.finalizarAccion('Alerta resuelta correctamente.'),
      error: () => {
        this.procesando = false;
      }
    });
  }

  abrirAlerta(alerta: AlertaSistema, event?: Event): void {
    event?.stopPropagation();
    if (alerta.estado === 'nueva') {
      this.alertaService.marcarLeida(alerta.id).subscribe({ error: () => {} });
    }
    this.navegarSegunAlerta(alerta);
  }

  claseSeveridad(severidad: SeveridadAlerta): string {
    return `severidad-${severidad.toLowerCase()}`;
  }

  claseEstado(estado: EstadoAlerta): string {
    return `estado-${estado}`;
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

  etiquetaEstado(estado: EstadoAlerta): string {
    const etiquetas: Record<EstadoAlerta, string> = {
      nueva: 'Nueva',
      leida: 'Leída',
      resuelta: 'Resuelta'
    };
    return etiquetas[estado];
  }

  etiquetaTipo(tipo: TipoAlerta): string {
    return this.tipos.find(opcion => opcion.valor === tipo)?.etiqueta || tipo;
  }

  iconoTipo(tipo: TipoAlerta): string {
    return this.tipos.find(opcion => opcion.valor === tipo)?.icono || 'bi-bell';
  }

  referenciaTexto(alerta: AlertaSistema): string {
    if (alerta.tipo === 'SUGERENCIA_REPOSICION') {
      return 'Resumen general';
    }
    if (alerta.referencia == null) {
      return '—';
    }
    if (alerta.tipo === 'STOCK_BAJO') {
      return `Producto #${alerta.referencia}`;
    }
    if (alerta.tipo === 'CAJA_ABIERTA_MAS_DE_24H') {
      return `Caja #${alerta.referencia}`;
    }
    return `Lote #${alerta.referencia}`;
  }

  private finalizarAccion(mensaje: string): void {
    this.procesando = false;
    this.seleccionados.clear();
    this.notificacionService.exito(mensaje);
  }

  private ordenarAlertas(alertas: AlertaSistema[]): AlertaSistema[] {
    const prioridad: Record<SeveridadAlerta, number> = {
      CRITICA: 4,
      ALTA: 3,
      MEDIA: 2,
      BAJA: 1
    };

    return [...alertas].sort((a, b) => {
      const diferenciaPrioridad = prioridad[b.severidad] - prioridad[a.severidad];
      if (diferenciaPrioridad !== 0) {
        return diferenciaPrioridad;
      }
      return new Date(b.fechaCreacion).getTime() - new Date(a.fechaCreacion).getTime();
    });
  }

  private navegarSegunAlerta(alerta: AlertaSistema): void {
    switch (alerta.tipo) {
      case 'STOCK_BAJO':
        this.router.navigate([this.esAdmin ? '/compras/reposicion' : '/productos']);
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

  private esHoy(fecha: string | null): boolean {
    if (!fecha) {
      return false;
    }
    const valor = new Date(fecha);
    const hoy = new Date();
    return (
      valor.getFullYear() === hoy.getFullYear() &&
      valor.getMonth() === hoy.getMonth() &&
      valor.getDate() === hoy.getDate()
    );
  }

  private severidadValida(valor: string | null): SeveridadAlerta | '' {
    const permitidos: SeveridadAlerta[] = ['BAJA', 'MEDIA', 'ALTA', 'CRITICA'];
    return permitidos.includes(valor as SeveridadAlerta) ? (valor as SeveridadAlerta) : '';
  }

  private estadoValido(valor: string | null): EstadoAlerta | '' {
    const permitidos: EstadoAlerta[] = ['nueva', 'leida', 'resuelta'];
    return permitidos.includes(valor as EstadoAlerta) ? (valor as EstadoAlerta) : '';
  }

  private tipoValido(valor: string | null): TipoAlerta | '' {
    const permitidos: TipoAlerta[] = [
      'STOCK_BAJO',
      'PROXIMO_VENCIMIENTO',
      'LOTE_VENCIDO',
      'SUGERENCIA_REPOSICION',
      'CAJA_ABIERTA_MAS_DE_24H'
    ];
    const tipo = permitidos.includes(valor as TipoAlerta) ? (valor as TipoAlerta) : '';
    if (tipo && !this.esAdmin && (tipo === 'SUGERENCIA_REPOSICION' || tipo === 'CAJA_ABIERTA_MAS_DE_24H')) {
      return '';
    }
    return tipo;
  }
}
