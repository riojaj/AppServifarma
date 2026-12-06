package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ProveedorComprobanteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Resuelve el proveedor de comprobantes activo según parametros_sistema (RF33).
 */
@Component
@RequiredArgsConstructor
public class ProveedorComprobanteFactory {

    private static final String CLAVE_PROVEEDOR = "comprobante_proveedor";

    private final List<ProveedorComprobanteService> proveedores;
    private final ParametroSistemaService parametroSistemaService;

    public ProveedorComprobanteService obtenerProveedor() {
        String configurado = parametroSistemaService.obtenerValorPorClave(CLAVE_PROVEEDOR);
        String nombre = configurado == null || configurado.isBlank() ? "SIMULADO" : configurado.trim();
        return proveedores.stream()
                .filter(p -> p.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElseThrow(() -> new ParametroInvalidoException(
                        "Proveedor de comprobantes no soportado: " + nombre));
    }
}
