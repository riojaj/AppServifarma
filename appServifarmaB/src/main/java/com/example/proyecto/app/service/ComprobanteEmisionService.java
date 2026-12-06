package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.CorregirClienteComprobanteRequest;
import com.example.proyecto.app.dto.request.DatosClienteComprobanteRequest;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.DetalleDevolucion;
import com.example.proyecto.app.entity.DetalleVenta;
import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.NotaCredito;
import com.example.proyecto.app.entity.Venta;

import java.util.List;

/**
 * Emisión del comprobante electrónico de una venta (RF33).
 */
public interface ComprobanteEmisionService {

    /**
     * Emite el comprobante dentro de la misma transacción de la venta.
     * Si falla, la venta completa se revierte.
     */
    ComprobanteResponse emitir(Venta venta,
                               List<DetalleVenta> detalles,
                               ComprobanteElectronico.TipoComprobante tipo,
                               DatosClienteComprobanteRequest datosCliente);

    /**
     * Emite la nota de crédito electrónica (tipo 07) de una devolución RF32.
     * Se ejecuta dentro de la misma transacción de la devolución. Si el
     * comprobante original aún está pendiente, la nota queda SIN_ENVIAR hasta
     * que aquel sea aceptado. Devuelve null si la venta no tiene comprobante
     * electrónico (ventas anteriores a RF33).
     */
    ComprobanteResponse emitirNotaCredito(Devolucion devolucion,
                                          List<DetalleDevolucion> detalles,
                                          NotaCredito notaCredito);

    /**
     * Corrige únicamente el snapshot del cliente de un comprobante rechazado por
     * datos del cliente. Mantiene número/serie/correlativo y regenera XML/PDF.
     */
    ComprobanteResponse corregirCliente(Long comprobanteId,
                                        CorregirClienteComprobanteRequest request);
}
