package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.ActualizarOrdenCompraRequest;
import com.example.proyecto.app.dto.request.ItemReposicionRequest;
import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.response.EnvioOrdenResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.dto.response.UmbralVencimientoResponse;

import java.util.List;

public interface OrdenCompraService {
    List<OrdenCompraResponse> crearDesdeReposicion(List<ItemReposicionRequest> items);
    List<OrdenCompraResponse> listar(String estado);
    OrdenCompraResponse obtener(Integer id);
    OrdenCompraResponse actualizar(Integer id, ActualizarOrdenCompraRequest request);
    byte[] generarPdf(Integer id);
    EnvioOrdenResponse enviar(Integer id, String canal);
    EnvioOrdenResponse reenviar(Integer id, String canal, boolean confirmar);
    OrdenCompraResponse anular(Integer id);

    // ===================== RF31: compras y recepción de lotes =====================

    /**
     * Registra una compra a proveedor con número de factura/guía y sus líneas
     * (producto, código de lote, vencimiento, cantidad y costo unitario).
     * Lanza DuplicadoException si la factura ya existe para ese proveedor.
     */
    OrdenCompraResponse crearCompra(RegistroCompraRequest request);

    /**
     * Confirma la recepción de mercadería de una compra. Admite recepciones
     * parciales: cada línea recibe como máximo sus unidades pendientes.
     * En una sola transacción: stock de lote + historial de costos +
     * movimiento de stock tipo 'compra' + auditoría.
     */
    OrdenCompraResponse recepcionar(Integer id, RecepcionRequest request);

    /** Umbral de meses de vigencia leído de parametros_sistema (RF31). */
    UmbralVencimientoResponse obtenerUmbralVencimiento();

    /**
     * Siguiente número de factura automático (F001-########), solo para vista
     * previa en el formulario: la asignación definitiva ocurre en crearCompra.
     */
    String siguienteNumeroFactura();

    /**
     * Siguiente código de lote automático (estándar LOTE-año-secuencia), solo
     * para vista previa en el formulario: el campo no es editable.
     */
    String siguienteCodigoLote();
}
