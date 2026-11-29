// ============================================================
// MODELOS PARA EL MÓDULO DE AUDITORÍA (RF34)
// ============================================================

/** Resumen de actividad (respuesta del backend) */
export interface ResumenActividad {
  fechaInicio: string;
  fechaFin: string;
  totalVentas: number;
  totalTransacciones: number;
  totalAnuladas: number;
  totalMovimientosStock: number;
  movimientosPorTipo: {
    [key: string]: number; // ej: { "compra": 5, "venta": 10, ... }
  };
  totalCajasCerradas: number;
}

// ============================================================
// RF34: BITÁCORA DE AUDITORÍA INMUTABLE
// ============================================================

/** Acciones críticas auditables (coinciden con el enum del backend) */
export type AccionAuditoria =
  | 'LOGIN_EXITOSO'
  | 'LOGIN_FALLIDO'
  | 'LOGOUT'
  | 'VENTA_REGISTRADA'
  | 'VENTA_ANULADA'
  | 'DEVOLUCION'
  | 'ELIMINACION_MASIVA'
  | 'AJUSTE_STOCK'
  | 'MERMA_STOCK'
  | 'CAMBIO_PRECIO'
  | 'APERTURA_CAJA'
  | 'CIERRE_CAJA'
  | 'USUARIO_CREADO'
  | 'USUARIO_ACTUALIZADO'
  | 'USUARIO_ELIMINADO'
  | 'CAMBIO_ROL'
  | 'CAMBIO_ESTADO_USUARIO'
  | 'CAMBIO_CONTRASENA'
  | 'PROVEEDOR_CREADO'
  | 'PROVEEDOR_ACTUALIZADO'
  | 'PROVEEDOR_ELIMINADO'
  | 'CATEGORIA_CREADA'
  | 'CATEGORIA_ACTUALIZADA'
  | 'CATEGORIA_ELIMINADA'
  | 'FABRICANTE_CREADO'
  | 'FABRICANTE_ACTUALIZADO'
  | 'FABRICANTE_ELIMINADO'
  | 'PRODUCTO_CREADO'
  | 'PRODUCTO_ACTUALIZADO'
  | 'PRODUCTO_ELIMINADO'
  | 'LOTE_CREADO'
  | 'LOTE_ACTUALIZADO'
  | 'LOTE_ELIMINADO'
  | 'LOTE_DETERIORADO'
  | 'LOTE_VENCIDO';

/** Registro inmutable de la bitácora de auditoría */
export interface RegistroAuditoria {
  id: number;
  usuarioId: number | null;
  usuarioNombre: string | null;
  fechaHora: string;
  ip: string | null;
  dispositivo: string | null;
  modulo: string | null;
  accion: AccionAuditoria;
  descripcion: string | null;
  valorAnterior: string | null;
  valorNuevo: string | null;
  referencia: string | null;
}

/** Página de resultados de la bitácora */
export interface PaginaAuditoria {
  contenido: RegistroAuditoria[];
  totalRegistros: number;
  pagina: number;
  tamano: number;
  totalPaginas: number;
  aniosRetencion: number;
}

/** Filtros de consulta de la bitácora */
export interface FiltroAuditoria {
  usuarioId?: number | null;
  accion?: AccionAuditoria | null;
  inicio?: string | null;
  fin?: string | null;
  pagina?: number;
  tamano?: number;
}
