package com.example.proyecto.app.dto.request;

import com.example.proyecto.app.entity.Cliente;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos de cliente enviados por el POS para el comprobante electrónico (RF33).
 * Permiten emitir una boleta o factura sin un cliente registrado previamente.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatosClienteComprobanteRequest {

    private Cliente.DocumentoTipo tipoDocumento;

    private String numeroDocumento;

    private String nombre;

    private String direccion;
}
