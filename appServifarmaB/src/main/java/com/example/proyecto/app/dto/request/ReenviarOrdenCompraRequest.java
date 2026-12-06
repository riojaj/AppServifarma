package com.example.proyecto.app.dto.request;

import lombok.Data;

@Data
public class ReenviarOrdenCompraRequest {
    /** EMAIL o WHATSAPP */
    private String canal;
    /** Confirmación explícita del usuario para volver a enviar la orden. */
    private Boolean confirmado;
}
