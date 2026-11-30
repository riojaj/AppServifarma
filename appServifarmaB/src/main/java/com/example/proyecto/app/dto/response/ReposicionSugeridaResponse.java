package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.SugerenciaReposicion.EstadoSugerencia;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ReposicionSugeridaResponse {
    private Integer id;
    private Integer productoId;
    private String nombreProducto;
    private Integer stockActual;
    private Integer stockMinimo;
    private Long ventas90Dias;
    private Double promedioDiario;
    private Integer cantidadSugerida;
    private Integer cantidadEditada;
    private EstadoSugerencia estado;
    private LocalDate fecha;
    private LocalDateTime fechaEdicion;
    private LocalDateTime fechaAprobacion;
    private String usuarioEdicion;
    private String usuarioAprobacion;

    /** Proveedor calculado por el sistema (null si el producto nunca se compró). */
    private Integer proveedorSugeridoId;
    private String proveedorSugerido;

    /** Proveedor elegido por el administrador; se usa al convertir. */
    private Integer proveedorId;
    private String proveedorNombre;
    private BigDecimal precioEstimado;

    /** Proveedores entre los que el administrador puede elegir, con su precio estimado. */
    private List<ProveedorOpcion> opciones;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProveedorOpcion {
        private Integer id;
        private String razonSocial;
        private BigDecimal precio;
        private boolean conHistorial;
    }
}
