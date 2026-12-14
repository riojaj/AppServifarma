package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Segundo paso de la doble verificación: el administrador envía el código
 * recibido por correo junto con los valores a guardar.
 *
 * <p>Las claves de {@code valores} deben pertenecer a la lista blanca del
 * backend; en caso contrario se rechaza toda la operación.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GuardarConfiguracionRequest {

    @NotBlank(message = "El código de verificación es obligatorio")
    private String codigo;

    @NotEmpty(message = "No se enviaron configuraciones para guardar")
    private Map<String, String> valores;
}
