package com.example.proyecto.app.dto.request;

import com.example.proyecto.app.entity.Producto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductoRequest {

    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(max = 200, message = "El nombre no puede exceder los 200 caracteres")
    private String nombre;

    @Size(max = 50, message = "El código de barras no puede exceder los 50 caracteres")
    private String codigoBarras;

    @Size(max = 150, message = "El principio activo no puede exceder los 150 caracteres")
    private String principioActivo;

    @Size(max = 255, message = "La ruta de la imagen no puede exceder los 255 caracteres")
    private String imagen;

    @Builder.Default
    private Boolean esGenerico = false;

    /** RF36: si es true, solo puede almacenarse en ubicaciones REFRIGERADO. */
    @Builder.Default
    private Boolean requiereCadenaFrio = false;

    // ✅ Agregado: precio de compra actual
    @NotNull(message = "El precio de compra actual es obligatorio")
    @Positive(message = "El precio de compra debe ser mayor a cero")
    private BigDecimal precioCompraActual;

    @NotNull(message = "El precio de venta actual es obligatorio")
    @Positive(message = "El precio de venta debe ser mayor a cero")
    private BigDecimal precioVentaActual;

    @NotNull(message = "El stock mínimo es obligatorio")
    @Positive(message = "El stock mínimo debe ser mayor a cero")
    @Builder.Default
    private Integer stockMinimo = 5;

    /**
     * Afectación del IGV del producto para el comprobante electrónico (RF33).
     * Si no se informa, se asume GRAVADO.
     */
    private Producto.AfectacionIgv afectacionIgv;

    // Relaciones
    private Integer categoriaId;
    private Integer fabricanteId;
    private Integer productoGenericoId;
}