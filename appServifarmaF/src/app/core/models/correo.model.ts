export type CorreoEstado =
  | 'PENDIENTE'
  | 'ENVIANDO'
  | 'ENVIADO'
  | 'EN_ESPERA_CONEXION'
  | 'FALLIDO'
  | 'CANCELADO';

export type CorreoTipo = 'RESUMEN_ALERTAS' | 'CIERRE_CAJA' | 'ORDEN_COMPRA' | 'PRUEBA';

export type ResultadoIntento =
  | 'EXITOSO'
  | 'FALLIDO'
  | 'ERROR_CONEXION'
  | 'ERROR_AUTENTICACION'
  | 'ERROR_VALIDACION';

export interface CorreoConfiguracion {
  activo: boolean;
  host: string;
  puerto: number;
  usuario: string;
  passwordConfigurada: boolean;
  seguridad: string;
  remitente: string;
  nombreRemitente: string;
  reintentos: number;
  intervaloReintentoMin: number;
  timeoutSegundos: number;
  retencionDias: number;
}

export interface CorreoConfiguracionRequest {
  activo: boolean;
  host: string;
  puerto: number;
  usuario: string;
  password?: string;
  seguridad: string;
  remitente: string;
  nombreRemitente: string;
  reintentos: number;
  intervaloReintentoMin: number;
  timeoutSegundos: number;
  retencionDias: number;
}

export interface CorreoPruebaResponse {
  enviado: boolean;
  mensaje: string;
  destinatario: string;
  fecha: string;
}

export interface CorreoCola {
  id: number;
  tipo: CorreoTipo;
  destinatario: string;
  asunto: string;
  estado: CorreoEstado;
  intentos: number;
  proximoIntento: string | null;
  ultimoError: string | null;
  claveIdempotencia: string;
  referencia: string | null;
  adjuntoNombre: string | null;
  usuarioId: number | null;
  usuarioNombre: string | null;
  fechaCreacion: string;
  fechaEnvio: string | null;
  fechaUltimoIntento: string | null;
}

export interface CorreoPagina {
  contenido: CorreoCola[];
  totalRegistros: number;
  pagina: number;
  tamano: number;
  totalPaginas: number;
}

export interface CorreoIntento {
  id: number;
  fechaIntento: string;
  resultado: ResultadoIntento;
  causa: string | null;
}

export interface CorreoDetalle {
  correo: CorreoCola;
  cuerpoHtml: string;
  cuerpoTexto: string;
  tieneAdjunto: boolean;
  intentos: CorreoIntento[];
}

export interface CorreoResumen {
  pendiente: number;
  enviando: number;
  enviado: number;
  enEsperaConexion: number;
  fallido: number;
  cancelado: number;
  total: number;
}

export interface CorreoFiltros {
  estado: CorreoEstado | '';
  tipo: CorreoTipo | '';
  desde: string;
  hasta: string;
  destinatario: string;
}

export interface MensajeResponse {
  mensaje: string;
}
