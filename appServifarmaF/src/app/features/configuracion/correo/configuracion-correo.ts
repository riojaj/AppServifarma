import { ChangeDetectorRef, Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Subscription, forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import Swal from 'sweetalert2';
import { CorreoAdminService } from '../../../core/services/correo-admin';
import {
  CorreoCola,
  CorreoConfiguracion,
  CorreoConfiguracionRequest,
  CorreoDetalle,
  CorreoEstado,
  CorreoFiltros,
  CorreoIntento,
  CorreoPagina,
  CorreoResumen,
  CorreoTipo,
  ResultadoIntento
} from '../../../core/models/correo.model';
import { crearLeyenda, LeyendaEstadosComponent, LeyendaItem } from '../../../core/components/leyenda-estados/leyenda-estados';

type PestanaCorreo = 'smtp' | 'historial';

@Component({
  selector: 'app-configuracion-correo',
  standalone: true,
  imports: [CommonModule, FormsModule, LeyendaEstadosComponent],
  templateUrl: './configuracion-correo.html',
  styleUrls: ['./configuracion-correo.css']
})
export class ConfiguracionCorreoComponent implements OnInit, OnDestroy {
  readonly leyendaEstados: LeyendaItem[] = [
    crearLeyenda('Enviado', 'exito', 'Correo entregado correctamente'),
    crearLeyenda('Pendiente', 'alerta', 'En cola, aún no enviado'),
    crearLeyenda('En espera de conexión', 'naranja', 'Se reintentará al recuperar conexión'),
    crearLeyenda('Enviando', 'cyan', 'Envío en curso'),
    crearLeyenda('Fallido', 'peligro', 'Error en el envío'),
    crearLeyenda('Cancelado', 'neutro', 'Envío cancelado')
  ];
  pestanaActiva: PestanaCorreo = 'smtp';

  config: CorreoConfiguracion = this.configuracionPorDefecto();
  horaResumen = '07:00';
  horaOriginal = '07:00';
  passwordNueva = '';
  editandoPassword = false;
  destinatarioPrueba = '';
  cargandoConfig = false;
  guardandoConfig = false;
  configCargada = false;
  errorConfig = '';
  errores: string[] = [];
  enviandoPrueba = false;
  resultadoPrueba: { ok: boolean; texto: string } | null = null;

  resumen: CorreoResumen | null = null;
  cargandoResumen = false;
  paginaData: CorreoPagina | null = null;
  cargandoHistorial = false;
  actualizandoHistorial = false;
  filtros: CorreoFiltros = { estado: '', tipo: '', desde: '', hasta: '', destinatario: '' };
  pagina = 0;
  tamano = 20;

  detalleAbierto = false;
  detalle: CorreoDetalle | null = null;
  detalleId: number | null = null;
  cargandoDetalle = false;
  errorDetalle = '';
  accionandoId: number | null = null;

  private subConfig?: Subscription;
  private subGuardar?: Subscription;
  private subPrueba?: Subscription;
  private subResumen?: Subscription;
  private subHistorial?: Subscription;
  private subDetalle?: Subscription;
  private subAccion?: Subscription;
  private intervaloCarga: number | null = null;
  private temporizadorBusqueda: ReturnType<typeof setTimeout> | null = null;
  private readonly alCambiarVisibilidad = (): void => this.onVisibilidadCambia();

  constructor(
    private correoService: CorreoAdminService,
    private route: ActivatedRoute,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const query = this.route.snapshot.queryParamMap;
    const tab = query.get('tab');
    const destinatario = query.get('destinatario');
    if (destinatario) {
      this.filtros.destinatario = destinatario;
    }
    this.pestanaActiva = tab === 'historial' || destinatario ? 'historial' : 'smtp';

    document.addEventListener('visibilitychange', this.alCambiarVisibilidad);

    if (this.pestanaActiva === 'historial') {
      this.cargarResumen(true);
      this.cargarHistorial(false);
      this.iniciarAutoRefresh();
    } else {
      this.cargarConfiguracion();
    }
  }

  ngOnDestroy(): void {
    this.limpiarPassword();
    this.detenerAutoRefresh();
    document.removeEventListener('visibilitychange', this.alCambiarVisibilidad);
    if (this.temporizadorBusqueda) {
      clearTimeout(this.temporizadorBusqueda);
    }
    this.subConfig?.unsubscribe();
    this.subGuardar?.unsubscribe();
    this.subPrueba?.unsubscribe();
    this.subResumen?.unsubscribe();
    this.subHistorial?.unsubscribe();
    this.subDetalle?.unsubscribe();
    this.subAccion?.unsubscribe();
  }

  get configuracionIncompleta(): boolean {
    if (!this.config.activo) return false;
    return (
      !this.config.host?.trim() ||
      !this.config.puerto ||
      !this.config.usuario?.trim() ||
      !this.config.remitente?.trim() ||
      (!this.config.passwordConfigurada && !this.passwordNueva.trim())
    );
  }

  get totalPaginas(): number {
    return this.paginaData?.totalPaginas ?? 0;
  }

  get paginaActual(): number {
    return this.paginaData?.pagina ?? this.pagina;
  }

  get puedeAnterior(): boolean {
    return this.paginaActual > 0;
  }

  get puedeSiguiente(): boolean {
    return this.paginaActual + 1 < this.totalPaginas;
  }

  cambiarPestana(pestana: PestanaCorreo): void {
    if (pestana === this.pestanaActiva) return;

    if (this.pestanaActiva === 'smtp') {
      this.limpiarPassword();
    }

    this.pestanaActiva = pestana;
    this.errores = [];

    if (pestana === 'historial') {
      this.cargarResumen(true);
      this.cargarHistorial(false);
      this.iniciarAutoRefresh();
    } else {
      this.detenerAutoRefresh();
      if (!this.configCargada) {
        this.cargarConfiguracion();
      }
    }
  }

  cargarConfiguracion(): void {
    if (this.cargandoConfig) return;

    this.cargandoConfig = true;
    this.errorConfig = '';
    this.subConfig?.unsubscribe();
    this.subConfig = forkJoin({
      config: this.correoService.obtenerConfiguracion(),
      hora: this.correoService.obtenerHoraResumen().pipe(catchError(() => of('07:00')))
    }).subscribe({
      next: ({ config, hora }) => {
        this.config = { ...config };
        this.horaResumen = hora?.trim() || '07:00';
        this.horaOriginal = this.horaResumen;
        this.configCargada = true;
        this.cargandoConfig = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoConfig = false;
        this.errorConfig = this.mensajeError(
          err,
          'No se pudo cargar la configuración de correo.'
        );
        this.cdr.detectChanges();
      }
    });
  }

  activarCambioPassword(): void {
    this.editandoPassword = true;
    this.passwordNueva = '';
  }

  cancelarCambioPassword(): void {
    this.limpiarPassword();
  }

  guardarConfiguracion(): void {
    if (this.guardandoConfig) return;

    this.errores = this.validarConfiguracion();
    if (this.errores.length > 0) {
      return;
    }

    this.guardandoConfig = true;
    this.resultadoPrueba = null;

    const body: CorreoConfiguracionRequest = {
      activo: this.config.activo,
      host: this.config.host.trim(),
      puerto: Number(this.config.puerto),
      usuario: this.config.usuario.trim(),
      seguridad: this.config.seguridad,
      remitente: this.config.remitente.trim(),
      nombreRemitente: this.config.nombreRemitente.trim(),
      reintentos: Number(this.config.reintentos),
      intervaloReintentoMin: Number(this.config.intervaloReintentoMin),
      timeoutSegundos: Number(this.config.timeoutSegundos),
      retencionDias: Number(this.config.retencionDias)
    };
    if (this.editandoPassword && this.passwordNueva.trim()) {
      body.password = this.passwordNueva;
    }

    const horaCambio = this.horaResumen !== this.horaOriginal;

    this.subGuardar?.unsubscribe();
    this.subGuardar = this.correoService.actualizarConfiguracion(body).subscribe({
      next: (config) => {
        this.config = { ...config };
        this.limpiarPassword();

        if (!horaCambio) {
          this.guardandoConfig = false;
          this.cdr.detectChanges();
          this.mostrarToast('Configuración de correo guardada.');
          return;
        }

        this.subGuardar = this.correoService.actualizarHoraResumen(this.horaResumen).subscribe({
          next: () => {
            this.horaOriginal = this.horaResumen;
            this.guardandoConfig = false;
            this.cdr.detectChanges();
            this.mostrarToast('Configuración de correo guardada.');
          },
          error: (err) => {
            this.guardandoConfig = false;
            this.errores = [
              this.mensajeError(
                err,
                'La configuración SMTP se guardó, pero no se pudo actualizar la hora del resumen diario.'
              )
            ];
            this.cdr.detectChanges();
          }
        });
      },
      error: (err) => {
        this.guardandoConfig = false;
        this.errores = [
          this.mensajeError(err, 'No se pudo guardar la configuración de correo.')
        ];
        this.cdr.detectChanges();
      }
    });
  }

  enviarPrueba(): void {
    if (this.enviandoPrueba) return;

    const destino = this.destinatarioPrueba.trim();
    if (destino && !this.emailValido(destino)) {
      this.resultadoPrueba = {
        ok: false,
        texto: 'Ingresa un correo de destino válido para la prueba.'
      };
      return;
    }

    this.enviandoPrueba = true;
    this.resultadoPrueba = null;
    this.subPrueba?.unsubscribe();
    this.subPrueba = this.correoService.enviarPrueba(destino || undefined).subscribe({
      next: (respuesta) => {
        this.enviandoPrueba = false;
        this.resultadoPrueba = {
          ok: respuesta.enviado,
          texto: respuesta.enviado
            ? `Correo de prueba enviado a ${respuesta.destinatario}.`
            : respuesta.mensaje || 'No se pudo enviar el correo de prueba.'
        };
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.enviandoPrueba = false;
        this.resultadoPrueba = {
          ok: false,
          texto: this.mensajeError(err, 'No se pudo enviar el correo de prueba.')
        };
        this.cdr.detectChanges();
      }
    });
  }

  cargarResumen(silencioso = true): void {
    if (!this.resumen) {
      this.cargandoResumen = true;
    }
    this.subResumen?.unsubscribe();
    this.subResumen = this.correoService.resumen().subscribe({
      next: (resumen) => {
        this.resumen = resumen;
        this.cargandoResumen = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.cargandoResumen = false;
        this.cdr.detectChanges();
      }
    });
  }

  cargarHistorial(silencioso = false): void {
    this.actualizandoHistorial = !silencioso;
    if (!this.paginaData) {
      this.cargandoHistorial = true;
    }

    this.subHistorial?.unsubscribe();
    this.subHistorial = this.correoService.listar(this.filtros, this.pagina, this.tamano).subscribe({
      next: (pagina) => {
        this.paginaData = pagina;
        this.cargandoHistorial = false;
        this.actualizandoHistorial = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoHistorial = false;
        this.actualizandoHistorial = false;
        if (!silencioso) {
          this.mostrarError(err, 'No se pudo cargar el historial de envíos.');
        }
        this.cdr.detectChanges();
      }
    });
  }

  aplicarFiltros(): void {
    this.pagina = 0;
    this.cargarHistorial(false);
    this.cargarResumen(true);
  }

  onBusquedaCambio(): void {
    if (this.temporizadorBusqueda) {
      clearTimeout(this.temporizadorBusqueda);
    }
    this.temporizadorBusqueda = setTimeout(() => this.aplicarFiltros(), 350);
  }

  limpiarFiltros(): void {
    this.filtros = { estado: '', tipo: '', desde: '', hasta: '', destinatario: '' };
    this.pagina = 0;
    this.cargarHistorial(false);
  }

  cambiarTamano(): void {
    this.pagina = 0;
    this.cargarHistorial(false);
  }

  irPagina(pagina: number): void {
    if (pagina < 0 || pagina >= this.totalPaginas) return;
    this.pagina = pagina;
    this.cargarHistorial(false);
  }

  abrirDetalle(correo: CorreoCola): void {
    this.detalleAbierto = true;
    this.detalleId = correo.id;
    this.detalle = null;
    this.errorDetalle = '';
    this.cargarDetalle(correo.id);
  }

  cerrarDetalle(): void {
    this.detalleAbierto = false;
    this.detalle = null;
    this.detalleId = null;
    this.errorDetalle = '';
    this.subDetalle?.unsubscribe();
  }

  async reintentar(correo: CorreoCola): Promise<void> {
    if (this.accionandoId !== null) return;

    const confirmacion = await Swal.fire({
      title: '¿Reintentar envío?',
      text: `Se reprogramará el correo para ${correo.destinatario}.`,
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: 'Sí, reintentar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#2563eb',
      cancelButtonColor: '#6b7280',
      reverseButtons: true
    });
    if (!confirmacion.isConfirmed) return;

    this.accionandoId = correo.id;
    this.subAccion?.unsubscribe();
    this.subAccion = this.correoService.reintentar(correo.id).subscribe({
      next: () => {
        this.accionandoId = null;
        this.cdr.detectChanges();
        this.mostrarToast('Correo reprogramado para reintento.');
        this.refrescarTrasAccion(correo.id);
      },
      error: (err) => {
        this.accionandoId = null;
        this.cdr.detectChanges();
        this.mostrarError(err, 'No se pudo reintentar el correo.');
      }
    });
  }

  async cancelar(correo: CorreoCola): Promise<void> {
    if (this.accionandoId !== null) return;

    const confirmacion = await Swal.fire({
      title: '¿Cancelar envío?',
      text: 'El correo pendiente ya no se enviará.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonText: 'Sí, cancelar',
      cancelButtonText: 'Volver',
      confirmButtonColor: '#dc2626',
      cancelButtonColor: '#6b7280',
      reverseButtons: true
    });
    if (!confirmacion.isConfirmed) return;

    this.accionandoId = correo.id;
    this.subAccion?.unsubscribe();
    this.subAccion = this.correoService.cancelar(correo.id).subscribe({
      next: () => {
        this.accionandoId = null;
        this.cdr.detectChanges();
        this.mostrarToast('Correo cancelado.');
        this.refrescarTrasAccion(correo.id);
      },
      error: (err) => {
        this.accionandoId = null;
        this.cdr.detectChanges();
        this.mostrarError(err, 'No se pudo cancelar el correo.');
      }
    });
  }

  puedeReintentar(correo: CorreoCola): boolean {
    return correo.estado === 'FALLIDO' || correo.estado === 'EN_ESPERA_CONEXION';
  }

  puedeCancelar(correo: CorreoCola): boolean {
    return correo.estado === 'PENDIENTE';
  }

  etiquetaEstado(estado: CorreoEstado): string {
    switch (estado) {
      case 'ENVIADO':
        return 'Enviado';
      case 'PENDIENTE':
        return 'Pendiente';
      case 'EN_ESPERA_CONEXION':
        return 'En espera de conexión';
      case 'FALLIDO':
        return 'Fallido';
      case 'CANCELADO':
        return 'Cancelado';
      case 'ENVIANDO':
        return 'Enviando';
      default:
        return estado;
    }
  }

  claseEstado(estado: CorreoEstado): string {
    return `estado-${estado.toLowerCase()}`;
  }

  etiquetaTipo(tipo: CorreoTipo): string {
    switch (tipo) {
      case 'RESUMEN_ALERTAS':
        return 'Resumen de alertas';
      case 'CIERRE_CAJA':
        return 'Cierre de caja';
      case 'ORDEN_COMPRA':
        return 'Orden de compra';
      case 'PRUEBA':
        return 'Prueba';
      default:
        return tipo;
    }
  }

  etiquetaResultado(resultado: ResultadoIntento): string {
    switch (resultado) {
      case 'EXITOSO':
        return 'Exitoso';
      case 'FALLIDO':
        return 'Fallido';
      case 'ERROR_CONEXION':
        return 'Error de conexión';
      case 'ERROR_AUTENTICACION':
        return 'Error de autenticación';
      case 'ERROR_VALIDACION':
        return 'Error de validación';
      default:
        return resultado;
    }
  }

  claseResultado(resultado: ResultadoIntento): string {
    return `resultado-${resultado.toLowerCase()}`;
  }

  trackByCorreo(_: number, correo: CorreoCola): number {
    return correo.id;
  }

  trackByIntento(_: number, intento: CorreoIntento): number {
    return intento.id;
  }

  private cargarDetalle(id: number): void {
    this.cargandoDetalle = true;
    this.subDetalle?.unsubscribe();
    this.subDetalle = this.correoService.detalle(id).subscribe({
      next: (detalle) => {
        this.detalle = detalle;
        this.cargandoDetalle = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoDetalle = false;
        this.errorDetalle = this.mensajeError(err, 'No se pudo cargar el detalle del envío.');
        this.cdr.detectChanges();
      }
    });
  }

  private refrescarTrasAccion(id: number): void {
    this.cargarHistorial(true);
    this.cargarResumen(true);
    if (this.detalleAbierto && this.detalleId === id) {
      this.cargarDetalle(id);
    }
  }

  private iniciarAutoRefresh(): void {
    this.detenerAutoRefresh();
    if (document.visibilityState !== 'visible') return;

    this.intervaloCarga = window.setInterval(() => {
      if (document.visibilityState === 'visible' && this.pestanaActiva === 'historial') {
        this.cargarHistorial(true);
        this.cargarResumen(true);
      }
    }, 20000);
  }

  private detenerAutoRefresh(): void {
    if (this.intervaloCarga !== null) {
      window.clearInterval(this.intervaloCarga);
      this.intervaloCarga = null;
    }
  }

  private onVisibilidadCambia(): void {
    if (document.visibilityState === 'visible') {
      if (this.pestanaActiva === 'historial') {
        this.cargarHistorial(true);
        this.cargarResumen(true);
        this.iniciarAutoRefresh();
      }
    } else {
      this.detenerAutoRefresh();
    }
  }

  private limpiarPassword(): void {
    this.passwordNueva = '';
    this.editandoPassword = false;
  }

  private validarConfiguracion(): string[] {
    const errores: string[] = [];
    const host = this.config.host?.trim() ?? '';
    const remitente = this.config.remitente?.trim() ?? '';
    const usuario = this.config.usuario?.trim() ?? '';
    const puerto = Number(this.config.puerto);
    const reintentos = Number(this.config.reintentos);
    const intervalo = Number(this.config.intervaloReintentoMin);

    if (!Number.isInteger(puerto) || puerto < 1 || puerto > 65535) {
      errores.push('El puerto debe ser un número entero entre 1 y 65535.');
    }
    if (host && !/^[a-zA-Z0-9]([a-zA-Z0-9\-.]*[a-zA-Z0-9])?$/.test(host)) {
      errores.push('El servidor SMTP no tiene un formato válido (ej. smtp.gmail.com).');
    }
    if (this.config.activo && !host) {
      errores.push('Indica el servidor SMTP para activar el envío de correos.');
    }
    if (remitente && !this.emailValido(remitente)) {
      errores.push('El correo remitente no tiene un formato válido.');
    }
    if (this.config.activo && !remitente) {
      errores.push('Indica el correo remitente para activar el envío de correos.');
    }
    if (this.config.activo && !usuario) {
      errores.push('Indica el usuario SMTP para activar el envío de correos.');
    }
    if (this.editandoPassword && !this.passwordNueva.trim()) {
      errores.push('Ingresa la nueva contraseña o cancela el cambio.');
    }
    if (this.config.activo && !this.config.passwordConfigurada && !this.passwordNueva.trim()) {
      errores.push('Configura la contraseña SMTP para activar el envío de correos.');
    }
    if (!Number.isInteger(reintentos) || reintentos < 0 || reintentos > 20) {
      errores.push('Los reintentos deben ser un número entero entre 0 y 20.');
    }
    if (!Number.isInteger(intervalo) || intervalo < 1 || intervalo > 1440) {
      errores.push('El intervalo entre reintentos debe ser un número entero entre 1 y 1440 minutos.');
    }
    if (!this.horaValida(this.horaResumen)) {
      errores.push('La hora del resumen diario debe tener formato HH:mm (ej. 07:00).');
    }
    if (this.config.seguridad !== 'STARTTLS' && this.config.seguridad !== 'SSL') {
      errores.push('La seguridad SMTP debe ser STARTTLS o SSL.');
    }
    if ((this.config.nombreRemitente ?? '').length > 100) {
      errores.push('El nombre del remitente no puede superar los 100 caracteres.');
    }

    return errores;
  }

  /** Error inline bajo el campo: solo tras un intento de guardar (errores no vacío). */
  campoInvalido(campo: 'host' | 'puerto' | 'usuario' | 'remitente' | 'reintentos' | 'intervalo' | 'horaResumen' | 'password'): boolean {
    if (!this.errores.length) return false;
    const host = this.config.host?.trim() ?? '';
    const remitente = this.config.remitente?.trim() ?? '';
    const usuario = this.config.usuario?.trim() ?? '';
    const puerto = Number(this.config.puerto);
    const reintentos = Number(this.config.reintentos);
    const intervalo = Number(this.config.intervaloReintentoMin);
    switch (campo) {
      case 'host': return !host || !/^[a-zA-Z0-9]([a-zA-Z0-9\-.]*[a-zA-Z0-9])?$/.test(host);
      case 'puerto': return !Number.isInteger(puerto) || puerto < 1 || puerto > 65535;
      case 'usuario': return this.config.activo && !usuario;
      case 'remitente': return !remitente ? this.config.activo : !this.emailValido(remitente);
      case 'reintentos': return !Number.isInteger(reintentos) || reintentos < 0 || reintentos > 20;
      case 'intervalo': return !Number.isInteger(intervalo) || intervalo < 1 || intervalo > 1440;
      case 'horaResumen': return !this.horaValida(this.horaResumen);
      case 'password': return (this.editandoPassword && !this.passwordNueva.trim())
        || (this.config.activo && !this.config.passwordConfigurada && !this.passwordNueva.trim());
    }
  }

  private emailValido(valor: string): boolean {
    return /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(valor);
  }

  private horaValida(valor: string): boolean {
    return /^([01]\d|2[0-3]):[0-5]\d$/.test(valor);
  }

  private mensajeError(err: unknown, porDefecto: string): string {
    const error = err as { error?: { mensaje?: string; message?: string }; message?: string };
    const mensaje = error?.error?.mensaje || error?.error?.message || error?.message;
    return typeof mensaje === 'string' && mensaje.trim() ? mensaje : porDefecto;
  }

  private mostrarToast(texto: string): void {
    Swal.fire({
      toast: true,
      position: 'top-end',
      icon: 'success',
      title: texto,
      showConfirmButton: false,
      timer: 2200
    });
  }

  private mostrarError(err: unknown, porDefecto: string): void {
    Swal.fire({
      icon: 'error',
      title: 'No se pudo completar la acción',
      text: this.mensajeError(err, porDefecto),
      confirmButtonColor: '#2563eb'
    });
  }

  private configuracionPorDefecto(): CorreoConfiguracion {
    return {
      activo: false,
      host: '',
      puerto: 587,
      usuario: '',
      passwordConfigurada: false,
      seguridad: 'STARTTLS',
      remitente: '',
      nombreRemitente: 'ServiFarma',
      reintentos: 3,
      intervaloReintentoMin: 3,
      timeoutSegundos: 10,
      retencionDias: 90
    };
  }
}
