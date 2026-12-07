import { PickingLinea } from './ubicacion.model';

export interface Venta {
  id?: number;
  fecha: string;
  usuarioId: number;
  clienteId?: number;
  total: number;
  medioPago: 'efectivo' | 'tarjeta' | 'transferencia' | 'yape';
  codigoAutorizacion?: string;
  cajaId: number;
  estado: 'completada' | 'anulada';
  usuarioNombre?: string;
  clienteNombre?: string;
  detalles?: DetalleVenta[];
  planUbicaciones?: PickingLinea[];
  createdAt?: string;
}

export interface DetalleVenta {
  id?: number;
  ventaId: number;
  loteId: number;        // <--- Usar este para identificar
  cantidad: number;
  precioUnitarioVenta: number;
  precioCompraUnitario: number;
  subtotal: number;
  productoNombre?: string;
  loteNumero?: string;
  createdAt?: string;
}
export type MedioPago = 'efectivo' | 'tarjeta' | 'transferencia' | 'yape';
export type EstadoCobro = 'PENDIENTE' | 'CONFIRMADO' | 'RECHAZADO' | 'EXPIRADO';

export interface CobroPago {
  id: number;
  ventaId?: number;
  carritoId?: string;
  medioPago: MedioPago;
  monto: number;
  estado: EstadoCobro;
  esSimulado: boolean;
  etiqueta: string;
  codigoOperacion?: string;
  qrPayload?: string;
  codigoAutorizacion?: string;
  marcaTarjeta?: string;
  ultimos4?: string;
  fechaCreacion?: string;
  fechaExpiracion?: string;
  fechaConfirmacion?: string;
  mensaje?: string;
}

export interface IniciarCobroRequest {
  medioPago: MedioPago;
  monto: number;
  ventaId?: number;
  carritoId?: string;
}

export interface PagoVentaRequest {
  medioPago: MedioPago;
  monto: number;
  codigoAutorizacion?: string;
  cobroId?: number;
  referencia?: string;
}

export interface VentaRequest {
  usuarioId: number;
  clienteId?: number;
  medioPago: MedioPago;
  codigoAutorizacion?: string;
  pagos?: PagoVentaRequest[];
  detalles: DetalleVentaRequest[];
  cajaId: number;
}

export interface DetalleVentaRequest {
  productoId: number;
  cantidad: number;
}