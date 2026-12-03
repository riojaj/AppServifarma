export interface Alerta {
  tipo: 'stock_bajo' | 'proximo_vencer' | 'vencido';
  mensaje: string;
  productoId: number;
  productoNombre: string;
  loteId?: number;
  cantidad?: number;
  fechaVencimiento?: string;
  diasRestantes?: number;
  categoriaNombre?: string;
}

export type TipoAlerta =
  | 'STOCK_BAJO'
  | 'PROXIMO_VENCIMIENTO'
  | 'LOTE_VENCIDO'
  | 'SUGERENCIA_REPOSICION'
  | 'CAJA_ABIERTA_MAS_DE_24H';

export type SeveridadAlerta = 'BAJA' | 'MEDIA' | 'ALTA' | 'CRITICA';

export type EstadoAlerta = 'nueva' | 'leida' | 'resuelta';

export interface AlertaSistema {
  id: number;
  tipo: TipoAlerta;
  severidad: SeveridadAlerta;
  estado: EstadoAlerta;
  titulo: string;
  mensaje: string | null;
  referencia: number | null;
  umbral: number | null;
  fechaCreacion: string;
  fechaLectura: string | null;
  fechaResolucion: string | null;
  resueltoPor: string | null;
}

export interface AlertasPagina {
  contenido: AlertaSistema[];
  totalRegistros: number;
  pagina: number;
  tamano: number;
  totalPaginas: number;
}

export interface AlertasResumen {
  nuevaPorSeveridad: Partial<Record<SeveridadAlerta, number>>;
  totalNuevas: number;
  ultimas: AlertaSistema[];
}

export interface FiltrosAlerta {
  severidad: SeveridadAlerta | '';
  estado: EstadoAlerta | '';
  tipo: TipoAlerta | '';
  busqueda: string;
  pagina: number;
  tamano: number;
}

export interface OpcionAlerta<T> {
  valor: T;
  etiqueta: string;
  icono: string;
}
