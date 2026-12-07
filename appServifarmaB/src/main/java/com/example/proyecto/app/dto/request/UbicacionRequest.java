package com.example.proyecto.app.dto.request;

import com.example.proyecto.app.entity.Ubicacion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UbicacionRequest {

    @NotBlank(message = "El código de la ubicación es obligatorio")
    @Size(max = 20, message = "El código no puede exceder los 20 caracteres")
    private String codigo;

    @NotBlank(message = "El nombre de la ubicación es obligatorio")
    @Size(max = 100, message = "El nombre no puede exceder los 100 caracteres")
    private String nombre;

    @NotNull(message = "El tipo de ubicación es obligatorio")
    private Ubicacion.TipoUbicacion tipo;

    @Size(max = 255, message = "La descripción no puede exceder los 255 caracteres")
    private String descripcion;

    @Builder.Default
    private Boolean activa = true;

    @Builder.Default
    private Boolean esDefecto = false;
}
