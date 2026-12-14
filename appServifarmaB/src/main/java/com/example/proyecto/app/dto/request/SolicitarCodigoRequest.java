package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Primer paso de la doble verificación: el administrador confirma su
 * contraseña actual antes de que se genere el código de 6 dígitos.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SolicitarCodigoRequest {

    @NotBlank(message = "La contraseña actual es obligatoria")
    private String contrasena;
}
