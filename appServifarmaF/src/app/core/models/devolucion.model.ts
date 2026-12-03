export type MedioPagoDevolucion = 'efectivo' | 'tarjeta' | 'transferencia' | 'yape';
export type EstadoProductoDevolucion = 'APTO' | 'DANADO' | 'VENCIDO';

export interface ItemDevolucionDisponible {
  detalleVentaId: number;
  productoId: number;
  productoNombre: string;
  loteId: number;
  lote: string;
  fechaVencimiento: string;
  loteVencido: boolean;
  cantidadVendida: number;
  cantidadDevuelta: number;
  cantidadDevolvible: number;
  precioUnitarioVenta: number;
  montoDevolvible: number;
}

export interface VentaDevolucionDisponible {
  ventaId: number;
  fechaVenta: string;
  totalVenta: number;
  estadoVenta: string;
  anulada: boolean;
  diasLimite: number;
  diasRestantes: number;
  montoDevuelto: number;
  items: ItemDevolucionDisponible[];
}

export interface DevolucionPago {
  id: number;
  medioPago: MedioPagoDevolucion;
  monto: number;
  esSimulado: boolean;
}

export interface NotaCreditoDevolucion {
  id: number;
  numero: string;
  monto: number;
  fecha: string;
  estado: string;
  pendienteEmisionElectronica: boolean;
}

export interface DetalleDevolucion {
  id: number;
  detalleVentaId: number;
  productoId: number;
  productoNombre: string;
  loteId: number;
  lote: string;
  cantidad: number;
  estadoProducto: string;
  montoDevuelto: number;
  destino: string;
}

export interface Devolucion {
  id: number;
  ventaId: number;
  fecha: string;
  tipo: string;
  motivo: string;
  montoDevuelto: number;
  usuarioSolicitanteId: number;
  usuarioSolicitanteNombre: string;
  usuarioAutorizadorId?: number | null;
  usuarioAutorizadorNombre?: string | null;
  fechaAutorizacion?: string | null;
  estado: string;
  observacion?: string | null;
  notaCredito?: NotaCreditoDevolucion | null;
  detalles: DetalleDevolucion[];
  pagos: DevolucionPago[];
}

export interface DevolucionPagina {
  contenido: Devolucion[];
  totalRegistros: number;
  pagina: number;
  tamano: number;
  totalPaginas: number;
}

export interface DevolucionItemRequest {
  detalleVentaId: number;
  cantidad: number;
  estadoProducto: EstadoProductoDevolucion;
}

export interface DevolucionRequest {
  ventaId: number;
  motivo: string;
  usuarioAutorizador?: string | null;
  contrasenaAutorizador: string;
  items: DevolucionItemRequest[];
}

export interface DevolucionFiltros {
  inicio?: string;
  fin?: string;
  estado?: string;
  productoId?: number | null;
  usuarioId?: number | null;
  pagina?: number;
  tamano?: number;
}
