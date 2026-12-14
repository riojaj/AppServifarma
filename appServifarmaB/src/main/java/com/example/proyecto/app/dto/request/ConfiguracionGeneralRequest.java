package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos generales de la empresa editables por el administrador.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfiguracionGeneralRequest {

    @NotBlank(message = "La razón social es obligatoria")
    @Size(max = 100, message = "La razón social no puede exceder 100 caracteres")
    private String razonSocial;

    @NotBlank(message = "El RUC es obligatorio")
    @Pattern(regexp = "^\\d{11}$", message = "El RUC debe tener exactamente 11 dígitos")
    private String ruc;

    @NotBlank(message = "La dirección fiscal es obligatoria")
    @Size(max = 200, message = "La dirección fiscal no puede exceder 200 caracteres")
    private String direccionFiscal;

    @NotBlank(message = "La moneda es obligatoria")
    @Size(max = 10, message = "La moneda no puede exceder 10 caracteres")
    private String moneda;

    @NotNull(message = "El porcentaje de IGV es obligatorio")
    @Min(value = 0, message = "El IGV no puede ser negativo")
    @Max(value = 100, message = "El IGV no puede superar 100")
    private Integer igv;

    @NotBlank(message = "La impresora de tickets es obligatoria")
    @Size(max = 100, message = "La impresora no puede exceder 100 caracteres")
    private String impresoraTicket;

    @NotNull(message = "Los días límite de devolución son obligatorios")
    @Min(value = 1, message = "Los días límite de devolución deben ser al menos 1")
    @Max(value = 365, message = "Los días límite de devolución no pueden superar 365")
    private Integer diasLimiteDevolucion;
}
