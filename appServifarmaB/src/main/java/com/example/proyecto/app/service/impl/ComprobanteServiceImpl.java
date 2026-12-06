package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.CorregirClienteComprobanteRequest;
import com.example.proyecto.app.dto.request.ReenviarComprobanteRequest;
import com.example.proyecto.app.dto.response.ComprobanteEstadosResponse;
import com.example.proyecto.app.dto.response.ComprobantePaginaResponse;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ComprobanteResumenResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.ComprobanteArchivo;
import com.example.proyecto.app.entity.ComprobanteDetalle;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.ComprobanteMapper;
import com.example.proyecto.app.repository.ComprobanteArchivoRepository;
import com.example.proyecto.app.repository.ComprobanteDetalleRepository;
import com.example.proyecto.app.repository.ComprobanteElectronicoRepository;
import com.example.proyecto.app.repository.ComprobanteIntentoRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ComprobanteEmisionService;
import com.example.proyecto.app.service.ComprobanteService;
import com.example.proyecto.app.util.ComprobantePdfGenerator;
import com.example.proyecto.app.util.FormatoComprobantePdf;
import com.itextpdf.text.DocumentException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ComprobanteServiceImpl implements ComprobanteService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final int TAMANO_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;

    private final ComprobanteElectronicoRepository comprobanteRepository;
    private final ComprobanteDetalleRepository detalleRepository;
    private final ComprobanteArchivoRepository archivoRepository;
    private final ComprobanteIntentoRepository intentoRepository;
    private final ComprobanteMapper comprobanteMapper;
    private final ComprobanteEmisionService comprobanteEmisionService;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    public ComprobanteResponse obtener(Long id) {
        ComprobanteElectronico comprobante = buscar(id);
        ComprobanteResponse response = comprobanteMapper.toResponse(comprobante);
        List<ComprobanteDetalle> detalles =
                detalleRepository.findByComprobanteIdOrderByItemAsc(id);
        response.setDetalles(detalles.stream()
                .map(comprobanteMapper::toDetalleResponse)
                .collect(Collectors.toList()));
        response.setHistorialIntentos(intentoRepository.findByComprobanteIdOrderByNumeroIntentoDesc(id)
                .stream()
                .map(comprobanteMapper::toIntentoResponse)
                .collect(Collectors.toList()));
        return response;
    }

    @Override
    public List<ComprobanteResumenResponse> listar() {
        return comprobanteRepository.findTop50ByOrderByIdDesc().stream()
                .map(comprobanteMapper::toResumen)
                .collect(Collectors.toList());
    }

    @Override
    public ComprobantePaginaResponse listar(String tipo, String serie, String estado, String estadoEnvio,
                                            LocalDateTime desde, LocalDateTime hasta, String cliente,
                                            String numero, int pagina, int tamano) {
        ComprobanteElectronico.TipoComprobante tipoFiltro = parsearTipo(tipo);
        ComprobanteElectronico.EstadoComprobante estadoFiltro = parsearEstado(estado);
        ComprobanteElectronico.EstadoEnvio envioFiltro = parsearEstadoEnvio(estadoEnvio);
        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? TAMANO_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);

        Specification<ComprobanteElectronico> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (tipoFiltro != null) {
                predicates.add(cb.equal(root.get("tipo"), tipoFiltro));
            }
            if (serie != null && !serie.isBlank()) {
                predicates.add(cb.like(cb.upper(root.get("serie")),
                        "%" + serie.trim().toUpperCase(Locale.ROOT) + "%"));
            }
            if (estadoFiltro != null) {
                predicates.add(cb.equal(root.get("estado"), estadoFiltro));
            }
            if (envioFiltro != null) {
                predicates.add(cb.equal(root.get("estadoEnvio"), envioFiltro));
            }
            if (desde != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("fechaEmision"), desde));
            }
            if (hasta != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("fechaEmision"), hasta));
            }
            if (cliente != null && !cliente.isBlank()) {
                String patron = "%" + cliente.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("clienteNombre")), patron),
                        cb.like(cb.lower(root.get("clienteNumeroDocumento")), patron)));
            }
            if (numero != null && !numero.isBlank()) {
                predicates.add(cb.like(cb.upper(root.get("numeroCompleto")),
                        "%" + numero.trim().toUpperCase(Locale.ROOT) + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ComprobanteElectronico> resultado = comprobanteRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro,
                        Sort.by(Sort.Direction.DESC, "fechaEmision")
                                .and(Sort.by(Sort.Direction.DESC, "id"))));

        return ComprobantePaginaResponse.builder()
                .contenido(resultado.getContent().stream()
                        .map(comprobanteMapper::toResumen)
                        .collect(Collectors.toList()))
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .build();
    }

    @Override
    public ComprobanteEstadosResponse resumen() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int horas = 24;
        return ComprobanteEstadosResponse.builder()
                .total(comprobanteRepository.count())
                .pendientes(comprobanteRepository.countByEstado(
                        ComprobanteElectronico.EstadoComprobante.PENDIENTE))
                .aceptados(comprobanteRepository.countByEstado(
                        ComprobanteElectronico.EstadoComprobante.ACEPTADO))
                .rechazados(comprobanteRepository.countByEstado(
                        ComprobanteElectronico.EstadoComprobante.RECHAZADO))
                .enCola(comprobanteRepository.countByEstadoEnvio(
                        ComprobanteElectronico.EstadoEnvio.EN_COLA))
                .enviados(comprobanteRepository.countByEstadoEnvio(
                        ComprobanteElectronico.EstadoEnvio.ENVIADO))
                .sinConexion(comprobanteRepository.countByEstadoEnvio(
                        ComprobanteElectronico.EstadoEnvio.SIN_CONEXION))
                .enProceso(comprobanteRepository.countByEstadoEnvio(
                        ComprobanteElectronico.EstadoEnvio.ENVIANDO))
                .pendientesAntiguos(comprobanteRepository.countByEstadoAndFechaEmisionBefore(
                        ComprobanteElectronico.EstadoComprobante.PENDIENTE,
                        ahora.minusHours(horas)))
                .build();
    }

    @Override
    public ComprobanteResponse obtenerPorVenta(Integer ventaId) {
        ComprobanteElectronico comprobante = comprobanteRepository
                .findFirstByVentaIdAndTipoInOrderByIdDesc(ventaId,
                        List.of(ComprobanteElectronico.TipoComprobante.BOLETA,
                                ComprobanteElectronico.TipoComprobante.FACTURA))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "La venta " + ventaId + " no tiene comprobante electrónico."));
        return obtener(comprobante.getId());
    }

    @Override
    public byte[] generarPdf(Long id, FormatoComprobantePdf formato) {
        ComprobanteElectronico comprobante = buscar(id);
        ComprobanteArchivo archivo = archivoRepository.findByComprobanteId(id).orElse(null);

        if (formato == FormatoComprobantePdf.A4 && archivo != null
                && archivo.getPdfContenido() != null && archivo.getPdfContenido().length > 0) {
            return archivo.getPdfContenido();
        }

        List<ComprobanteDetalle> detalles =
                detalleRepository.findByComprobanteIdOrderByItemAsc(id);
        FormatoComprobantePdf formatoFinal = formato == null ? FormatoComprobantePdf.A4 : formato;
        try {
            return ComprobantePdfGenerator.generar(comprobante, detalles, formatoFinal);
        } catch (DocumentException e) {
            throw new BusinessException(
                    "No se pudo generar el PDF del comprobante.", e);
        }
    }

    @Override
    public String obtenerXml(Long id) {
        ComprobanteArchivo archivo = archivoRepository.findByComprobanteId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El comprobante " + id + " no tiene archivos generados."));
        if (archivo.getXmlContenido() == null || archivo.getXmlContenido().isBlank()) {
            throw new ResourceNotFoundException("El comprobante " + id + " no tiene XML generado.");
        }
        return archivo.getXmlContenido();
    }

    @Override
    public byte[] obtenerCdr(Long id) {
        ComprobanteArchivo archivo = archivoRepository.findByComprobanteId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El comprobante " + id + " no tiene archivos generados."));
        if (archivo.getCdrContenido() == null || archivo.getCdrContenido().length == 0) {
            throw new ResourceNotFoundException(
                    "El comprobante " + id + " aún no tiene CDR del proveedor.");
        }
        return archivo.getCdrContenido();
    }

    @Override
    @Transactional
    public ComprobanteResponse reenviar(Long id, ReenviarComprobanteRequest request) {
        if (request == null || !Boolean.TRUE.equals(request.getConfirmado())) {
            throw new ParametroInvalidoException(
                    "Debe confirmar el reenvío manual del comprobante.");
        }
        ComprobanteElectronico comprobante = comprobanteRepository.buscarParaActualizar(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comprobante no encontrado con ID: " + id));

        if (comprobante.getEstado() == ComprobanteElectronico.EstadoComprobante.ACEPTADO) {
            throw new BusinessException("El comprobante ya fue aceptado; no requiere reenvío.");
        }
        if (comprobante.getEstado() == ComprobanteElectronico.EstadoComprobante.RECHAZADO) {
            throw new BusinessException(
                    "El comprobante está rechazado. Corrija los datos del cliente y regenere el XML.");
        }
        if (comprobante.getEstadoEnvio() == ComprobanteElectronico.EstadoEnvio.ENVIANDO) {
            throw new BusinessException(
                    "El comprobante se está enviando en este momento. Espere a que termine el intento.");
        }
        if (ComprobanteElectronico.TipoComprobante.NOTA_CREDITO.equals(comprobante.getTipo())
                && (comprobante.getComprobanteReferencia() == null
                || comprobante.getComprobanteReferencia().getEstado()
                != ComprobanteElectronico.EstadoComprobante.ACEPTADO)) {
            throw new BusinessException(
                    "La nota de crédito no puede reenviarse hasta que el comprobante original sea aceptado.");
        }

        comprobante.setEstado(ComprobanteElectronico.EstadoComprobante.PENDIENTE);
        comprobante.setEstadoEnvio(ComprobanteElectronico.EstadoEnvio.EN_COLA);
        comprobante.setProximoIntento(LocalDateTime.now(ZONA));
        comprobante.setCodigoRespuesta(null);
        comprobante.setMensajeRespuesta("Reenvío manual encolado por el administrador.");
        comprobanteRepository.save(comprobante);

        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_REENVIO_MANUAL, "COMPROBANTES",
                    "Reenvío manual del comprobante " + comprobante.getNumeroCompleto(),
                    "estado=" + comprobante.getEstado() + ", estadoEnvio=ENVIADO",
                    "estadoEnvio=EN_COLA, motivo=" + texto(request.getMotivo()),
                    "COMPROBANTE:" + comprobante.getId());
        } catch (RuntimeException ignored) {
            // La auditoría no debe impedir el reenvío solicitado.
        }
        return obtener(id);
    }

    @Override
    @Transactional
    public ComprobanteResponse corregirCliente(Long id, CorregirClienteComprobanteRequest request) {
        return comprobanteEmisionService.corregirCliente(id, request);
    }

    private ComprobanteElectronico buscar(Long id) {
        return comprobanteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Comprobante no encontrado con ID: " + id));
    }

    private ComprobanteElectronico.TipoComprobante parsearTipo(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        for (ComprobanteElectronico.TipoComprobante tipo
                : ComprobanteElectronico.TipoComprobante.values()) {
            if (tipo.name().equals(normalizado) || tipo.getCodigoSunat().equals(normalizado)) {
                return tipo;
            }
        }
        throw new ParametroInvalidoException("Tipo de comprobante no válido: " + valor);
    }

    private ComprobanteElectronico.EstadoComprobante parsearEstado(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return ComprobanteElectronico.EstadoComprobante.valueOf(
                    valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ParametroInvalidoException(
                    "Estado de comprobante no válido: " + valor + ". Use PENDIENTE, ACEPTADO o RECHAZADO.");
        }
    }

    private ComprobanteElectronico.EstadoEnvio parsearEstadoEnvio(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return ComprobanteElectronico.EstadoEnvio.valueOf(
                    valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ParametroInvalidoException(
                    "Estado de envío no válido: " + valor
                            + ". Use SIN_ENVIAR, EN_COLA, ENVIANDO, SIN_CONEXION o ENVIADO.");
        }
    }

    private String texto(String valor) {
        return valor == null || valor.isBlank() ? "-" : valor.trim();
    }
}
