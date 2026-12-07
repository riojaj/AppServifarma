export type TipoUbicacion = 'ALMACEN' | 'VITRINA' | 'ESTANTE' | 'REFRIGERADO';

export interface Ubicacion {
  id?: number;
  codigo: string;
  nombre: string;
  tipo: TipoUbicacion;
  descripcion?: string | null;
  activa: boolean;
  esDefecto: boolean;
  fechaCreacion?: string;
  saldoTotal?: number;
}

export interface UbicacionRequest {
  codigo: string;
  nombre: string;
  tipo: TipoUbicacion;
  descripcion?: string | null;
  activa: boolean;
  esDefecto: boolean;
}

export interface UbicacionCantidad {
  ubicacionId: number;
  cantidad: number;
}

export interface LoteUbicacion {
  id: number;
  loteId: number;
  loteNumero: string;
  ubicacionId: number;
  ubicacionCodigo: string;
  ubicacionNombre: string;
  ubicacionTipo: TipoUbicacion;
  cantidad: number;
}

export interface PickingLinea {
  productoId: number;
  productoNombre: string;
  loteId: number;
  loteNumero: string;
  fechaVencimiento?: string | null;
  ubicacionId: number;
  ubicacionCodigo: string;
  ubicacionNombre: string;
  ubicacionTipo: TipoUbicacion;
  cantidad: number;
}

export interface PickingPlan {
  productoId: number;
  productoNombre: string;
  cantidadSolicitada: number;
  cantidadDisponible: number;
  suficiente: boolean;
  lineas: PickingLinea[];
}

export interface PickingRequest {
  productoId: number;
  cantidad: number;
}

export interface TrasladoUbicacion {
  id: number;
  loteId: number;
  loteNumero: string;
  productoNombre: string;
  origenId: number;
  origenCodigo: string;
  origenNombre: string;
  destinoId: number;
  destinoCodigo: string;
  destinoNombre: string;
  cantidad: number;
  usuarioId: number;
  usuarioNombre: string;
  fecha: string;
  motivo?: string | null;
}

export interface TrasladoUbicacionRequest {
  loteId: number;
  origenId: number;
  destinoId: number;
  cantidad: number;
  motivo?: string | null;
}

export interface RedistribucionRequest {
  loteId: number;
  distribucion: UbicacionCantidad[];
  motivo?: string | null;
}

export interface IntegridadUbicacion {
  loteId: number;
  loteNumero: string;
  productoNombre: string;
  stockTotal: number;
  sumaUbicaciones: number;
  diferencia: number;
}
