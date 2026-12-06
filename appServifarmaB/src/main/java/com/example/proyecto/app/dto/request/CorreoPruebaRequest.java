package com.example.proyecto.app.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Solicitud de correo de prueba (RF40). Si no se indica destinatario se usa
 * el correo del administrador autenticado o el remitente configurado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoPruebaRequest {

    private String destinatario;
}
