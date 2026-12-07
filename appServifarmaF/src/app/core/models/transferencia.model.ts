import { TipoUbicacion } from './ubicacion.model';

export type EstadoTransferencia = 'SOLICITADA' | 'COMPLETADA' | 'ANULADA';

export interface TransferenciaStock {
  id: number;
  codigo: string;
  loteId: number;
  loteNumero: string;
  productoNombre: string;
  ubicacionOrigenId: number;
  ubicacionOrigenCodigo: string;
  ubicacionOrigenNombre: string;
  ubicacionDestinoId: number;
  ubicacionDestinoCodigo: string;
  ubicacionDestinoNombre: string;
  cantidad: number;
  estado: EstadoTransferencia;
  motivo: string;
  motivoAnulacion?: string | null;
  usuarioSolicitaId: number;
  usuarioSolicitaNombre: string;
  fechaSolicitud: string;
  usuarioResuelveId?: number | null;
  usuarioResuelveNombre?: string | null;
  fechaResolucion?: string | null;
  version?: number;
  advertencia?: string | null;
}

export interface TransferenciaStockPagina {
  contenido: TransferenciaStock[];
  totalRegistros: number;
  pagina: number;
  tamano: number;
  totalPaginas: number;
}

export interface TransferenciaStockRequest {
  loteId: number;
  ubicacionOrigenId: number;
  ubicacionDestinoId: number;
  cantidad: number;
  motivo: string;
}

export interface AnularTransferenciaRequest {
  motivoAnulacion: string;
}

export interface TransferenciaUbicacionStock {
  loteId: number;
  ubicacionId: number;
  ubicacionCodigo: string;
  ubicacionNombre: string;
  ubicacionTipo: TipoUbicacion;
  activa: boolean;
  stockDisponible: number;
}

export interface TransferenciaPendientesContador {
  pendientes: number;
}

export interface FiltrosTransferencia {
  estado?: EstadoTransferencia | '';
  loteId?: number | null;
  ubicacionId?: number | null;
  usuarioSolicitaId?: number | null;
  desde?: string;
  hasta?: string;
  pagina: number;
  tamano: number;
}
