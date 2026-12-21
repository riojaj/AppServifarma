import { Component, OnInit, AfterViewInit, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ConfiguracionService } from '../../../../core/services/configuracion';
import {
  ConfiguracionGeneral,
  ConfiguracionSeguridad,
  ConfiguracionesDinamicas,
  SolicitudCodigoResponse
} from '../../../../core/models/configuracion.model';
import { AuthService } from '../../../../core/auth';
import { Router, RouterModule } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import Swal from 'sweetalert2';
import { ConfiguracionCorreoComponent } from '../../correo/configuracion-correo';
import { SoundService } from '../../../../core/services/sound';

type SeccionConfiguracion = 'general' | 'seguridad' | 'correo' | 'apiKeys' | 'sonidos';

@Component({
  selector: 'app-configuracion-seguridad',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, ConfiguracionCorreoComponent],
  templateUrl: './configuracion-seguridad.html',
  styleUrls: ['./configuracion-seguridad.css']
})
export class ConfiguracionSeguridadComponent implements OnInit, AfterViewInit {
  seccionActiva: SeccionConfiguracion = 'seguridad';
  esAdmin: boolean = true;

  config: ConfiguracionSeguridad = {
    tiempo_inactividad_minutos: '',
    horas_cierre_turno: '',
    intentos_fallidos_maximos: '',
    bloqueo_minutos: ''
  };

  cargando: boolean = false;
  guardando: boolean = false;
  errorCarga: boolean = false;
  mensajeError: string = '';
  configCargada: boolean = false;
  private primeraCarga: boolean = true; // para evitar duplicados

  // ===== Configuración general de la empresa =====
  general: ConfiguracionGeneral = this.generalPorDefecto();
  generalAnterior: ConfiguracionGeneral = this.generalPorDefecto();
  cargandoGeneral: boolean = false;
  guardandoGeneral: boolean = false;
  errorGeneral: string = '';
  generalCargada: boolean = false;

  // ===== Configuraciones dinámicas (pestaña Correo y API Keys) =====
  dinamicas: ConfiguracionesDinamicas = this.dinamicasPorDefecto();
  dinamicasAnteriores: ConfiguracionesDinamicas = this.dinamicasPorDefecto();
  cargandoDinamicas: boolean = false;
  guardandoDinamicas: boolean = false;
  errorDinamicas: string = '';
  dinamicasCargadas: boolean = false;

  // ===== Preferencia local de sonidos =====
  sonidoHabilitado: boolean = true;

  // Secretos "write-only": solo se envían si el administrador escribe uno nuevo.
  smtpPasswordNueva: string = '';
  jsonpeApiKeyNueva: string = '';
  cloudinaryApiKeyNueva: string = '';
  cloudinaryApiSecretNueva: string = '';

  get operacionEnCurso(): boolean {
    return this.cargando || this.guardando;
  }

  private valoresAnteriores: ConfiguracionSeguridad = { ...this.config };

  constructor(
    private configService: ConfiguracionService,
    private authService: AuthService,
    private router: Router,
    private cdr: ChangeDetectorRef,
    private soundService: SoundService
  ) { }

  ngOnInit(): void {
    this.esAdmin = this.authService.isAdmin();
    if (!this.esAdmin) {
      this.seccionActiva = 'sonidos';
      this.sonidoHabilitado = this.soundService.habilitado;
      return;
    }
    this.seccionActiva = this.router.url.includes('/configuracion/correo')
      ? 'correo'
      : 'seguridad';
    this.sonidoHabilitado = this.soundService.habilitado;
  }

  cambiarSonidos(): void {
    this.soundService.setHabilitado(this.sonidoHabilitado);
    if (this.sonidoHabilitado) {
      this.soundService.play('exito');
    }
  }

  probarSonido(): void {
    this.soundService.play('exito');
  }

  ngAfterViewInit(): void {
    if (this.primeraCarga) {
      this.primeraCarga = false;
      if (this.seccionActiva === 'seguridad') {
        setTimeout(() => {
          this.cargarConfiguracion();
        }, 100);
      }
    }
  }

  cambiarSeccion(seccion: SeccionConfiguracion): void {
    if (seccion === this.seccionActiva) return;
    if (!this.esAdmin && seccion !== 'sonidos') return;
    this.seccionActiva = seccion;
    if (seccion === 'general' && !this.generalCargada) {
      this.cargarGeneral();
    }
    if (seccion === 'seguridad' && !this.configCargada) {
      this.cargarConfiguracion();
    }
    if (seccion === 'apiKeys' && !this.dinamicasCargadas) {
      this.cargarDinamicas();
    }
  }

  cargarConfiguracion(): void {
    if (this.operacionEnCurso) return;

    this.cargando = true;
    this.errorCarga = false;
    this.mensajeError = '';

    this.configService.obtenerConfiguracion().subscribe({
      next: (data) => {
        const datos = data ?? ({} as ConfiguracionSeguridad);
        this.config = {
          tiempo_inactividad_minutos: datos.tiempo_inactividad_minutos ?? '',
          horas_cierre_turno: datos.horas_cierre_turno ?? '',
          intentos_fallidos_maximos: datos.intentos_fallidos_maximos ?? '',
          bloqueo_minutos: datos.bloqueo_minutos ?? ''
        };
        this.valoresAnteriores = { ...this.config };
        this.cargando = false;
        this.errorCarga = false;
        this.configCargada = true;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargando = false;
        this.errorCarga = true;

        if (err.status === 403) {
          this.mensajeError = 'No tienes permisos para acceder a esta configuración. Contacta al administrador.';
        } else if (err.status === 401) {
          this.mensajeError = 'Tu sesión ha expirado. Inicia sesión nuevamente.';
          this.authService.logout();
          this.router.navigate(['/login']);
        } else {
          this.mensajeError = this.mensajeErrorDe(err, 'Error al cargar la configuración. Intenta de nuevo.');
        }

        this.cdr.detectChanges();
        this.mostrarError(err, this.mensajeError);
      }
    });
  }

  async guardarConfiguracion(): Promise<void> {
    if (this.guardando) return;

    const errorValidacion = this.validarConfiguracion();
    if (errorValidacion) {
      Swal.fire({
        icon: 'warning',
        title: 'Datos inválidos',
        text: errorValidacion,
        confirmButtonColor: '#2563eb',
        customClass: { popup: 'swal-farmaceutico' }
      });
      return;
    }

    const cambioTiempoInactividad =
      this.config.tiempo_inactividad_minutos !== this.valoresAnteriores.tiempo_inactividad_minutos;
    const cambioHorasCierre =
      this.config.horas_cierre_turno !== this.valoresAnteriores.horas_cierre_turno;

    const valores: Record<string, string> = {};
    const tiempo = String(this.config.tiempo_inactividad_minutos ?? '').trim();
    const horas = String(this.config.horas_cierre_turno ?? '').trim();
    if (tiempo) valores['tiempo_inactividad_minutos'] = tiempo;
    if (horas) valores['horas_cierre_turno'] = horas;
    // Estas dos claves no se editan en esta pantalla; solo se envían si existen
    // para no bloquear el guardado en instalaciones recientes sin valores.
    const intentos = String(this.config.intentos_fallidos_maximos ?? '').trim();
    const bloqueo = String(this.config.bloqueo_minutos ?? '').trim();
    if (intentos) valores['intentos_fallidos_maximos'] = intentos;
    if (bloqueo) valores['bloqueo_minutos'] = bloqueo;

    this.guardando = true;
    this.cdr.detectChanges();

    const guardado = await this.ejecutarGuardadoConVerificacion(valores);

    this.guardando = false;
    this.cdr.detectChanges();
    if (!guardado) return;

    this.valoresAnteriores = { ...this.config };

    Swal.fire({
      icon: 'success',
      title: 'Configuración actualizada',
      text: 'Los cambios se aplicarán a partir de ahora.',
      timer: 2000,
      showConfirmButton: false,
      customClass: { popup: 'swal-farmaceutico' }
    });

    if (cambioTiempoInactividad || cambioHorasCierre) {
      Swal.fire({
        icon: 'info',
        title: 'Cerrando sesión',
        text: 'La sesión se cerrará para aplicar los nuevos parámetros de seguridad.',
        timer: 2500,
        showConfirmButton: false,
        customClass: { popup: 'swal-farmaceutico' }
      }).then(() => {
        this.authService.logout();
        this.router.navigate(['/login']);
      });
    }
  }

  // ============================================================
  // CONFIGURACIÓN GENERAL DE LA EMPRESA
  // ============================================================

  cargarGeneral(): void {
    if (this.cargandoGeneral) return;

    this.cargandoGeneral = true;
    this.errorGeneral = '';

    this.configService.obtenerConfiguracionGeneral().subscribe({
      next: (data) => {
        this.general = { ...this.generalPorDefecto(), ...(data ?? {}) };
        this.generalAnterior = { ...this.general };
        this.generalCargada = true;
        this.cargandoGeneral = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoGeneral = false;
        this.errorGeneral = this.mensajeErrorDe(
          err,
          'No se pudo cargar la configuración general.'
        );
        this.cdr.detectChanges();
        this.mostrarError(err, this.errorGeneral);
      }
    });
  }

  async guardarGeneral(): Promise<void> {
    if (this.guardandoGeneral) return;

    const errorValidacion = this.validarGeneral();
    if (errorValidacion) {
      Swal.fire({
        icon: 'warning',
        title: 'Datos inválidos',
        text: errorValidacion,
        confirmButtonColor: '#2563eb',
        customClass: { popup: 'swal-farmaceutico' }
      });
      return;
    }

    this.guardandoGeneral = true;
    this.cdr.detectChanges();

    try {
      const actualizado = await firstValueFrom(
        this.configService.actualizarConfiguracionGeneral({
          ...this.general,
          razonSocial: (this.general.razonSocial || '').trim(),
          ruc: (this.general.ruc || '').trim(),
          direccionFiscal: (this.general.direccionFiscal || '').trim(),
          moneda: (this.general.moneda || '').trim().toUpperCase(),
          impresoraTicket: (this.general.impresoraTicket || '').trim()
        })
      );
      this.general = { ...this.generalPorDefecto(), ...actualizado };
      this.generalAnterior = { ...this.general };

      Swal.fire({
        icon: 'success',
        title: 'Datos actualizados',
        text: 'La información de la empresa se aplicó correctamente.',
        timer: 2200,
        showConfirmButton: false,
        customClass: { popup: 'swal-farmaceutico' }
      });
    } catch (err) {
      this.mostrarError(err, 'No se pudo guardar la configuración general.');
    } finally {
      this.guardandoGeneral = false;
      this.cdr.detectChanges();
    }
  }

  private validarGeneral(): string | null {
    if (!(this.general.razonSocial || '').trim()) {
      return 'La razón social es obligatoria.';
    }
    if (!/^\d{11}$/.test((this.general.ruc || '').trim())) {
      return 'El RUC debe tener exactamente 11 dígitos.';
    }
    if (!(this.general.direccionFiscal || '').trim()) {
      return 'La dirección fiscal es obligatoria.';
    }
    if (!(this.general.moneda || '').trim()) {
      return 'Selecciona la moneda.';
    }
    const igv = Number(this.general.igv);
    if (!Number.isFinite(igv) || igv < 0 || igv > 100) {
      return 'El IGV debe ser un número entre 0 y 100.';
    }
    if (!(this.general.impresoraTicket || '').trim()) {
      return 'La impresora de tickets es obligatoria.';
    }
    const dias = Number(this.general.diasLimiteDevolucion);
    if (!Number.isInteger(dias) || dias < 1 || dias > 365) {
      return 'Los días límite de devolución deben estar entre 1 y 365.';
    }
    return null;
  }

  // ============================================================
  // CONFIGURACIONES DINÁMICAS (CORREO Y API KEYS)
  // ============================================================

  cargarDinamicas(): void {
    if (this.cargandoDinamicas) return;

    this.cargandoDinamicas = true;
    this.errorDinamicas = '';

    this.configService.obtenerConfiguracionesDinamicas().subscribe({
      next: (data) => {
        this.dinamicas = { ...data };
        this.dinamicasAnteriores = { ...data };
        this.dinamicasCargadas = true;
        this.cargandoDinamicas = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.cargandoDinamicas = false;
        this.errorDinamicas = this.mensajeErrorDe(
          err,
          'No se pudieron cargar las configuraciones dinámicas.'
        );
        this.cdr.detectChanges();
        this.mostrarError(err, this.errorDinamicas);
      }
    });
  }

  async guardarDinamicas(): Promise<void> {
    if (this.guardandoDinamicas) return;

    const errorValidacion = this.validarDinamicas();
    if (errorValidacion) {
      Swal.fire({
        icon: 'warning',
        title: 'Datos inválidos',
        text: errorValidacion,
        confirmButtonColor: '#2563eb',
        customClass: { popup: 'swal-farmaceutico' }
      });
      return;
    }

    const valores: Record<string, string> = {};

    if (this.dinamicas.smtpUsuario !== this.dinamicasAnteriores.smtpUsuario) {
      valores['spring.mail.username'] = (this.dinamicas.smtpUsuario || '').trim();
    }
    if (this.smtpPasswordNueva.trim()) {
      valores['spring.mail.password'] = this.smtpPasswordNueva.trim();
    }
    if (this.jsonpeApiKeyNueva.trim()) {
      valores['jsonpe.api-key'] = this.jsonpeApiKeyNueva.trim();
    }
    if (this.dinamicas.cloudinaryCloudName !== this.dinamicasAnteriores.cloudinaryCloudName) {
      valores['cloudinary.cloud-name'] = (this.dinamicas.cloudinaryCloudName || '').trim();
    }
    if (this.cloudinaryApiKeyNueva.trim()) {
      valores['cloudinary.api-key'] = this.cloudinaryApiKeyNueva.trim();
    }
    if (this.cloudinaryApiSecretNueva.trim()) {
      valores['cloudinary.api-secret'] = this.cloudinaryApiSecretNueva.trim();
    }
    if (Number(this.dinamicas.jwtExpiracion) !== Number(this.dinamicasAnteriores.jwtExpiracion)) {
      valores['jwt.expiration'] = String(this.dinamicas.jwtExpiracion);
    }

    if (Object.keys(valores).length === 0) {
      Swal.fire({
        icon: 'info',
        title: 'Sin cambios',
        text: 'No has modificado ningún valor.',
        confirmButtonColor: '#2563eb',
        customClass: { popup: 'swal-farmaceutico' }
      });
      return;
    }

    const confirmacion = await Swal.fire({
      icon: 'question',
      title: '¿Guardar y aplicar cambios?',
      text: 'Las credenciales y parámetros se actualizarán de inmediato.',
      showCancelButton: true,
      confirmButtonText: 'Sí, guardar',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#2563eb',
      cancelButtonColor: '#6b7280',
      reverseButtons: true,
      customClass: { popup: 'swal-farmaceutico' }
    });
    if (!confirmacion.isConfirmed) return;

    this.guardandoDinamicas = true;
    this.cdr.detectChanges();

    try {
      await firstValueFrom(this.configService.guardarConfiguracionesDirecto(valores));
      this.limpiarSecretos();
      this.cargarDinamicas();

      Swal.fire({
        icon: 'success',
        title: 'Configuración aplicada',
        text: 'Los cambios se aplicaron sin reiniciar el servidor.',
        timer: 2200,
        showConfirmButton: false,
        customClass: { popup: 'swal-farmaceutico' }
      });
    } catch (err) {
      this.mostrarError(err, 'No se pudieron guardar las configuraciones.');
    } finally {
      this.guardandoDinamicas = false;
      this.cdr.detectChanges();
    }
  }

  /**
   * Doble verificación: contraseña actual -> código de 6 dígitos por correo.
   * Devuelve true si el backend guardó y aplicó los cambios.
   */
  private async ejecutarGuardadoConVerificacion(
    valores: Record<string, string>
  ): Promise<boolean> {
    const passwordRes = await Swal.fire({
      title: 'Verifica tu identidad',
      html: 'Ingresa tu contraseña actual de administrador para continuar.',
      input: 'password',
      inputLabel: 'Contraseña actual',
      inputPlaceholder: '••••••••',
      inputAttributes: { autocomplete: 'current-password' },
      showCancelButton: true,
      confirmButtonText: 'Enviar código',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#2563eb',
      cancelButtonColor: '#6b7280',
      reverseButtons: true,
      inputValidator: (valor) => (!valor ? 'Ingresa tu contraseña actual' : null),
      customClass: { popup: 'swal-farmaceutico' }
    });
    if (!passwordRes.isConfirmed) return false;

    let solicitud: SolicitudCodigoResponse;
    try {
      solicitud = await firstValueFrom(
        this.configService.solicitarCodigo((passwordRes.value as string) || '')
      );
    } catch (err) {
      this.mostrarError(err, 'No se pudo enviar el código de verificación.');
      return false;
    }

    const codigoRes = await Swal.fire({
      title: 'Código de verificación',
      html: `Se envió un código de 6 dígitos a <b>${solicitud.correoEnmascarado}</b>.<br>` +
        `Expira en ${solicitud.expiraEnMinutos} minutos.`,
      input: 'text',
      inputLabel: 'Código de 6 dígitos',
      inputPlaceholder: '000000',
      inputAttributes: {
        maxlength: '6',
        inputmode: 'numeric',
        autocomplete: 'one-time-code'
      },
      showCancelButton: true,
      confirmButtonText: 'Guardar cambios',
      cancelButtonText: 'Cancelar',
      confirmButtonColor: '#2563eb',
      cancelButtonColor: '#6b7280',
      reverseButtons: true,
      inputValidator: (valor) =>
        !/^\d{6}$/.test((valor || '').trim()) ? 'Ingresa el código de 6 dígitos' : null,
      customClass: { popup: 'swal-farmaceutico' }
    });
    if (!codigoRes.isConfirmed) return false;

    try {
      await firstValueFrom(
        this.configService.guardarConfiguraciones(
          (codigoRes.value as string).trim(),
          valores
        )
      );
      return true;
    } catch (err) {
      this.mostrarError(err, 'No se pudieron guardar las configuraciones.');
      return false;
    }
  }

  private validarConfiguracion(): string | null {
    const minutosInactividad = parseInt(this.config.tiempo_inactividad_minutos, 10);
    if (isNaN(minutosInactividad) || minutosInactividad < 1) {
      return 'El tiempo de inactividad debe ser un número entero mayor a 0 (ej. 5).';
    }

    // El scheduler de sesiones usa LocalTime.parse: requiere formato HH:MM.
    const horasTexto = (this.config.horas_cierre_turno || '').trim();
    const horasArray = horasTexto.split(',').map(h => h.trim());
    if (!horasTexto || horasArray.length === 0 || horasArray.some(h => !this.esHoraValida(h))) {
      return 'Formato inválido. Usa horas en formato HH:MM separadas por coma (ej. 13:00,18:00)';
    }

    return null;
  }

  private validarDinamicas(): string | null {
    const expiracion = Number(this.dinamicas.jwtExpiracion);
    if (!Number.isFinite(expiracion) || expiracion <= 0) {
      return 'La expiración del JWT debe ser un número positivo en milisegundos (ej. 86400000).';
    }
    return null;
  }

  private esHoraValida(hora: string): boolean {
    const partes = hora.split(':');
    if (partes.length !== 2) return false;
    const h = parseInt(partes[0], 10);
    const m = parseInt(partes[1], 10);
    return !isNaN(h) && !isNaN(m) && h >= 0 && h < 24 && m >= 0 && m < 60;
  }

  reiniciarFormulario(): void {
    if (this.operacionEnCurso) return;
    Swal.fire({
      title: '¿Reiniciar cambios?',
      text: 'Se perderán todas las modificaciones sin guardar.',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#6b7280',
      cancelButtonColor: '#2563eb',
      confirmButtonText: 'Reiniciar',
      cancelButtonText: 'Cancelar',
      customClass: { popup: 'swal-farmaceutico' }
    }).then((result) => {
      if (result.isConfirmed) {
        this.config = { ...this.valoresAnteriores };
        this.errorCarga = false;
        this.cdr.detectChanges();
        Swal.fire({
          icon: 'info',
          title: 'Formulario reiniciado',
          text: 'Los cambios sin guardar han sido descartados.',
          timer: 1500,
          showConfirmButton: false,
          customClass: { popup: 'swal-farmaceutico' }
        });
      }
    });
  }

  private limpiarSecretos(): void {
    this.smtpPasswordNueva = '';
    this.jsonpeApiKeyNueva = '';
    this.cloudinaryApiKeyNueva = '';
    this.cloudinaryApiSecretNueva = '';
  }

  private mensajeErrorDe(err: unknown, porDefecto: string): string {
    const error = err as { error?: { mensaje?: string; message?: string }; message?: string };
    const mensaje = error?.error?.mensaje || error?.error?.message || error?.message;
    return typeof mensaje === 'string' && mensaje.trim() ? mensaje : porDefecto;
  }

  private mostrarError(err: unknown, porDefecto: string): void {
    Swal.fire({
      icon: 'error',
      title: 'No se pudo completar la operación',
      text: this.mensajeErrorDe(err, porDefecto),
      confirmButtonColor: '#2563eb',
      customClass: { popup: 'swal-farmaceutico' }
    });
  }

  private generalPorDefecto(): ConfiguracionGeneral {
    return {
      razonSocial: '',
      ruc: '',
      direccionFiscal: '',
      moneda: 'PEN',
      igv: 18,
      impresoraTicket: 'POS-80',
      diasLimiteDevolucion: 7
    };
  }

  private dinamicasPorDefecto(): ConfiguracionesDinamicas {
    return {
      tiempoInactividadMinutos: '',
      horasCierreTurno: '',
      smtpUsuario: '',
      smtpPasswordConfigurada: false,
      jsonpeApiKeyConfigurada: false,
      cloudinaryCloudName: '',
      cloudinaryApiKeyConfigurada: false,
      cloudinaryApiSecretConfigurada: false,
      jwtExpiracion: 86400000
    };
  }
}
