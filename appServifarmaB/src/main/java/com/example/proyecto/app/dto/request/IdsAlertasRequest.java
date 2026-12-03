package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class IdsAlertasRequest {

    @NotEmpty(message = "Debe indicar al menos una alerta")
    private List<Integer> ids;
}
