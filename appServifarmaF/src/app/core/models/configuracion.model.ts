// src/app/core/models/configuracion.model.ts
export interface ConfiguracionSeguridad {
  tiempo_inactividad_minutos: string;
  horas_cierre_turno: string;  // acepta "15:30" o "15:30,18:45"
  intentos_fallidos_maximos: string;
  bloqueo_minutos: string;
}

/**
 * Configuraciones dinámicas editables desde /configuracion/seguridad.
 * Los secretos (contraseña SMTP, API keys y API secret) solo indican si están
 * configurados; nunca se reciben en claro.
 */
export interface ConfiguracionesDinamicas {
  tiempoInactividadMinutos: string;
  horasCierreTurno: string;
  smtpUsuario: string;
  smtpPasswordConfigurada: boolean;
  jsonpeApiKeyConfigurada: boolean;
  cloudinaryCloudName: string;
  cloudinaryApiKeyConfigurada: boolean;
  cloudinaryApiSecretConfigurada: boolean;
  jwtExpiracion: number;
}

export interface SolicitudCodigoResponse {
  mensaje: string;
  correoEnmascarado: string;
  expiraEnMinutos: number;
}

/**
 * Datos generales de la empresa editables por el administrador.
 * Se guardan en parametros_sistema y se aplican a reportes y comprobantes.
 */
export interface ConfiguracionGeneral {
  razonSocial: string;
  ruc: string;
  direccionFiscal: string;
  moneda: string;
  igv: number;
  impresoraTicket: string;
  diasLimiteDevolucion: number;
}
