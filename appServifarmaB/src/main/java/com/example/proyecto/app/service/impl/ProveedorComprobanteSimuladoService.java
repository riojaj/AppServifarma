package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.ResultadoConsultaComprobante;
import com.example.proyecto.app.dto.response.ResultadoEnvioComprobante;
import com.example.proyecto.app.dto.response.ResultadoPruebaConexionComprobante;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.ComprobanteIntento;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ProveedorComprobanteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Proveedor simulado de comprobantes (RF33).
 *
 * <p>No se comunica con SUNAT, OSE ni PSE. El resultado se controla con el
 * parámetro {@code comprobante_simulacion_resultado}: ACEPTAR, RECHAZAR,
 * RECHAZAR_CLIENTE, SIN_CONEXION, ERROR_AUTENTICACION o ERROR_CONFIGURACION.
 * El CDR generado es ficticio y está marcado como SIMULADO.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProveedorComprobanteSimuladoService implements ProveedorComprobanteService {

    private static final String CLAVE_SIMULACION = "comprobante_simulacion_resultado";
    private static final String ACEPTAR = "ACEPTAR";
    private static final String RECHAZAR = "RECHAZAR";
    private static final String RECHAZAR_CLIENTE = "RECHAZAR_CLIENTE";
    private static final String SIN_CONEXION = "SIN_CONEXION";
    private static final String ERROR_AUTENTICACION = "ERROR_AUTENTICACION";
    private static final String ERROR_CONFIGURACION = "ERROR_CONFIGURACION";

    private final ParametroSistemaService parametroSistemaService;

    @Override
    public String getNombre() {
        return "SIMULADO";
    }

    @Override
    public ResultadoEnvioComprobante enviar(String xml, String nombreArchivo,
                                            int timeoutConexionSegundos, int timeoutLecturaSegundos) {
        String escenario = escenarioConfigurado();
        log.info("Proveedor SIMULADO procesando {} con escenario {} (timeouts {}s/{}s)",
                nombreArchivo, escenario, timeoutConexionSegundos, timeoutLecturaSegundos);
        return switch (escenario) {
            case RECHAZAR -> rechazo(nombreArchivo, false,
                    "SIM-RECHAZO", "Comprobante RECHAZADO por el proveedor simulado (sin validez fiscal).");
            case RECHAZAR_CLIENTE -> rechazo(nombreArchivo, true,
                    "SIM-RECHAZO-DATOS",
                    "Comprobante RECHAZADO por datos del cliente. Corrija el documento y reenvíe.");
            case SIN_CONEXION -> ResultadoEnvioComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                    .sinConexion(true)
                    .codigoRespuesta("SIM-SIN-CONEXION")
                    .mensaje("Sin conexión con el proveedor simulado. Se reintentará más adelante.")
                    .tipoError(ComprobanteIntento.TipoError.CONEXION)
                    .build();
            case ERROR_AUTENTICACION -> ResultadoEnvioComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                    .sinConexion(false)
                    .codigoRespuesta("SIM-AUTH")
                    .mensaje("Credenciales SOL/OSE rechazadas por el proveedor simulado.")
                    .tipoError(ComprobanteIntento.TipoError.AUTENTICACION)
                    .build();
            case ERROR_CONFIGURACION -> ResultadoEnvioComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                    .sinConexion(false)
                    .codigoRespuesta("SIM-CONFIG")
                    .mensaje("Configuración incompleta del proveedor simulado.")
                    .tipoError(ComprobanteIntento.TipoError.CONFIGURACION)
                    .build();
            default -> ResultadoEnvioComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.ACEPTADO)
                    .sinConexion(false)
                    .codigoRespuesta("SIM-0")
                    .mensaje("Comprobante ACEPTADO por el proveedor simulado (sin validez fiscal).")
                    .cdrContenido(cdrFicticio(nombreArchivo, "ACEPTADO").getBytes(StandardCharsets.UTF_8))
                    .cdrNombre(nombreCdr(nombreArchivo))
                    .tipoError(ComprobanteIntento.TipoError.NINGUNO)
                    .build();
        };
    }

    @Override
    public ResultadoConsultaComprobante consultar(String nombreArchivo) {
        String escenario = escenarioConfigurado();
        if (SIN_CONEXION.equals(escenario) || ERROR_AUTENTICACION.equals(escenario)
                || ERROR_CONFIGURACION.equals(escenario)) {
            return ResultadoConsultaComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.PENDIENTE)
                    .estadoEnvio(ComprobanteElectronico.EstadoEnvio.SIN_CONEXION)
                    .codigoRespuesta("SIM-SIN-CONEXION")
                    .mensaje("No fue posible consultar el estado en el proveedor simulado.")
                    .build();
        }
        if (RECHAZAR.equals(escenario) || RECHAZAR_CLIENTE.equals(escenario)) {
            return ResultadoConsultaComprobante.builder()
                    .estado(ComprobanteElectronico.EstadoComprobante.RECHAZADO)
                    .estadoEnvio(ComprobanteElectronico.EstadoEnvio.ENVIADO)
                    .codigoRespuesta(RECHAZAR_CLIENTE.equals(escenario) ? "SIM-RECHAZO-DATOS" : "SIM-RECHAZO")
                    .mensaje("Comprobante RECHAZADO por el proveedor simulado.")
                    .cdrContenido(cdrFicticio(nombreArchivo, "RECHAZADO").getBytes(StandardCharsets.UTF_8))
                    .cdrNombre(nombreCdr(nombreArchivo))
                    .build();
        }
        return ResultadoConsultaComprobante.builder()
                .estado(ComprobanteElectronico.EstadoComprobante.ACEPTADO)
                .estadoEnvio(ComprobanteElectronico.EstadoEnvio.ENVIADO)
                .codigoRespuesta("SIM-0")
                .mensaje("Comprobante ACEPTADO por el proveedor simulado.")
                .cdrContenido(cdrFicticio(nombreArchivo, "ACEPTADO").getBytes(StandardCharsets.UTF_8))
                .cdrNombre(nombreCdr(nombreArchivo))
                .build();
    }

    @Override
    public ResultadoPruebaConexionComprobante probarConexion() {
        String escenario = escenarioConfigurado();
        boolean exitoso = !SIN_CONEXION.equals(escenario)
                && !ERROR_AUTENTICACION.equals(escenario)
                && !ERROR_CONFIGURACION.equals(escenario);
        return ResultadoPruebaConexionComprobante.builder()
                .exitoso(exitoso)
                .proveedor(getNombre())
                .mensaje(exitoso
                        ? "Conexión simulada correcta. El proveedor responderá con el escenario "
                                + escenario + "."
                        : "La prueba simulada falló con el escenario " + escenario
                                + ". Revise la configuración.")
                .fechaPrueba(LocalDateTime.now())
                .build();
    }

    private ResultadoEnvioComprobante rechazo(String nombreArchivo, boolean datosCliente,
                                               String codigo, String mensaje) {
        return ResultadoEnvioComprobante.builder()
                .estado(ComprobanteElectronico.EstadoComprobante.RECHAZADO)
                .sinConexion(false)
                .codigoRespuesta(codigo)
                .mensaje(mensaje)
                .cdrContenido(cdrFicticio(nombreArchivo, "RECHAZADO").getBytes(StandardCharsets.UTF_8))
                .cdrNombre(nombreCdr(nombreArchivo))
                .tipoError(ComprobanteIntento.TipoError.VALIDACION)
                .rechazoDatosCliente(datosCliente)
                .build();
    }

    private String escenarioConfigurado() {
        String valor = parametroSistemaService.obtenerValorPorClave(CLAVE_SIMULACION);
        if (valor == null || valor.isBlank()) {
            return ACEPTAR;
        }
        String normalizado = valor.trim().toUpperCase();
        return switch (normalizado) {
            case RECHAZAR, RECHAZAR_CLIENTE, SIN_CONEXION, ERROR_AUTENTICACION, ERROR_CONFIGURACION ->
                    normalizado;
            default -> ACEPTAR;
        };
    }

    private String nombreCdr(String nombreArchivo) {
        String base = nombreArchivo == null ? "comprobante" : nombreArchivo;
        int punto = base.lastIndexOf('.');
        String sinExtension = punto > 0 ? base.substring(0, punto) : base;
        return "R-" + sinExtension + ".xml";
    }

    private String cdrFicticio(String nombreArchivo, String estado) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<ApplicationResponse xmlns=\"urn:oasis:names:specification:ubl:schema:xsd:ApplicationResponse-2\">\n"
                + "  <!-- CDR SIMULADO - SIN VALIDEZ FISCAL - " + LocalDateTime.now() + " -->\n"
                + "  <cbc:ID xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\">"
                + escapado(nombreArchivo) + "</cbc:ID>\n"
                + "  <cac:DocumentResponse xmlns:cac=\"urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2\">\n"
                + "    <cac:Response>\n"
                + "      <cbc:ResponseCode xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\">"
                + ("ACEPTADO".equals(estado) ? "0" : "99") + "</cbc:ResponseCode>\n"
                + "      <cbc:Description xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\">"
                + "SIMULADO - " + estado + " - SIN VALIDEZ FISCAL</cbc:Description>\n"
                + "    </cac:Response>\n"
                + "  </cac:DocumentResponse>\n"
                + "</ApplicationResponse>\n";
    }

    private String escapado(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
