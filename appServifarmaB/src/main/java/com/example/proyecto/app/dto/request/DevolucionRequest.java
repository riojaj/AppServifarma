package com.example.proyecto.app.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevolucionRequest {

    @NotNull(message = "La venta es obligatoria")
    private Integer ventaId;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 255, message = "El motivo no puede exceder los 255 caracteres")
    private String motivo;

    /**
     * Usuario autorizador cuando el usuario autenticado no es administrador.
     * Si el autenticado es admin, puede omitirse.
     */
    private String usuarioAutorizador;

    /**
     * Contraseña del administrador autorizador. Si el autenticado es admin, es
     * su propia contraseña. Nunca se persiste ni se registra en logs.
     */
    @NotBlank(message = "La contraseña de autorización es obligatoria")
    private String contrasenaAutorizador;

    @NotEmpty(message = "Debe indicar al menos un producto a devolver")
    @Valid
    private List<DevolucionItemRequest> items;
}
