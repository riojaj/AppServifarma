package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Vista de las configuraciones dinámicas editables.
 *
 * <p>Los secretos (contraseña SMTP, API keys y API secret) nunca se devuelven
 * en claro: solo se informa si están configurados.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfiguracionesResponse {

    private String tiempoInactividadMinutos;
    private String horasCierreTurno;

    private String smtpUsuario;
    private boolean smtpPasswordConfigurada;

    private boolean jsonpeApiKeyConfigurada;

    private String cloudinaryCloudName;
    private boolean cloudinaryApiKeyConfigurada;
    private boolean cloudinaryApiSecretConfigurada;

    private Long jwtExpiracion;
}
