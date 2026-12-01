package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.IniciarCobroRequest;
import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.PasarelaPagoService;
import com.example.proyecto.app.service.VentaPagoService;
import com.example.proyecto.app.util.CodigoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Implementación simulada de la pasarela de pagos (solo desarrollo/demostración).
 * Genera códigos y payloads ficticios y controla la expiración de los cobros.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class PasarelaPagoSimuladaService implements PasarelaPagoService {

    private static final String CLAVE_MODO = "pagos_modo_simulacion";
    private static final String CLAVE_EXPIRA = "pagos_simulacion_expira_segundos";
    private static final String CLAVE_AUTOCONFIRMA = "pagos_simulacion_confirmacion_automatica";
    private static final int EXPIRA_DEFECTO = 120;

    private static final List<String> MARCAS_TARJETA = List.of("VISA", "MASTERCARD", "AMEX");

    private final ParametroSistemaService parametroSistemaService;
    private final VentaPagoService ventaPagoService;
    private final VentaRepository ventaRepository;
    private final AuditoriaRegistroService auditoriaRegistroService;

    // ==============================
    // CONFIGURACIÓN
    // ==============================

    @Override
    public boolean modoSimulacionActivo() {
        return leerBooleano(CLAVE_MODO, false);
    }

    private void exigirModoSimulacion() {
        if (!modoSimulacionActivo()) {
            throw new ParametroInvalidoException(
                    "La pasarela de pagos simulada está deshabilitada (pagos_modo_simulacion=false).");
        }
    }

    private boolean leerBooleano(String clave, boolean defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        return Boolean.parseBoolean(valor.trim());
    }

    private int leerEntero(String clave, int defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            int numero = Integer.parseInt(valor.trim());
            return numero > 0 ? numero : defecto;
        } catch (NumberFormatException e) {
            log.warn("Parámetro {} con valor inválido '{}'; se usa {}", clave, valor, defecto);
            return defecto;
        }
    }

    // ==============================
    // OPERACIONES DE LA PASARELA
    // ==============================

    @Override
    @Transactional
    public CobroPagoResponse iniciarCobro(IniciarCobroRequest request) {
        exigirModoSimulacion();
        validarSolicitud(request);

        Venta venta = null;
        if (request.getVentaId() != null) {
            venta = ventaRepository.findById(request.getVentaId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Venta con ID " + request.getVentaId() + " no encontrada."));
        }

        LocalDateTime ahora = LocalDateTime.now();
        int segundos = leerEntero(CLAVE_EXPIRA, EXPIRA_DEFECTO);

        VentaPago pago = VentaPago.builder()
                .venta(venta)
                .carritoId(limpiar(request.getCarritoId()))
                .medioPago(request.getMedioPago())
                .monto(request.getMonto().setScale(2, RoundingMode.HALF_UP))
                .estado(VentaPago.EstadoPago.PENDIENTE)
                .esSimulado(true)
                .fechaCreacion(ahora)
                .fechaExpiracion(ahora.plusSeconds(segundos))
                .build();

        generarDatosIniciales(pago);
        VentaPago guardado = ventaPagoService.guardar(pago);
        auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_INICIADO, guardado,
                "Cobro SIMULADO iniciado");

        if (leerBooleano(CLAVE_AUTOCONFIRMA, false)) {
            return confirmarCobro(guardado.getId());
        }

        CobroPagoResponse respuesta = ventaPagoService.obtener(guardado.getId());
        respuesta.setMensaje("Cobro SIMULADO iniciado. Expira: " + guardado.getFechaExpiracion()
                + ". Use confirmar/rechazar para resolverlo.");
        return respuesta;
    }

    @Override
    @Transactional
    public CobroPagoResponse consultarEstado(Integer cobroId) {
        exigirModoSimulacion();
        VentaPago pago = ventaPagoService.obtenerEntidad(cobroId);

        if (pago.getEstado() == VentaPago.EstadoPago.PENDIENTE && estaExpirado(pago)) {
            pago.setEstado(VentaPago.EstadoPago.EXPIRADO);
            pago = ventaPagoService.guardar(pago);
            auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_EXPIRADO, pago,
                    "Cobro SIMULADO expirado automáticamente");
        }

        CobroPagoResponse respuesta = ventaPagoService.obtener(pago.getId());
        respuesta.setMensaje(mensajeEstado(respuesta));
        return respuesta;
    }

    @Override
    @Transactional(noRollbackFor = ParametroInvalidoException.class)
    public CobroPagoResponse confirmarCobro(Integer cobroId) {
        exigirModoSimulacion();
        VentaPago pago = ventaPagoService.obtenerEntidad(cobroId);

        if (pago.getEstado() != VentaPago.EstadoPago.PENDIENTE) {
            throw new ParametroInvalidoException(
                    "Solo se puede confirmar un cobro PENDIENTE. Estado actual: " + pago.getEstado());
        }
        if (estaExpirado(pago)) {
            pago.setEstado(VentaPago.EstadoPago.EXPIRADO);
            ventaPagoService.guardar(pago);
            auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_EXPIRADO, pago,
                    "Cobro SIMULADO expirado al intentar confirmar");
            throw new ParametroInvalidoException(
                    "El cobro " + cobroId + " expiró y no puede confirmarse.");
        }

        completarDatosConfirmacion(pago);
        pago.setEstado(VentaPago.EstadoPago.CONFIRMADO);
        pago.setFechaConfirmacion(LocalDateTime.now());
        VentaPago guardado = ventaPagoService.guardar(pago);
        auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_CONFIRMADO, guardado,
                "Cobro SIMULADO confirmado");

        CobroPagoResponse respuesta = ventaPagoService.obtener(guardado.getId());
        respuesta.setMensaje("Cobro SIMULADO confirmado correctamente.");
        return respuesta;
    }

    @Override
    @Transactional(noRollbackFor = ParametroInvalidoException.class)
    public CobroPagoResponse rechazarCobro(Integer cobroId) {
        exigirModoSimulacion();
        VentaPago pago = prepararRechazo(cobroId);
        pago.setEstado(VentaPago.EstadoPago.RECHAZADO);
        VentaPago guardado = ventaPagoService.guardar(pago);
        auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_RECHAZADO, guardado,
                "Cobro SIMULADO rechazado");

        CobroPagoResponse respuesta = ventaPagoService.obtener(guardado.getId());
        respuesta.setMensaje("Cobro SIMULADO rechazado.");
        return respuesta;
    }

    @Override
    @Transactional(noRollbackFor = ParametroInvalidoException.class)
    public CobroPagoResponse cancelarCobro(Integer cobroId) {
        exigirModoSimulacion();
        VentaPago pago = prepararRechazo(cobroId);
        pago.setEstado(VentaPago.EstadoPago.RECHAZADO);
        VentaPago guardado = ventaPagoService.guardar(pago);
        auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_CANCELADO, guardado,
                "Cobro SIMULADO cancelado por el usuario");

        CobroPagoResponse respuesta = ventaPagoService.obtener(guardado.getId());
        respuesta.setMensaje("Cobro SIMULADO cancelado.");
        return respuesta;
    }

    @Override
    @Transactional
    public int expirarCobrosPendientes() {
        return ventaPagoService.expirarCobrosPendientes();
    }

    // ==============================
    // APOYO INTERNO
    // ==============================

    private VentaPago prepararRechazo(Integer cobroId) {
        VentaPago pago = ventaPagoService.obtenerEntidad(cobroId);
        if (pago.getEstado() != VentaPago.EstadoPago.PENDIENTE) {
            throw new ParametroInvalidoException(
                    "Solo se puede rechazar/cancelar un cobro PENDIENTE. Estado actual: " + pago.getEstado());
        }
        if (estaExpirado(pago)) {
            pago.setEstado(VentaPago.EstadoPago.EXPIRADO);
            ventaPagoService.guardar(pago);
            auditar(AuditoriaEvento.Accion.COBRO_SIMULADO_EXPIRADO, pago,
                    "Cobro SIMULADO expirado al intentar rechazar/cancelar");
            throw new ParametroInvalidoException(
                    "El cobro " + cobroId + " expiró y no puede modificarse.");
        }
        return pago;
    }

    private void validarSolicitud(IniciarCobroRequest request) {
        if (request == null || request.getMedioPago() == null) {
            throw new ParametroInvalidoException("El medio de pago es obligatorio.");
        }
        if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ParametroInvalidoException("El monto del cobro debe ser mayor a cero.");
        }
        if (request.getMedioPago() == Venta.MedioPago.efectivo) {
            throw new ParametroInvalidoException(
                    "La pasarela simulada solo admite yape, transferencia o tarjeta.");
        }
        boolean tieneVenta = request.getVentaId() != null;
        boolean tieneCarrito = request.getCarritoId() != null && !request.getCarritoId().isBlank();
        if (!tieneVenta && !tieneCarrito) {
            throw new ParametroInvalidoException(
                    "Debe indicar ventaId o carritoId para iniciar el cobro simulado.");
        }
        if (tieneVenta && tieneCarrito) {
            throw new ParametroInvalidoException(
                    "Indique solo ventaId o carritoId, no ambos, para iniciar el cobro simulado.");
        }
    }

    private void generarDatosIniciales(VentaPago pago) {
        String monto = pago.getMonto().toPlainString();
        switch (pago.getMedioPago()) {
            case yape -> {
                String codigo = "YAP" + CodigoUtils.generarCodigoNumerico(8);
                pago.setCodigoOperacion(codigo);
                pago.setQrPayload(String.format(
                        "YAPE|%s|S/%s|ServiFarma|SIMULADO", codigo, monto));
            }
            case transferencia -> {
                String codigo = "TRF" + CodigoUtils.generarCodigoNumerico(8);
                pago.setCodigoOperacion(codigo);
                pago.setQrPayload(String.format(
                        "TRANSFERENCIA|CCI:002-193-%s|S/%s|ServiFarma|SIMULADO",
                        CodigoUtils.generarCodigoNumerico(10), monto));
            }
            case tarjeta -> {
                pago.setMarcaTarjeta(marcaAleatoria());
                pago.setUltimos4(CodigoUtils.generarCodigoNumerico(4));
            }
            default -> throw new ParametroInvalidoException(
                    "Medio de pago no soportado por la pasarela simulada: " + pago.getMedioPago());
        }
    }

    private void completarDatosConfirmacion(VentaPago pago) {
        switch (pago.getMedioPago()) {
            case tarjeta -> {
                if (pago.getMarcaTarjeta() == null) {
                    pago.setMarcaTarjeta(marcaAleatoria());
                }
                if (pago.getUltimos4() == null) {
                    pago.setUltimos4(CodigoUtils.generarCodigoNumerico(4));
                }
                pago.setCodigoAutorizacion(CodigoUtils.generarCodigoNumerico(6));
            }
            case yape, transferencia -> {
                if (pago.getCodigoOperacion() == null) {
                    generarDatosIniciales(pago);
                }
            }
            default -> {
                // Sin datos adicionales para otros medios.
            }
        }
    }

    private String marcaAleatoria() {
        int indice = Integer.parseInt(CodigoUtils.generarCodigoNumerico(1)) % MARCAS_TARJETA.size();
        return MARCAS_TARJETA.get(indice);
    }

    private boolean estaExpirado(VentaPago pago) {
        return pago.getFechaExpiracion() != null
                && !pago.getFechaExpiracion().isAfter(LocalDateTime.now());
    }

    private String limpiar(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }

    private String mensajeEstado(CobroPagoResponse respuesta) {
        return switch (respuesta.getEstado()) {
            case PENDIENTE -> "Cobro SIMULADO pendiente de confirmación.";
            case CONFIRMADO -> "Cobro SIMULADO confirmado.";
            case RECHAZADO -> "Cobro SIMULADO rechazado.";
            case EXPIRADO -> "Cobro SIMULADO expirado.";
        };
    }

    private void auditar(AuditoriaEvento.Accion accion, VentaPago pago, String descripcion) {
        try {
            auditoriaRegistroService.registrar(
                    accion,
                    "PAGOS",
                    "SIMULADO - " + descripcion + " (cobro " + pago.getId() + ")",
                    null,
                    "estado=" + pago.getEstado() + ", medio=" + pago.getMedioPago()
                            + ", monto=" + pago.getMonto() + ", simulado=" + pago.getEsSimulado(),
                    "VENTA_PAGO:" + pago.getId());
        } catch (Exception e) {
            log.error("Error al registrar auditoría de cobro simulado {}: {}", pago.getId(), e.getMessage());
        }
    }
}
