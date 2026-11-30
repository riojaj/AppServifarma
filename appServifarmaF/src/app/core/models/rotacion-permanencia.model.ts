export interface ItemRotacion {
  productoId: number;
  productoNombre: string;
  codigoBarras?: string | null;
  loteId?: number | null;
  lote?: string | null;
  categoriaId?: number | null;
  categoriaNombre?: string | null;
  fechaIngreso?: string | null;
  diasAlmacenado: number;
  unidadesVendidas: number;
  unidadesPorDia: number;
  ultimaVenta?: string | null;
  diasSinVentas?: number | null;
  rotacion: 'Alta' | 'Media' | 'Baja';
}

export interface ResumenRotacion {
  totalProductos: number;
  totalLotes: number;
  productosAlta: number;
  productosMedia: number;
  productosBaja: number;
  lotesAlta: number;
  lotesMedia: number;
  lotesBaja: number;
  unidadesVendidasProductos: number;
  unidadesVendidasLotes: number;
}

export interface ReporteRotacionPermanencia {
  fechaInicio: string;
  fechaFin: string;
  fechaGeneracion: string;
  categoriaId?: number | null;
  diasSinVentasBaja: number;
  corteRotacionAltaUnidadesDia: number;
  corteRotacionMediaUnidadesDia: number;
  totalProductos: number;
  totalLotes: number;
  productos: ItemRotacion[];
  lotes: ItemRotacion[];
  pagina: number;
  tamanoPagina: number;
  totalPaginasProductos: number;
  totalPaginasLotes: number;
  resumen: ResumenRotacion;
}
