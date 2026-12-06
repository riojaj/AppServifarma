package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.CorregirClienteComprobanteRequest;
import com.example.proyecto.app.dto.request.DatosClienteComprobanteRequest;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ResultadoFirmaXml;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Cliente;
import com.example.proyecto.app.entity.ComprobanteArchivo;
import com.example.proyecto.app.entity.ComprobanteDetalle;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.DetalleDevolucion;
import com.example.proyecto.app.entity.DetalleVenta;
import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.NotaCredito;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.SerieComprobante;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.ComprobanteMapper;
import com.example.proyecto.app.repository.ComprobanteArchivoRepository;
import com.example.proyecto.app.repository.ComprobanteDetalleRepository;
import com.example.proyecto.app.repository.ComprobanteElectronicoRepository;
import com.example.proyecto.app.repository.NotaCreditoRepository;
import com.example.proyecto.app.repository.SerieComprobanteRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ComprobanteEmisionService;
import com.example.proyecto.app.service.FirmadorXml;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.VentaPagoService;
import com.example.proyecto.app.util.ComprobantePdfGenerator;
import com.example.proyecto.app.util.ComprobanteXmlBuilder;
import com.example.proyecto.app.util.DocumentoValidator;
import com.example.proyecto.app.util.FormatoComprobantePdf;
import com.example.proyecto.app.util.HashUtils;
import com.example.proyecto.app.util.NumeroALetras;
import com.itextpdf.text.DocumentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación de la emisión electrónica (RF33, parte 1).
 *
 * <p>No se comunica con SUNAT/OSE/PSE: el comprobante se genera, se guarda con
 * estado PENDIENTE y queda en cola para que el envío se realice fuera del hilo
 * de la petición (parte 2).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ComprobanteEmisionServiceImpl implements ComprobanteEmisionService {

    private static final String PROVEEDOR_DEFECTO = "SIMULADO";
    private static final BigDecimal IGV_DEFECTO = new BigDecimal("18");
    private static final BigDecimal UMBRAL_DEFECTO = new BigDecimal("700.00");
    private static final String RUC_DEFECTO = "10474101156";
    private static final String RAZON_SOCIAL_DEFECTO = "ServiFarma";
    private static final String DIRECCION_DEFECTO = "Av. sinchi roca, Abancay - Apurimac";
    private static final String SERIE_BOLETA_DEFECTO = "B001";
    private static final String SERIE_FACTURA_DEFECTO = "F001";
    private static final String SERIE_NC_BOLETA_DEFECTO = "BC01";
    private static final String SERIE_NC_FACTURA_DEFECTO = "FC01";
    private static final String TIPO_VARIOS = "VARIOS";
    private static final String DOC_VARIOS = "00000000";

    private final ComprobanteElectronicoRepository comprobanteRepository;
    private final ComprobanteArchivoRepository archivoRepository;
    private final ComprobanteDetalleRepository comprobanteDetalleRepository;
    private final NotaCreditoRepository notaCreditoRepository;
    private final SerieComprobanteRepository serieRepository;
    private final VentaPagoService ventaPagoService;
    private final ParametroSistemaService parametroSistemaService;
    private final FirmadorXml firmadorXml;
    private final ComprobanteMapper comprobanteMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public ComprobanteResponse emitir(Venta venta,
                                      List<DetalleVenta> detalles,
                                      ComprobanteElectronico.TipoComprobante tipo,
                                      DatosClienteComprobanteRequest datosCliente) {
        if (venta == null || venta.getId() == null) {
            throw new ParametroInvalidoException("La venta debe estar registrada para emitir el comprobante.");
        }
        if (tipo != ComprobanteElectronico.TipoComprobante.BOLETA
                && tipo != ComprobanteElectronico.TipoComprobante.FACTURA) {
            throw new ParametroInvalidoException(
                    "En esta etapa solo se emiten boletas y facturas electrónicas.");
        }
        if (detalles == null || detalles.isEmpty()) {
            throw new ParametroInvalidoException("La venta no tiene líneas para el comprobante.");
        }

        if (comprobanteRepository.existsByVentaIdAndTipoIn(venta.getId(),
                List.of(ComprobanteElectronico.TipoComprobante.BOLETA,
                        ComprobanteElectronico.TipoComprobante.FACTURA))) {
            throw new DuplicadoException(
                    "La venta " + venta.getId() + " ya tiene un comprobante electrónico emitido.");
        }

        BigDecimal tasa = obtenerTasaIgv();
        BigDecimal umbral = obtenerUmbral();
        ClienteComprobante cliente = resolverCliente(venta, tipo, datosCliente, umbral);

        String proveedor = parametroTexto("comprobante_proveedor", PROVEEDOR_DEFECTO);
        String emisorRuc = parametroTexto("comprobante_emisor_ruc", RUC_DEFECTO);
        if (!DocumentoValidator.esRucValido(emisorRuc)) {
            throw new ParametroInvalidoException(
                    "El RUC del emisor configurado no es válido: " + emisorRuc);
        }

        String serie = resolverSerie(tipo);

        List<ComprobanteDetalle> lineas = construirLineas(detalles, tasa);
        ajustarUltimaLinea(lineas, venta.getTotal(), tasa);
        ComprobanteElectronico comprobante = ComprobanteElectronico.builder()
                .venta(venta)
                .tipo(tipo)
                .serie(serie)
                .correlativo(0L)
                .numeroCompleto(serie + "-00000000")
                .fechaEmision(LocalDateTime.now())
                .moneda("PEN")
                .emisorRuc(emisorRuc)
                .emisorRazonSocial(parametroTexto("comprobante_emisor_razon_social", RAZON_SOCIAL_DEFECTO))
                .emisorDireccion(parametroTexto("comprobante_emisor_direccion", DIRECCION_DEFECTO))
                .emisorUbigeo(parametroTexto("comprobante_ubigeo", ""))
                .clienteTipoDocumento(cliente.tipoDocumento())
                .clienteNumeroDocumento(cliente.numeroDocumento())
                .clienteNombre(cliente.nombre())
                .clienteDireccion(cliente.direccion())
                .proveedor(proveedor)
                .usuarioEmisor(venta.getUsuario() != null
                        ? truncar(venta.getUsuario().getNombreCompleto(), 100) : null)
                .esElectronico(true)
                .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                .estadoEnvio(ComprobanteElectronico.EstadoEnvio.EN_COLA)
                .intentos(0)
                .proximoIntento(LocalDateTime.now())
                .fechaCreacion(LocalDateTime.now())
                .build();

        aplicarMontos(comprobante, lineas);
        aplicarPagos(comprobante, venta);

        // Reserva atómica del correlativo dentro de la misma transacción.
        SerieComprobante serieEntidad = reservarCorrelativo(tipo, serie);
        comprobante.setCorrelativo(serieEntidad.getUltimoCorrelativo());
        comprobante.setNumeroCompleto(String.format("%s-%08d", serie, serieEntidad.getUltimoCorrelativo()));

        for (ComprobanteDetalle linea : lineas) {
            linea.setComprobante(comprobante);
            comprobante.getDetalles().add(linea);
        }

        ComprobanteElectronico guardado = comprobanteRepository.save(comprobante);
        generarYGuardarArchivos(guardado, lineas, false);

        log.info("Comprobante {} {} emitido para la venta {}. Estado de envío: {}",
                guardado.getTipo(), guardado.getNumeroCompleto(), venta.getId(), guardado.getEstadoEnvio());

        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_EMITIDO, "COMPROBANTES",
                    "Comprobante " + guardado.getNumeroCompleto() + " emitido para la venta "
                            + venta.getId() + " (proveedor " + guardado.getProveedor() + ")",
                    null,
                    "estado=" + guardado.getEstado() + ", estadoEnvio=" + guardado.getEstadoEnvio()
                            + ", total=" + guardado.getTotal(),
                    "COMPROBANTE:" + guardado.getId());
        } catch (RuntimeException e) {
            log.error("No se pudo auditar la emisión del comprobante {}: {}",
                    guardado.getNumeroCompleto(), e.getMessage());
        }

        return comprobanteMapper.toResponse(guardado);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public ComprobanteResponse emitirNotaCredito(Devolucion devolucion,
                                                 List<DetalleDevolucion> detalles,
                                                 NotaCredito notaCredito) {
        if (devolucion == null || devolucion.getVenta() == null || devolucion.getVenta().getId() == null) {
            throw new ParametroInvalidoException(
                    "La devolución debe estar registrada para emitir la nota de crédito.");
        }
        if (detalles == null || detalles.isEmpty()) {
            throw new ParametroInvalidoException(
                    "La devolución no tiene líneas para emitir la nota de crédito.");
        }
        if (notaCredito == null) {
            throw new ParametroInvalidoException(
                    "La nota de crédito interna de la devolución es obligatoria.");
        }
        if (comprobanteRepository.existsByNotaCreditoId(notaCredito.getId())) {
            throw new DuplicadoException(
                    "La nota de crédito " + notaCredito.getNumero()
                            + " ya tiene un comprobante electrónico asociado.");
        }

        ComprobanteElectronico original = comprobanteRepository
                .findFirstByVentaIdAndTipoInOrderByIdDesc(devolucion.getVenta().getId(),
                        List.of(ComprobanteElectronico.TipoComprobante.BOLETA,
                                ComprobanteElectronico.TipoComprobante.FACTURA))
                .orElse(null);
        if (original == null) {
            notaCredito.setEstado("SIN_COMPROBANTE_ELECTRONICO");
            notaCredito.setPendienteEmisionElectronica(false);
            notaCreditoRepository.save(notaCredito);
            log.info("La venta {} no tiene comprobante electrónico; la nota de crédito {} queda solo interna.",
                    devolucion.getVenta().getId(), notaCredito.getNumero());
            return null;
        }
        if (original.getEstado() == ComprobanteElectronico.EstadoComprobante.RECHAZADO) {
            notaCredito.setEstado("SIN_COMPROBANTE_ELECTRONICO");
            notaCredito.setPendienteEmisionElectronica(false);
            notaCreditoRepository.save(notaCredito);
            log.warn("No se emite nota de crédito electrónica: el comprobante original {} fue rechazado.",
                    original.getNumeroCompleto());
            return null;
        }

        BigDecimal total = notaCredito.getMonto() != null
                ? notaCredito.getMonto() : devolucion.getMontoDevuelto();
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ParametroInvalidoException(
                    "El monto de la nota de crédito debe ser mayor a cero.");
        }
        total = total.setScale(2, RoundingMode.HALF_UP);

        BigDecimal tasa = obtenerTasaIgv();
        List<ComprobanteDetalle> lineas = construirLineasDesdeDevolucion(detalles, tasa);
        ajustarUltimaLinea(lineas, total, tasa);

        String serie = resolverSerieNotaCredito(original.getTipo());
        SerieComprobante serieEntidad = reservarCorrelativo(
                ComprobanteElectronico.TipoComprobante.NOTA_CREDITO, serie);

        ComprobanteElectronico nota = ComprobanteElectronico.builder()
                .venta(devolucion.getVenta())
                .tipo(ComprobanteElectronico.TipoComprobante.NOTA_CREDITO)
                .serie(serie)
                .correlativo(serieEntidad.getUltimoCorrelativo())
                .numeroCompleto(String.format("%s-%08d", serie, serieEntidad.getUltimoCorrelativo()))
                .fechaEmision(LocalDateTime.now())
                .moneda(original.getMoneda() == null ? "PEN" : original.getMoneda())
                .emisorRuc(original.getEmisorRuc())
                .emisorRazonSocial(original.getEmisorRazonSocial())
                .emisorDireccion(original.getEmisorDireccion())
                .emisorUbigeo(original.getEmisorUbigeo())
                .clienteTipoDocumento(original.getClienteTipoDocumento())
                .clienteNumeroDocumento(original.getClienteNumeroDocumento())
                .clienteNombre(original.getClienteNombre())
                .clienteDireccion(original.getClienteDireccion())
                .proveedor(original.getProveedor())
                .usuarioEmisor(usuarioDevolucion(devolucion))
                .comprobanteReferencia(original)
                .motivoNota(truncar(devolucion.getMotivo(), 255))
                .notaCredito(notaCredito)
                .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                .estadoEnvio(original.getEstado() == ComprobanteElectronico.EstadoComprobante.ACEPTADO
                        ? ComprobanteElectronico.EstadoEnvio.EN_COLA
                        : ComprobanteElectronico.EstadoEnvio.SIN_ENVIAR)
                .intentos(0)
                .proximoIntento(original.getEstado() == ComprobanteElectronico.EstadoComprobante.ACEPTADO
                        ? LocalDateTime.now() : null)
                .esElectronico(true)
                .fechaCreacion(LocalDateTime.now())
                .build();

        aplicarMontos(nota, lineas);
        nota.setFormaPago("NOTA DE CRÉDITO");
        nota.setVuelto(BigDecimal.ZERO.setScale(2));

        for (ComprobanteDetalle linea : lineas) {
            linea.setComprobante(nota);
            nota.getDetalles().add(linea);
        }
        ComprobanteElectronico guardada = comprobanteRepository.save(nota);
        generarYGuardarArchivos(guardada, lineas, false);

        notaCredito.setNumero(guardada.getNumeroCompleto());
        notaCredito.setEstado(original.getEstado() == ComprobanteElectronico.EstadoComprobante.ACEPTADO
                ? "EN_COLA_ELECTRONICA" : "PENDIENTE_EMISION_ELECTRONICA");
        notaCredito.setPendienteEmisionElectronica(true);
        notaCreditoRepository.save(notaCredito);

        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_NOTA_CREDITO_EMITIDA, "COMPROBANTES",
                    "Nota de crédito " + guardada.getNumeroCompleto() + " emitida para la devolución "
                            + devolucion.getId() + " (original " + original.getNumeroCompleto() + ")",
                    null,
                    "estadoEnvio=" + guardada.getEstadoEnvio() + ", total=" + guardada.getTotal()
                            + ", motivo=" + guardada.getMotivoNota(),
                    "COMPROBANTE:" + guardada.getId());
        } catch (RuntimeException e) {
            log.error("No se pudo auditar la nota de crédito {}: {}",
                    guardada.getNumeroCompleto(), e.getMessage());
        }

        log.info("Nota de crédito {} emitida para la devolución {}. Estado de envío: {}",
                guardada.getNumeroCompleto(), devolucion.getId(), guardada.getEstadoEnvio());
        return comprobanteMapper.toResponse(guardada);
    }

    @Override
    @Transactional
    public ComprobanteResponse corregirCliente(Long comprobanteId,
                                               CorregirClienteComprobanteRequest request) {
        if (request == null) {
            throw new ParametroInvalidoException(
                    "Los datos corregidos del cliente son obligatorios.");
        }
        ComprobanteElectronico comprobante = comprobanteRepository.findById(comprobanteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comprobante no encontrado con ID: " + comprobanteId));
        if (comprobante.getEstado() != ComprobanteElectronico.EstadoComprobante.RECHAZADO) {
            throw new BusinessException(
                    "Solo se pueden corregir comprobantes en estado RECHAZADO.");
        }
        if (!Boolean.TRUE.equals(comprobante.getRechazoDatosCliente())) {
            throw new BusinessException(
                    "El rechazo del comprobante no fue por datos del cliente; no corresponde esta corrección.");
        }
        if (request.getTipoDocumento() == null) {
            throw new ParametroInvalidoException(
                    "Debe indicar el tipo de documento corregido del cliente.");
        }
        if (request.getNumeroDocumento() == null || request.getNumeroDocumento().isBlank()) {
            throw new ParametroInvalidoException(
                    "Debe indicar el número de documento corregido del cliente.");
        }

        String tipoDocumento = request.getTipoDocumento().name();
        String numero = request.getNumeroDocumento().trim();
        String nombre = request.getNombre() == null ? null : request.getNombre().trim();
        String direccion = request.getDireccion() == null ? null : request.getDireccion().trim();
        validarClienteCorregido(comprobante, tipoDocumento, numero, nombre, direccion);

        String anterior = "tipoDocumento=" + comprobante.getClienteTipoDocumento()
                + ", numeroDocumento=" + comprobante.getClienteNumeroDocumento()
                + ", nombre=" + comprobante.getClienteNombre()
                + ", direccion=" + comprobante.getClienteDireccion();

        comprobante.setClienteTipoDocumento(tipoDocumento);
        comprobante.setClienteNumeroDocumento(numero);
        comprobante.setClienteNombre(truncar(nombre, 200));
        comprobante.setClienteDireccion(truncar(direccion, 250));
        comprobante.setEstado(ComprobanteElectronico.EstadoComprobante.PENDIENTE);
        comprobante.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.EN_COLA);
        comprobante.setProximoIntento(LocalDateTime.now());
        comprobante.setCodigoRespuesta(null);
        comprobante.setMensajeRespuesta(
                "Datos del cliente corregidos por el administrador; pendiente de reenvío.");
        comprobante.setRechazoDatosCliente(false);
        comprobante.setFechaAceptacion(null);
        comprobante.setFechaEnvio(null);

        List<ComprobanteDetalle> lineas =
                comprobanteDetalleRepository.findByComprobanteIdOrderByItemAsc(comprobanteId);
        if (lineas.isEmpty()) {
            throw new BusinessException(
                    "El comprobante no tiene líneas para regenerar el XML y el PDF.");
        }
        comprobanteRepository.save(comprobante);
        generarYGuardarArchivos(comprobante, lineas, true);

        String nuevo = "tipoDocumento=" + comprobante.getClienteTipoDocumento()
                + ", numeroDocumento=" + comprobante.getClienteNumeroDocumento()
                + ", nombre=" + comprobante.getClienteNombre()
                + ", direccion=" + comprobante.getClienteDireccion();
        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_CLIENTE_CORREGIDO, "COMPROBANTES",
                    "Datos del cliente corregidos en el comprobante " + comprobante.getNumeroCompleto()
                            + (request.getMotivo() == null ? "" : ". Motivo: " + request.getMotivo()),
                    anterior, nuevo, "COMPROBANTE:" + comprobante.getId());
        } catch (RuntimeException e) {
            log.error("No se pudo auditar la corrección del comprobante {}: {}",
                    comprobante.getNumeroCompleto(), e.getMessage());
        }

        ComprobanteResponse response = comprobanteMapper.toResponse(comprobante);
        response.setDetalles(lineas.stream()
                .map(comprobanteMapper::toDetalleResponse)
                .collect(Collectors.toList()));
        return response;
    }

    private List<ComprobanteDetalle> construirLineasDesdeDevolucion(
            List<DetalleDevolucion> detalles, BigDecimal tasa) {
        List<ComprobanteDetalle> lineas = new ArrayList<>();
        int item = 1;
        for (DetalleDevolucion detalle : detalles) {
            Producto producto = detalle.getLote() != null
                    ? detalle.getLote().getProducto() : null;
            if (producto == null) {
                throw new ParametroInvalidoException(
                        "Una línea de la devolución no tiene producto; no se puede emitir la nota de crédito.");
            }
            BigDecimal precio = detalle.getDetalleVenta() != null
                    && detalle.getDetalleVenta().getPrecioUnitarioVenta() != null
                    ? detalle.getDetalleVenta().getPrecioUnitarioVenta()
                    : (detalle.getLote().getPrecioVenta() == null
                    ? BigDecimal.ZERO : detalle.getLote().getPrecioVenta());
            BigDecimal cantidad = BigDecimal.valueOf(
                    detalle.getCantidad() == null ? 0 : detalle.getCantidad());
            BigDecimal totalLinea = detalle.getMontoDevuelto() != null
                    ? detalle.getMontoDevuelto().setScale(2, RoundingMode.HALF_UP)
                    : precio.multiply(cantidad).setScale(2, RoundingMode.HALF_UP);

            Producto.AfectacionIgv afectacion = producto.getAfectacionIgv() == null
                    ? Producto.AfectacionIgv.GRAVADO : producto.getAfectacionIgv();
            BigDecimal valorUnitario;
            BigDecimal igvLinea;
            if (afectacion == Producto.AfectacionIgv.GRAVADO) {
                valorUnitario = precio.divide(BigDecimal.ONE.add(tasa), 6, RoundingMode.HALF_UP);
                BigDecimal base = totalLinea.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
                igvLinea = totalLinea.subtract(base);
            } else {
                valorUnitario = precio.setScale(6, RoundingMode.HALF_UP);
                igvLinea = BigDecimal.ZERO.setScale(2);
            }

            lineas.add(ComprobanteDetalle.builder()
                    .item(item++)
                    .codigo(truncar(codigoProducto(producto), 50))
                    .descripcion(truncar(producto.getNombre(), 200))
                    .unidad("NIU")
                    .cantidad(cantidad.setScale(2, RoundingMode.HALF_UP))
                    .valorUnitario(valorUnitario)
                    .precioUnitario(precio.setScale(6, RoundingMode.HALF_UP))
                    .afectacionIgv(afectacion)
                    .igvLinea(igvLinea)
                    .totalLinea(totalLinea)
                    .build());
        }
        return lineas;
    }

    private void validarClienteCorregido(ComprobanteElectronico comprobante, String tipoDocumento,
                                         String numero, String nombre, String direccion) {
        boolean varios = TIPO_VARIOS.equalsIgnoreCase(tipoDocumento);
        if (varios) {
            if (!DOC_VARIOS.equals(numero)) {
                throw new ParametroInvalidoException(
                        "El tipo VARIOS solo admite el documento " + DOC_VARIOS + ".");
            }
        } else {
            validarDocumento(tipoDocumento, numero);
        }
        if (comprobante.getTipo() == ComprobanteElectronico.TipoComprobante.FACTURA) {
            if (!"RUC".equalsIgnoreCase(tipoDocumento)) {
                throw new ParametroInvalidoException(
                        "La factura electrónica solo admite RUC del cliente.");
            }
            if (nombre == null || nombre.isBlank()) {
                throw new ParametroInvalidoException(
                        "La corrección de una factura requiere la razón social del cliente.");
            }
            if (direccion == null || direccion.isBlank()) {
                throw new ParametroInvalidoException(
                        "La corrección de una factura requiere la dirección del cliente.");
            }
            return;
        }

        BigDecimal umbral = obtenerUmbral();
        if (comprobante.getTotal() != null && comprobante.getTotal().compareTo(umbral) > 0
                && DOC_VARIOS.equals(numero)) {
            throw new ParametroInvalidoException(
                    "La boleta supera S/ " + umbral.toPlainString()
                            + " y requiere un documento real del cliente.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ParametroInvalidoException(
                    "Debe indicar el nombre del cliente para la boleta corregida.");
        }
    }

    private String resolverSerieNotaCredito(ComprobanteElectronico.TipoComprobante original) {
        boolean factura = original == ComprobanteElectronico.TipoComprobante.FACTURA;
        String clave = factura
                ? "comprobante_serie_nota_credito_factura"
                : "comprobante_serie_nota_credito_boleta";
        String defecto = factura ? SERIE_NC_FACTURA_DEFECTO : SERIE_NC_BOLETA_DEFECTO;
        String serie = parametroTexto(clave, defecto).toUpperCase();
        if (!serie.matches("[A-Z0-9]{1,10}")) {
            throw new ParametroInvalidoException(
                    "La serie configurada para la nota de crédito no es válida: " + serie);
        }
        return serie;
    }

    private String usuarioDevolucion(Devolucion devolucion) {
        if (devolucion.getUsuarioAutorizador() != null) {
            return truncar(devolucion.getUsuarioAutorizador().getNombreCompleto(), 100);
        }
        if (devolucion.getUsuarioSolicitante() != null) {
            return truncar(devolucion.getUsuarioSolicitante().getNombreCompleto(), 100);
        }
        return null;
    }

    private void generarYGuardarArchivos(ComprobanteElectronico comprobante,
                                         List<ComprobanteDetalle> lineas,
                                         boolean limpiarCdr) {
        String xml = comprobante.getTipo() == ComprobanteElectronico.TipoComprobante.NOTA_CREDITO
                ? ComprobanteXmlBuilder.construirNotaCredito(comprobante, lineas,
                NumeroALetras.convertir(comprobante.getTotal()))
                : ComprobanteXmlBuilder.construir(comprobante, lineas,
                NumeroALetras.convertir(comprobante.getTotal()));
        ResultadoFirmaXml firma = firmadorXml.firmar(xml,
                parametroSistemaService.obtenerValorPorClave("comprobante_certificado"),
                parametroSistemaService.obtenerValorPorClave("comprobante_certificado_clave"));
        comprobante.setHashXml(HashUtils.sha256Hex(firma.getXml()));

        byte[] pdf = generarPdf(comprobante, lineas);
        ComprobanteArchivo archivo = archivoRepository.findByComprobanteId(comprobante.getId())
                .orElseGet(() -> ComprobanteArchivo.builder().comprobante(comprobante).build());
        archivo.setXmlContenido(firma.getXml());
        archivo.setPdfContenido(pdf);
        archivo.setXmlFirmado(firma.isFirmado());
        archivo.setAdvertenciaFirma(truncar(firma.getAdvertencia(), 255));
        if (limpiarCdr) {
            archivo.setCdrContenido(null);
        }
        archivoRepository.save(archivo);
        comprobante.setArchivo(archivo);
        comprobanteRepository.save(comprobante);
    }

    private List<ComprobanteDetalle> construirLineas(List<DetalleVenta> detalles, BigDecimal tasa) {
        List<ComprobanteDetalle> lineas = new ArrayList<>();
        int item = 1;
        for (DetalleVenta detalle : detalles) {
            Producto producto = detalle.getLote() != null ? detalle.getLote().getProducto() : null;
            if (producto == null) {
                throw new ParametroInvalidoException(
                        "Una línea de la venta no tiene producto asociado; no se puede emitir el comprobante.");
            }
            BigDecimal precio = detalle.getPrecioUnitarioVenta() != null
                    ? detalle.getPrecioUnitarioVenta()
                    : detalle.getLote().getPrecioVenta();
            BigDecimal cantidad = BigDecimal.valueOf(detalle.getCantidad() == null ? 0 : detalle.getCantidad());
            BigDecimal totalLinea = precio.multiply(cantidad).setScale(2, RoundingMode.HALF_UP);

            Producto.AfectacionIgv afectacion = producto.getAfectacionIgv() == null
                    ? Producto.AfectacionIgv.GRAVADO : producto.getAfectacionIgv();
            BigDecimal valorUnitario;
            BigDecimal igvLinea;
            if (afectacion == Producto.AfectacionIgv.GRAVADO) {
                valorUnitario = precio.divide(BigDecimal.ONE.add(tasa), 6, RoundingMode.HALF_UP);
                BigDecimal base = totalLinea.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
                igvLinea = totalLinea.subtract(base);
            } else {
                valorUnitario = precio.setScale(6, RoundingMode.HALF_UP);
                igvLinea = BigDecimal.ZERO.setScale(2);
            }

            lineas.add(ComprobanteDetalle.builder()
                    .item(item++)
                    .codigo(truncar(codigoProducto(producto), 50))
                    .descripcion(truncar(producto.getNombre(), 200))
                    .unidad("NIU")
                    .cantidad(cantidad.setScale(2, RoundingMode.HALF_UP))
                    .valorUnitario(valorUnitario)
                    .precioUnitario(precio.setScale(6, RoundingMode.HALF_UP))
                    .afectacionIgv(afectacion)
                    .igvLinea(igvLinea)
                    .totalLinea(totalLinea)
                    .build());
        }
        return lineas;
    }

    /**
     * Ajusta la última línea para que la suma de totales coincida exactamente con
     * el total de la venta (evita diferencias de centavos por redondeo).
     */
    private void ajustarUltimaLinea(List<ComprobanteDetalle> lineas, BigDecimal totalVenta, BigDecimal tasa) {
        BigDecimal suma = lineas.stream()
                .map(ComprobanteDetalle::getTotalLinea)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal objetivo = totalVenta == null ? suma : totalVenta.setScale(2, RoundingMode.HALF_UP);
        BigDecimal diferencia = objetivo.subtract(suma);

        ComprobanteDetalle ultima = lineas.stream()
                .max(Comparator.comparing(ComprobanteDetalle::getItem))
                .orElseThrow(() -> new ParametroInvalidoException("No hay líneas para ajustar el comprobante."));

        if (diferencia.compareTo(BigDecimal.ZERO) != 0) {
            BigDecimal nuevoTotal = ultima.getTotalLinea().add(diferencia);
            if (nuevoTotal.compareTo(BigDecimal.ZERO) < 0) {
                throw new ParametroInvalidoException(
                        "El total de la venta no coincide con el detalle y no se puede emitir el comprobante.");
            }
            ultima.setTotalLinea(nuevoTotal.setScale(2, RoundingMode.HALF_UP));
        }

        if (ultima.getAfectacionIgv() == Producto.AfectacionIgv.GRAVADO) {
            BigDecimal base = ultima.getTotalLinea()
                    .divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
            ultima.setIgvLinea(ultima.getTotalLinea().subtract(base));
        } else {
            ultima.setIgvLinea(BigDecimal.ZERO.setScale(2));
        }
    }

    private void aplicarMontos(ComprobanteElectronico comprobante, List<ComprobanteDetalle> lineas) {
        BigDecimal gravada = BigDecimal.ZERO;
        BigDecimal exonerada = BigDecimal.ZERO;
        BigDecimal inafecta = BigDecimal.ZERO;
        BigDecimal igv = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;

        for (ComprobanteDetalle linea : lineas) {
            BigDecimal base = linea.getTotalLinea().subtract(linea.getIgvLinea());
            switch (linea.getAfectacionIgv()) {
                case EXONERADO -> exonerada = exonerada.add(base);
                case INAFECTO -> inafecta = inafecta.add(base);
                default -> gravada = gravada.add(base);
            }
            igv = igv.add(linea.getIgvLinea());
            total = total.add(linea.getTotalLinea());
        }

        comprobante.setOpGravada(gravada.setScale(2, RoundingMode.HALF_UP));
        comprobante.setOpExonerada(exonerada.setScale(2, RoundingMode.HALF_UP));
        comprobante.setOpInafecta(inafecta.setScale(2, RoundingMode.HALF_UP));
        comprobante.setIgv(igv.setScale(2, RoundingMode.HALF_UP));
        comprobante.setTotal(total.setScale(2, RoundingMode.HALF_UP));
    }

    private void aplicarPagos(ComprobanteElectronico comprobante, Venta venta) {
        List<VentaPago> pagos = ventaPagoService.listarEntidadesPorVenta(venta.getId());
        if (pagos.isEmpty()) {
            comprobante.setFormaPago(venta.getMedioPago() != null ? venta.getMedioPago().name() : null);
            comprobante.setVuelto(BigDecimal.ZERO.setScale(2));
            return;
        }

        Set<String> medios = new LinkedHashSet<>();
        StringBuilder desglose = new StringBuilder();
        BigDecimal totalPagos = BigDecimal.ZERO;
        BigDecimal efectivo = BigDecimal.ZERO;
        for (VentaPago pago : pagos) {
            if (pago.getMedioPago() != null) {
                medios.add(pago.getMedioPago().name());
            }
            if (desglose.length() > 0) {
                desglose.append("; ");
            }
            desglose.append(pago.getMedioPago())
                    .append(": S/ ").append(monto(pago.getMonto()))
                    .append(" (").append(pago.getEstado())
                    .append(Boolean.TRUE.equals(pago.getEsSimulado()) ? ", simulado" : "")
                    .append(")");
            if (pago.getMonto() != null) {
                totalPagos = totalPagos.add(pago.getMonto());
                if (pago.getMedioPago() == Venta.MedioPago.efectivo) {
                    efectivo = efectivo.add(pago.getMonto());
                }
            }
        }

        String forma = medios.size() == 1
                ? medios.iterator().next()
                : "MIXTO (" + medios.stream().collect(Collectors.joining(", ")) + ")";
        comprobante.setFormaPago(truncar(forma, 100));
        comprobante.setDesglosePagos(desglose.toString());

        BigDecimal vuelto = totalPagos.subtract(comprobante.getTotal() == null
                ? BigDecimal.ZERO : comprobante.getTotal());
        if (vuelto.compareTo(BigDecimal.ZERO) > 0 && efectivo.compareTo(BigDecimal.ZERO) > 0) {
            comprobante.setVuelto(vuelto.setScale(2, RoundingMode.HALF_UP));
        } else {
            comprobante.setVuelto(BigDecimal.ZERO.setScale(2));
        }
    }

    private SerieComprobante reservarCorrelativo(ComprobanteElectronico.TipoComprobante tipo, String serie) {
        serieRepository.insertarSiNoExiste(tipo.name(), serie);
        SerieComprobante entidad = serieRepository.buscarParaActualizar(tipo, serie)
                .orElseThrow(() -> new ParametroInvalidoException(
                        "No se encontró la serie " + serie + " para el comprobante " + tipo + "."));
        if (Boolean.FALSE.equals(entidad.getActiva())) {
            throw new ParametroInvalidoException("La serie " + serie + " está inactiva.");
        }
        long siguiente = (entidad.getUltimoCorrelativo() == null ? 0L : entidad.getUltimoCorrelativo()) + 1L;
        entidad.setUltimoCorrelativo(siguiente);
        serieRepository.save(entidad);
        return entidad;
    }

    private String resolverSerie(ComprobanteElectronico.TipoComprobante tipo) {
        String clave = tipo == ComprobanteElectronico.TipoComprobante.FACTURA
                ? "comprobante_serie_factura" : "comprobante_serie_boleta";
        String defecto = tipo == ComprobanteElectronico.TipoComprobante.FACTURA
                ? SERIE_FACTURA_DEFECTO : SERIE_BOLETA_DEFECTO;
        String serie = parametroTexto(clave, defecto).toUpperCase();
        if (!serie.matches("[A-Z0-9]{1,10}")) {
            throw new ParametroInvalidoException(
                    "La serie configurada para " + tipo + " no es válida: " + serie);
        }
        return serie;
    }

    private ClienteComprobante resolverCliente(Venta venta,
                                               ComprobanteElectronico.TipoComprobante tipo,
                                               DatosClienteComprobanteRequest datos,
                                               BigDecimal umbral) {
        String tipoDocumento;
        String numero;
        String nombre;
        String direccion;

        boolean hayDatos = datos != null
                && datos.getNumeroDocumento() != null
                && !datos.getNumeroDocumento().isBlank();

        if (hayDatos) {
            if (datos.getTipoDocumento() == null) {
                throw new ParametroInvalidoException(
                        "Debe indicar el tipo de documento del cliente para el comprobante.");
            }
            tipoDocumento = datos.getTipoDocumento().name();
            numero = datos.getNumeroDocumento().trim();
            nombre = datos.getNombre();
            direccion = datos.getDireccion();
            if (nombre == null || nombre.isBlank()) {
                nombre = venta.getCliente() != null ? venta.getCliente().getNombre() : null;
            }
            if (direccion == null || direccion.isBlank()) {
                direccion = venta.getCliente() != null ? venta.getCliente().getDireccion() : null;
            }
        } else if (venta.getCliente() != null) {
            Cliente cliente = venta.getCliente();
            tipoDocumento = cliente.getDocumentoTipo() != null ? cliente.getDocumentoTipo().name() : null;
            numero = cliente.getDocumentoNumero();
            nombre = cliente.getNombre();
            direccion = cliente.getDireccion();
        } else {
            if (tipo == ComprobanteElectronico.TipoComprobante.FACTURA) {
                throw new ParametroInvalidoException(
                        "La factura electrónica requiere un cliente con RUC, razón social y dirección.");
            }
            if (venta.getTotal() != null && venta.getTotal().compareTo(umbral) > 0) {
                throw new ParametroInvalidoException(
                        "La boleta electrónica supera S/ " + umbral.toPlainString()
                                + " y requiere identificar al cliente con documento.");
            }
            return new ClienteComprobante(TIPO_VARIOS, DOC_VARIOS, "CLIENTES VARIOS", "-");
        }

        if (tipoDocumento == null) {
            throw new ParametroInvalidoException("El cliente no tiene tipo de documento definido.");
        }
        if (numero == null || numero.isBlank()) {
            throw new ParametroInvalidoException("El cliente no tiene número de documento.");
        }
        numero = numero.trim();
        validarDocumento(tipoDocumento, numero);

        if (tipo == ComprobanteElectronico.TipoComprobante.FACTURA) {
            if (!"RUC".equalsIgnoreCase(tipoDocumento)) {
                throw new ParametroInvalidoException(
                        "La factura electrónica solo se emite con RUC del cliente.");
            }
            if (nombre == null || nombre.isBlank()) {
                throw new ParametroInvalidoException(
                        "La factura electrónica requiere la razón social del cliente.");
            }
            if (direccion == null || direccion.isBlank()) {
                throw new ParametroInvalidoException(
                        "La factura electrónica requiere la dirección del cliente.");
            }
        } else if (venta.getTotal() != null && venta.getTotal().compareTo(umbral) > 0
                && DOC_VARIOS.equals(numero)) {
            throw new ParametroInvalidoException(
                    "La boleta electrónica supera S/ " + umbral.toPlainString()
                            + " y requiere identificar al cliente con documento.");
        }

        return new ClienteComprobante(
                tipoDocumento,
                numero,
                truncar(nombre == null ? "CLIENTES VARIOS" : nombre, 200),
                truncar(direccion, 250));
    }

    private void validarDocumento(String tipoDocumento, String numero) {
        switch (tipoDocumento.toUpperCase()) {
            case "DNI" -> {
                if (!DocumentoValidator.esDniValido(numero)) {
                    throw new ParametroInvalidoException("El DNI del cliente no es válido: " + numero);
                }
            }
            case "RUC" -> {
                if (!DocumentoValidator.esRucValido(numero)) {
                    throw new ParametroInvalidoException("El RUC del cliente no es válido: " + numero);
                }
            }
            case "PASAPORTE" -> {
                if (!DocumentoValidator.esPasaporteValido(numero)) {
                    throw new ParametroInvalidoException("El pasaporte del cliente no es válido: " + numero);
                }
            }
            default -> throw new ParametroInvalidoException(
                    "Tipo de documento no soportado para el comprobante: " + tipoDocumento);
        }
    }

    private byte[] generarPdf(ComprobanteElectronico comprobante, List<ComprobanteDetalle> lineas) {
        try {
            return ComprobantePdfGenerator.generar(comprobante, lineas, FormatoComprobantePdf.A4);
        } catch (DocumentException e) {
            throw new BusinessException("No se pudo generar la representación impresa del comprobante.", e);
        }
    }

    private BigDecimal obtenerTasaIgv() {
        BigDecimal porcentaje = parametroDecimal("igv_porcentaje", IGV_DEFECTO);
        if (porcentaje.compareTo(BigDecimal.ZERO) <= 0 || porcentaje.compareTo(new BigDecimal("100")) >= 0) {
            throw new ParametroInvalidoException("El IGV configurado no es válido: " + porcentaje);
        }
        return porcentaje.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);
    }

    private BigDecimal obtenerUmbral() {
        BigDecimal umbral = parametroDecimal("comprobante_umbral_identificacion", UMBRAL_DEFECTO);
        if (umbral.compareTo(BigDecimal.ZERO) < 0) {
            throw new ParametroInvalidoException(
                    "El umbral de identificación configurado no es válido: " + umbral);
        }
        return umbral.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal parametroDecimal(String clave, BigDecimal defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return new BigDecimal(valor.trim());
        } catch (NumberFormatException e) {
            throw new ParametroInvalidoException("El parámetro " + clave + " no es un número válido: " + valor);
        }
    }

    private String parametroTexto(String clave, String defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        return valor == null || valor.isBlank() ? defecto : valor.trim();
    }

    private String nombreArchivoXml(ComprobanteElectronico c) {
        return c.getEmisorRuc() + "-" + c.getTipo().getCodigoSunat() + "-"
                + c.getSerie() + "-" + c.getCorrelativo() + ".xml";
    }

    private String codigoProducto(Producto producto) {
        if (producto.getCodigoBarras() != null && !producto.getCodigoBarras().isBlank()) {
            return producto.getCodigoBarras();
        }
        return producto.getId() == null ? null : String.valueOf(producto.getId());
    }

    private String monto(BigDecimal valor) {
        return valor == null ? "0.00" : valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    private record ClienteComprobante(String tipoDocumento, String numeroDocumento,
                                      String nombre, String direccion) {
    }
}
