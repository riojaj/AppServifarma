package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.EditarSugerenciaRequest;
import com.example.proyecto.app.dto.response.ConversionReposicionResponse;
import com.example.proyecto.app.dto.response.GeneracionReposicionResponse;
import com.example.proyecto.app.dto.response.ReposicionPaginaResponse;
import com.example.proyecto.app.dto.response.ReposicionResumenResponse;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.Proveedor;

import java.math.BigDecimal;
import java.util.List;

public interface ReposicionService {

    GeneracionReposicionResponse generarAhora();

    void ejecutarGeneracionDiaria();

    void ejecutarGeneracionAlArrancar();

    ReposicionPaginaResponse listar(String estado, Integer proveedorId, String busqueda,
                                    int pagina, int tamano);

    void editar(Integer id, EditarSugerenciaRequest request);

    void aprobar(List<Integer> ids);

    void descartar(List<Integer> ids);

    ConversionReposicionResponse convertir(List<Integer> ids);

    ConversionReposicionResponse aprobarYGenerar(List<Integer> ids);

    ReposicionResumenResponse obtenerResumen();

    BigDecimal precioEstimado(Producto producto, Proveedor proveedor);
}

