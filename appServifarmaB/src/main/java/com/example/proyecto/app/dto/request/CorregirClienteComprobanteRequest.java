package com.example.proyecto.app.dto.request;

import com.example.proyecto.app.entity.Cliente;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorregirClienteComprobanteRequest {

    private Cliente.DocumentoTipo tipoDocumento;
    private String numeroDocumento;
    private String nombre;
    private String direccion;
    private String motivo;
}
