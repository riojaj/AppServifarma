package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.ResultadoEnvioComprobante;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.ComprobanteArchivo;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.ComprobanteIntento;
import com.example.proyecto.app.entity.NotaCredito;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.ComprobanteArchivoRepository;
import com.example.proyecto.app.repository.ComprobanteElectronicoRepository;
import com.example.proyecto.app.repository.ComprobanteIntentoRepository;
import com.example.proyecto.app.repository.NotaCreditoRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ProveedorComprobanteService;
import com.example.proyecto.app.util.SaneadorErrores;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Procesamiento transaccional de un único comprobante de la cola (RF33, parte 2).
 * El facade no mantiene una transacción larga mientras se espera al proveedor y
 * un error no impide procesar los demás comprobantes del lote.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComprobanteEnvioWorker {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String CLAVE_REINTENTO = "comprobante_reintento_minutos";
    private static final String CLAVE_REINTENTO_CONFIG = "comprobante_reintento_configuracion_minutos";
    private static final String CLAVE_TIMEOUT_CONEXION = "comprobante_timeout_conexion_segundos";
    private static final String CLAVE_TIMEOUT_LECTURA = "comprobante_timeout_lectura_segundos";
    private static final String CLAVE_ESTANCADO = "comprobante_estancado_minutos";

    private static final int DEFECTO_REINTENTO = 5;
    private static final int DEFECTO_REINTENTO_CONFIG = 30;
    private static final int DEFECTO_TIMEOUT_CONEXION = 5;
    private static final int DEFECTO_TIMEOUT_LECTURA = 10;
    private static final int DEFECTO_ESTANCADO = 10;

    private final ComprobanteElectronicoRepository comprobanteRepository;
    private final ComprobanteArchivoRepository archivoRepository;
    private final ComprobanteIntentoRepository intentoRepository;
    private final NotaCreditoRepository notaCreditoRepository;
    private final ProveedorComprobanteFactory proveedorFactory;
    private final ComprobanteAlertaService comprobanteAlertaService;
    private final ParametroSistemaService parametroSistemaService;
    private final AuditoriaRegistroService auditoriaRegistroService;

    /**
     * Intenta enviar un comprobante previamente reclamado.
     *
     * @return true si este hilo logró reclamarlo y procesarlo; false si otro hilo
     *         lo tomó o ya no estaba pendiente.
     */
    @Transactional
    public boolean procesar(Long comprobanteId) {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        List<ComprobanteElectronico.EstadoEnvio> reclamables = List.of(
                ComprobanteElectronico.EstadoEnvio.EN_COLA,
                ComprobanteElectronico.EstadoEnvio.SIN_CONEXION);

        int reclamado = comprobanteRepository.reclamar(
                comprobanteId,
                ComprobanteElectronico.EstadoComprobante.PENDIENTE,
                reclamables,
                ComprobanteElectronico.EstadoEnvio.ENVIANDO,
                ahora);
        if (reclamado == 0) {
            return false;
        }

        ComprobanteElectronico comprobante = comprobanteRepository.findById(comprobanteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comprobante no encontrado con ID: " + comprobanteId));

        if (ComprobanteElectronico.TipoComprobante.NOTA_CREDITO.equals(comprobante.getTipo())
                && (comprobante.getComprobanteReferencia() == null
                || comprobante.getComprobanteReferencia().getEstado()
                != ComprobanteElectronico.EstadoComprobante.ACEPTADO)) {
            comprobante.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.SIN_ENVIAR);
            comprobante.setProximoIntento(null);
            comprobante.setMensajeRespuesta(
                    "La nota de crédito espera la aceptación del comprobante original.");
            comprobanteRepository.save(comprobante);
            return false;
        }

        int intentos = (comprobante.getIntentos() == null ? 0 : comprobante.getIntentos()) + 1;
        comprobante.setIntentos(intentos);

        ComprobanteArchivo archivo;
        try {
            archivo = archivoRepository.findByComprobanteId(comprobanteId)
                    .orElseThrow(() -> new BusinessException(
                            "El comprobante " + comprobante.getNumeroCompleto()
                                    + " no tiene XML generado; no se puede enviar."));
            if (archivo.getXmlContenido() == null || archivo.getXmlContenido().isBlank()) {
                throw new BusinessException(
                        "El comprobante " + comprobante.getNumeroCompleto()
                                + " no tiene XML generado; no se puede enviar.");
            }
        } catch (BusinessException e) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.CONFIGURACION,
                    "CONFIG", "Configuración incompleta: " + e.getMessage(),
                    null, 0L, true);
            return true;
        }

        ProveedorComprobanteService proveedor;
        try {
            proveedor = proveedorFactory.obtenerProveedor();
        } catch (ParametroInvalidoException e) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.CONFIGURACION,
                    "CONFIG", "Proveedor no configurado: " + e.getMessage(), null, 0L, true);
            return true;
        }

        int timeoutConexion = parametroInt(CLAVE_TIMEOUT_CONEXION, DEFECTO_TIMEOUT_CONEXION);
        int timeoutLectura = parametroInt(CLAVE_TIMEOUT_LECTURA, DEFECTO_TIMEOUT_LECTURA);
        long inicio = System.nanoTime();
        ResultadoEnvioComprobante resultado;
        try {
            resultado = proveedor.enviar(archivo.getXmlContenido(), nombreArchivo(comprobante),
                    timeoutConexion, timeoutLectura);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.DESCONOCIDO,
                    "INTERRUMPIDO", "El envío fue interrumpido; se reintentará.",
                    null, duracionMs(inicio), false);
            return true;
        } catch (IOException e) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.CONEXION,
                    "SIN-CONEXION", "Error de comunicación: " + SaneadorErrores.sanear(e),
                    null, duracionMs(inicio), false);
            return true;
        } catch (ParametroInvalidoException e) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.CONFIGURACION,
                    "CONFIG", "Error de configuración: " + SaneadorErrores.sanear(e),
                    null, duracionMs(inicio), true);
            return true;
        } catch (RuntimeException e) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.DESCONOCIDO,
                    "ERROR", "Error inesperado del proveedor: " + SaneadorErrores.sanear(e),
                    null, duracionMs(inicio), false);
            return true;
        }
        long duracion = duracionMs(inicio);

        if (resultado == null) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.DESCONOCIDO,
                    "SIN-RESPUESTA", "El proveedor no devolvió respuesta.", null, duracion, false);
            return true;
        }

        ComprobanteIntento.TipoError tipoError = resultado.getTipoError() == null
                ? ComprobanteIntento.TipoError.NINGUNO : resultado.getTipoError();

        if (tipoError == ComprobanteIntento.TipoError.CONEXION || resultado.isSinConexion()) {
            registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.CONEXION,
                    codigo(resultado, "SIN-CONEXION"), mensaje(resultado,
                            "Sin conexión con el proveedor de comprobantes."),
                    resultado, duracion, false);
            return true;
        }
        if (tipoError == ComprobanteIntento.TipoError.AUTENTICACION
                || tipoError == ComprobanteIntento.TipoError.CONFIGURACION) {
            registrarReintento(comprobante, intentos, tipoError,
                    codigo(resultado, "CONFIG"), mensaje(resultado,
                            "Revise las credenciales y la configuración del proveedor."),
                    resultado, duracion, true);
            return true;
        }
        if (tipoError == ComprobanteIntento.TipoError.VALIDACION
                || resultado.getEstado() == ComprobanteElectronico.EstadoComprobante.RECHAZADO) {
            marcarRechazado(comprobante, intentos, resultado, duracion);
            return true;
        }
        if (resultado.getEstado() == ComprobanteElectronico.EstadoComprobante.ACEPTADO) {
            marcarAceptado(comprobante, intentos, resultado, archivo, duracion);
            return true;
        }

        registrarReintento(comprobante, intentos, ComprobanteIntento.TipoError.DESCONOCIDO,
                codigo(resultado, "PENDIENTE"), mensaje(resultado,
                        "El proveedor devolvió un estado pendiente sin clasificar."),
                resultado, duracion, false);
        return true;
    }

    /**
     * Recupera comprobantes que quedaron ENVIANDO por una parada abrupta.
     */
    @Transactional
    public int recuperarEstancados() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int minutos = Math.max(1, parametroInt(CLAVE_ESTANCADO, DEFECTO_ESTANCADO));
        LocalDateTime limite = ahora.minusMinutes(minutos);
        int recuperados = comprobanteRepository.recuperarEstancados(
                ComprobanteElectronico.EstadoEnvio.ENVIANDO,
                ComprobanteElectronico.EstadoEnvio.SIN_CONEXION,
                limite, ahora,
                "Se recuperó un envío interrumpido; se reintentará automáticamente.");
        if (recuperados > 0) {
            log.warn("Se recuperaron {} comprobantes que quedaron ENVIANDO", recuperados);
        }
        return recuperados;
    }

    private void marcarRechazado(ComprobanteElectronico comprobante, int intentos,
                                 ResultadoEnvioComprobante resultado, long duracion) {
        comprobante.setEstado(ComprobanteElectronico.EstadoComprobante.RECHAZADO);
        comprobante.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.ENVIADO);
        comprobante.setCodigoRespuesta(truncar(codigo(resultado, "RECHAZADO"), 30));
        comprobante.setMensajeRespuesta(mensaje(resultado, "Comprobante rechazado por el proveedor."));
        comprobante.setProximoIntento(null);
        comprobante.setRechazoDatosCliente(resultado.isRechazoDatosCliente());
        guardarCdr(comprobante, resultado);
        comprobanteRepository.save(comprobante);

        registrarIntento(comprobante, intentos, resultado.getEstado(),
                comprobante.getCodigoRespuesta(), comprobante.getMensajeRespuesta(),
                ComprobanteIntento.TipoError.VALIDACION, duracion);
        if (!ComprobanteElectronico.TipoComprobante.NOTA_CREDITO.equals(comprobante.getTipo())) {
            cancelarNotasCreditoEnEspera(comprobante);
        }
        comprobanteAlertaService.registrarRechazo(comprobante);
        auditar(comprobante, AuditoriaEvento.Accion.COMPROBANTE_RECHAZADO,
                "Comprobante " + comprobante.getNumeroCompleto() + " rechazado");
    }

    private void cancelarNotasCreditoEnEspera(ComprobanteElectronico original) {
        List<ComprobanteElectronico> esperando = comprobanteRepository.buscarNotasCreditoEnEspera(
                original.getId(),
                ComprobanteElectronico.TipoComprobante.NOTA_CREDITO,
                ComprobanteElectronico.EstadoEnvio.SIN_ENVIAR);
        if (esperando.isEmpty()) {
            return;
        }
        for (ComprobanteElectronico nota : esperando) {
            nota.setMensajeRespuesta(
                    "No se emitirá la nota de crédito: el comprobante original fue rechazado.");
            NotaCredito interna = nota.getNotaCredito();
            if (interna != null) {
                interna.setPendienteEmisionElectronica(false);
                interna.setEstado("SIN_COMPROBANTE_ELECTRONICO");
                notaCreditoRepository.save(interna);
            }
        }
        comprobanteRepository.saveAll(esperando);
        log.warn("Se cancelaron {} notas de crédito en espera porque el comprobante original {} fue rechazado.",
                esperando.size(), original.getNumeroCompleto());
    }

    private void marcarAceptado(ComprobanteElectronico comprobante, int intentos,
                                ResultadoEnvioComprobante resultado, ComprobanteArchivo archivo,
                                long duracion) {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        comprobante.setEstado(ComprobanteElectronico.EstadoComprobante.ACEPTADO);
        comprobante.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.ENVIADO);
        comprobante.setCodigoRespuesta(truncar(codigo(resultado, "0"), 30));
        comprobante.setMensajeRespuesta(mensaje(resultado, "Comprobante aceptado por el proveedor."));
        comprobante.setProximoIntento(null);
        comprobante.setFechaAceptacion(ahora);
        comprobante.setRechazoDatosCliente(false);
        guardarCdr(comprobante, resultado);
        comprobanteRepository.save(comprobante);

        registrarIntento(comprobante, intentos, ComprobanteElectronico.EstadoComprobante.ACEPTADO,
                comprobante.getCodigoRespuesta(), comprobante.getMensajeRespuesta(),
                ComprobanteIntento.TipoError.NINGUNO, duracion);

        if (ComprobanteElectronico.TipoComprobante.NOTA_CREDITO.equals(comprobante.getTipo())) {
            actualizarNotaCreditoInterna(comprobante);
        } else {
            encolarNotasCreditoEnEspera(comprobante);
        }

        comprobanteAlertaService.resolverAlertas(comprobante);
        auditar(comprobante, AuditoriaEvento.Accion.COMPROBANTE_ACEPTADO,
                "Comprobante " + comprobante.getNumeroCompleto() + " aceptado");
    }

    private void registrarReintento(ComprobanteElectronico comprobante, int intentos,
                                    ComprobanteIntento.TipoError tipoError, String codigo,
                                    String mensaje, ResultadoEnvioComprobante resultado,
                                    long duracion, boolean alertaConfiguracion) {
        boolean conexion = tipoError == ComprobanteIntento.TipoError.CONEXION;
        boolean configuracion = alertaConfiguracion;
        int minutos = configuracion
                ? parametroInt(CLAVE_REINTENTO_CONFIG, DEFECTO_REINTENTO_CONFIG)
                : parametroInt(CLAVE_REINTENTO, DEFECTO_REINTENTO);

        comprobante.setEstado(ComprobanteElectronico.EstadoComprobante.PENDIENTE);
        comprobante.setEstadoEnvio(conexion
                ? ComprobanteElectronico.EstadoEnvio.SIN_CONEXION
                : ComprobanteElectronico.EstadoEnvio.EN_COLA);
        comprobante.setCodigoRespuesta(truncar(codigo, 30));
        comprobante.setMensajeRespuesta(SaneadorErrores.sanear(mensaje));
        comprobante.setProximoIntento(LocalDateTime.now(ZONA).plusMinutes(Math.max(1, minutos)));
        comprobanteRepository.save(comprobante);

        registrarIntento(comprobante, intentos, resultado == null ? null : resultado.getEstado(),
                comprobante.getCodigoRespuesta(), comprobante.getMensajeRespuesta(),
                tipoError, duracion);

        if (configuracion) {
            comprobanteAlertaService.registrarErrorConfiguracion(comprobante, mensaje);
            auditar(comprobante, AuditoriaEvento.Accion.COMPROBANTE_ERROR_CONFIGURACION,
                    "Error de configuración al enviar " + comprobante.getNumeroCompleto());
        } else if (conexion) {
            auditar(comprobante, AuditoriaEvento.Accion.COMPROBANTE_SIN_CONEXION,
                    "Sin conexión al enviar el comprobante " + comprobante.getNumeroCompleto());
        } else {
            auditar(comprobante, AuditoriaEvento.Accion.COMPROBANTE_ERROR_ENVIO,
                    "Error temporal al enviar el comprobante " + comprobante.getNumeroCompleto());
        }
    }

    private void registrarIntento(ComprobanteElectronico comprobante, int numeroIntento,
                                  ComprobanteElectronico.EstadoComprobante resultado,
                                  String codigo, String mensaje,
                                  ComprobanteIntento.TipoError tipoError, long duracionMs) {
        intentoRepository.save(ComprobanteIntento.builder()
                .comprobante(comprobante)
                .numeroIntento(numeroIntento)
                .fechaIntento(LocalDateTime.now(ZONA))
                .resultado(resultado)
                .codigoRespuesta(truncar(codigo, 30))
                .mensaje(SaneadorErrores.sanear(mensaje))
                .tipoError(tipoError == null ? ComprobanteIntento.TipoError.DESCONOCIDO : tipoError)
                .duracionMs(duracionMs)
                .build());
    }

    private void guardarCdr(ComprobanteElectronico comprobante, ResultadoEnvioComprobante resultado) {
        if (resultado.getCdrContenido() != null && resultado.getCdrContenido().length > 0) {
            archivoRepository.findByComprobanteId(comprobante.getId()).ifPresent(archivo -> {
                archivo.setCdrContenido(resultado.getCdrContenido());
                archivoRepository.save(archivo);
            });
        }
    }

    private void actualizarNotaCreditoInterna(ComprobanteElectronico comprobante) {
        NotaCredito nota = comprobante.getNotaCredito();
        if (nota == null) {
            return;
        }
        nota.setPendienteEmisionElectronica(false);
        nota.setEstado("ACEPTADA");
        notaCreditoRepository.save(nota);
    }

    private void encolarNotasCreditoEnEspera(ComprobanteElectronico original) {
        List<ComprobanteElectronico> esperando = comprobanteRepository.buscarNotasCreditoEnEspera(
                original.getId(),
                ComprobanteElectronico.TipoComprobante.NOTA_CREDITO,
                ComprobanteElectronico.EstadoEnvio.SIN_ENVIAR);
        if (esperando.isEmpty()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        for (ComprobanteElectronico nota : esperando) {
            nota.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.EN_COLA);
            nota.setProximoIntento(ahora);
            nota.setMensajeRespuesta("El comprobante original fue aceptado; la nota de crédito quedó en cola.");
        }
        comprobanteRepository.saveAll(esperando);
    }

    private void auditar(ComprobanteElectronico comprobante, AuditoriaEvento.Accion accion,
                         String descripcion) {
        try {
            auditoriaRegistroService.registrar(accion, "COMPROBANTES", descripcion,
                    null, "estado=" + comprobante.getEstado()
                            + ", estadoEnvio=" + comprobante.getEstadoEnvio()
                            + ", codigo=" + comprobante.getCodigoRespuesta(),
                    "COMPROBANTE:" + comprobante.getId());
        } catch (RuntimeException e) {
            log.error("No se pudo auditar el comprobante {}: {}",
                    comprobante.getNumeroCompleto(), e.getMessage());
        }
    }

    private long duracionMs(long inicioNanos) {
        return Math.max(0L, (System.nanoTime() - inicioNanos) / 1_000_000L);
    }

    private String nombreArchivo(ComprobanteElectronico c) {
        return c.getEmisorRuc() + "-" + c.getTipo().getCodigoSunat() + "-"
                + c.getSerie() + "-" + c.getCorrelativo() + ".xml";
    }

    private String codigo(ResultadoEnvioComprobante resultado, String defecto) {
        return resultado.getCodigoRespuesta() == null || resultado.getCodigoRespuesta().isBlank()
                ? defecto : resultado.getCodigoRespuesta();
    }

    private String mensaje(ResultadoEnvioComprobante resultado, String defecto) {
        return resultado.getMensaje() == null || resultado.getMensaje().isBlank()
                ? defecto : SaneadorErrores.sanear(resultado.getMensaje());
    }

    private int parametroInt(String clave, int defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            log.warn("Valor inválido para '{}': {}. Se usa {} por defecto", clave, valor, defecto);
            return defecto;
        }
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() > maximo ? valor.substring(0, maximo) : valor;
    }
}
