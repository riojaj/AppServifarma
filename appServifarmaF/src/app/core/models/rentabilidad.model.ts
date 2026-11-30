export interface RentabilidadCategoria {
  categoriaNombre: string;
  ingresos: number;
  costos: number;
  margen: number;
}

export interface RentabilidadSerie {
  periodo: string;
  ingresos: number;
  costos: number;
}

export interface ProductoMargen {
  productoId: number;
  productoNombre: string;
  categoriaNombre: string | null;
  ingresos: number;
  costos: number;
  margen: number;
  unidadesVendidas: number;
}

export interface ReporteRentabilidad {
  fechaInicio: string;
  fechaFin: string;
  ingresosTotales: number;
  costoVentas: number;
  mermas: number;
  margenBruto: number;
  margenNeto: number;
  categorias: RentabilidadCategoria[];
  variacionIngresos?: number | null;
  variacionCostos?: number | null;
  variacionMermas?: number | null;
  variacionMargenBruto?: number | null;
  variacionMargenNeto?: number | null;
  granularidadSerie?: 'dia' | 'mes';
  serieTemporal?: RentabilidadSerie[];
  productosMayorMargen?: ProductoMargen[];
  productosMenorMargen?: ProductoMargen[];
}
