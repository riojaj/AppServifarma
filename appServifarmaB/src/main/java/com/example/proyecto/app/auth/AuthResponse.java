package com.example.proyecto.app.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

	private Integer id;
    private String token;
    private String refreshToken;
    private String usuario;
    private String nombreCompleto;
    private String rol;
    private Integer tiempoInactividadMinutos;
}
