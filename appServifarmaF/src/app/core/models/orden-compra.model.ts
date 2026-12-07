export type EstadoOrden = 'borrador' | 'enviada' | 'recibida' | 'anulada';
export type CanalEnvio = 'EMAIL' | 'WHATSAPP';
export type EstadoRecepcion = 'pendiente' | 'parcial' | 'recibida';

export interface OrdenCompraDetalle {
  id: number;
  productoId: number;
  productoNombre: string;
  cantidad: number;
  precio: number;
  subtotal: number;
  lote?: string | null;
  fechaVencimiento?: string | null;
  precioVenta?: number | null;
  cantidadRecibida?: number;
  pendiente?: number;
}

export interface OrdenCompra {
  id: number;
  numero: string;
  proveedorId: number;
  proveedorNombre: string;
  proveedorEmail?: string;
  proveedorTelefono?: string;
  usuarioId: number;
  fechaCreacion: string;
  estado: EstadoOrden;
  numeroFactura?: string | null;
  estadoRecepcion?: EstadoRecepcion;
  total: number;
  fechaEnvio?: string;
  canalEnvio?: string;
  notas?: string | null;
  detalles: OrdenCompraDetalle[];
}

export interface ActualizarOrdenRequest {
  notas: string | null;
  lineas: { detalleId: number; cantidad: number; precio: number }[];
}

export interface EnvioOrdenResponse {
  canal: CanalEnvio;
  whatsappUrl?: string;
  mensaje: string;
}

export interface RegistroCompraLineaRequest {
  productoId: number;
  lote: string;
  fechaVencimiento: string;
  cantidad: number;
  costoUnitario: number;
  precioVenta?: number | null;
}

export interface RegistroCompraRequest {
  proveedorId: number;
  numeroFactura?: string | null;
  notas?: string | null;
  lineas: RegistroCompraLineaRequest[];
}

export interface RecepcionLineaRequest {
  detalleId: number;
  cantidadRecibida: number;
  lote?: string | null;
  fechaVencimiento?: string | null;
  precioVenta?: number | null;
  ubicacionId?: number | null;
  distribucion?: { ubicacionId: number; cantidad: number }[];
}

export interface RecepcionRequest {
  lineas: RecepcionLineaRequest[];
}

export interface UmbralVencimientoResponse {
  mesesMinimos: number;
  mensaje: string;
}
