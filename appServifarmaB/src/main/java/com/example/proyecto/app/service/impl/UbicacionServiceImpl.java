package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.UbicacionRequest;
import com.example.proyecto.app.dto.response.IntegridadUbicacionResponse;
import com.example.proyecto.app.dto.response.UbicacionResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Ubicacion;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.LoteUbicacionRepository;
import com.example.proyecto.app.repository.TrasladoUbicacionRepository;
import com.example.proyecto.app.repository.UbicacionRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.UbicacionService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UbicacionServiceImpl implements UbicacionService {

    private static final String MODULO = "UBICACIONES";

    private final UbicacionRepository ubicacionRepository;
    private final LoteUbicacionRepository loteUbicacionRepository;
    private final TrasladoUbicacionRepository trasladoUbicacionRepository;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    @Transactional
    public UbicacionResponse crear(UbicacionRequest request) {
        String codigo = normalizarCodigo(request.getCodigo());
        if (ubicacionRepository.existsByCodigoIgnoreCase(codigo)) {
            throw new DuplicadoException("Ya existe una ubicación con el código: " + codigo);
        }

        Ubicacion ubicacion = Ubicacion.builder()
                .codigo(codigo)
                .nombre(request.getNombre().trim())
                .tipo(request.getTipo())
                .descripcion(request.getDescripcion())
                .activa(request.getActiva() == null || request.getActiva())
                .esDefecto(Boolean.TRUE.equals(request.getEsDefecto()))
                .build();

        Ubicacion guardada = ubicacionRepository.save(ubicacion);
        if (Boolean.TRUE.equals(guardada.getEsDefecto())) {
            asignarComoDefecto(guardada);
        }

        auditar(AuditoriaEvento.Accion.UBICACION_CREADA,
                "Ubicación creada: " + guardada.getCodigo(),
                null, guardada.getCodigo(), guardada.getId());
        return toResponse(guardada, 0);
    }

    @Override
    @Transactional
    public UbicacionResponse actualizar(Integer id, UbicacionRequest request) {
        Ubicacion ubicacion = obtenerEntidad(id);
        String codigo = normalizarCodigo(request.getCodigo());
        if (!ubicacion.getCodigo().equalsIgnoreCase(codigo)
                && ubicacionRepository.existsByCodigoIgnoreCase(codigo)) {
            throw new DuplicadoException("Ya existe una ubicación con el código: " + codigo);
        }

        String anterior = descripcionEstado(ubicacion);
        ubicacion.setCodigo(codigo);
        ubicacion.setNombre(request.getNombre().trim());
        ubicacion.setTipo(request.getTipo());
        ubicacion.setDescripcion(request.getDescripcion());
        if (request.getActiva() != null) {
            if (!request.getActiva() && tieneStock(id)) {
                throw new BusinessException(
                        "No se puede desactivar la ubicación porque aún contiene stock.");
            }
            ubicacion.setActiva(request.getActiva());
        }
        ubicacion.setEsDefecto(Boolean.TRUE.equals(request.getEsDefecto()));

        Ubicacion guardada = ubicacionRepository.save(ubicacion);
        if (Boolean.TRUE.equals(guardada.getEsDefecto())) {
            asignarComoDefecto(guardada);
        }

        auditar(AuditoriaEvento.Accion.UBICACION_ACTUALIZADA,
                "Ubicación actualizada: " + guardada.getCodigo(),
                anterior, descripcionEstado(guardada), guardada.getId());
        return toResponse(guardada, saldo(guardada.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public UbicacionResponse obtenerPorId(Integer id) {
        Ubicacion ubicacion = obtenerEntidad(id);
        return toResponse(ubicacion, saldo(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UbicacionResponse> listar(Boolean activa, Ubicacion.TipoUbicacion tipo) {
        Specification<Ubicacion> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (activa != null) {
                predicates.add(cb.equal(root.get("activa"), activa));
            }
            if (tipo != null) {
                predicates.add(cb.equal(root.get("tipo"), tipo));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return ubicacionRepository.findAll(filtro,
                        org.springframework.data.domain.Sort.by("tipo").and(
                                org.springframework.data.domain.Sort.by("codigo")))
                .stream()
                .map(u -> toResponse(u, saldo(u.getId())))
                .toList();
    }

    @Override
    @Transactional
    public void desactivar(Integer id) {
        Ubicacion ubicacion = obtenerEntidad(id);
        if (Boolean.FALSE.equals(ubicacion.getActiva())) {
            return;
        }
        if (tieneStock(id)) {
            throw new BusinessException(
                    "No se puede desactivar la ubicación porque aún contiene stock.");
        }
        ubicacion.setActiva(false);
        ubicacion.setEsDefecto(false);
        ubicacionRepository.save(ubicacion);
        reasignarDefectoSiHaceFalta(ubicacion);
        auditar(AuditoriaEvento.Accion.UBICACION_DESACTIVADA,
                "Ubicación desactivada: " + ubicacion.getCodigo(),
                "activa", "inactiva", ubicacion.getId());
    }

    @Override
    @Transactional
    public void eliminar(Integer id) {
        Ubicacion ubicacion = obtenerEntidad(id);
        if (loteUbicacionRepository.existsByUbicacionId(id)) {
            throw new BusinessException(
                    "No se puede eliminar la ubicación porque tiene saldos de lotes asociados. "
                    + "Desactívela en su lugar.");
        }
        boolean usadaEnTraslados = trasladoUbicacionRepository.findAll(
                        (root, query, cb) -> cb.or(
                                cb.equal(root.get("origen").get("id"), id),
                                cb.equal(root.get("destino").get("id"), id)))
                .stream().findAny().isPresent();
        if (usadaEnTraslados) {
            throw new BusinessException(
                    "No se puede eliminar la ubicación porque tiene traslados registrados. "
                    + "Desactívela en su lugar.");
        }
        ubicacionRepository.delete(ubicacion);
        auditar(AuditoriaEvento.Accion.UBICACION_ELIMINADA,
                "Ubicación eliminada: " + ubicacion.getCodigo(),
                ubicacion.getCodigo(), null, id);
    }

    @Override
    @Transactional(readOnly = true)
    public Ubicacion obtenerPorDefecto(Ubicacion.TipoUbicacion tipo) {
        Optional<Ubicacion> defecto =
                ubicacionRepository.findFirstByTipoAndEsDefectoTrueAndActivaTrue(tipo);
        if (defecto.isPresent()) {
            return defecto.get();
        }
        List<Ubicacion> activas =
                ubicacionRepository.findByTipoAndActivaTrueOrderByCodigoAsc(tipo);
        if (activas.isEmpty()) {
            throw new ResourceNotFoundException(
                    "No existe una ubicación activa de tipo " + tipo
                    + ". Configure al menos una en el módulo de ubicaciones.");
        }
        return activas.get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntegridadUbicacionResponse> detectarInconsistencias() {
        List<IntegridadUbicacionResponse> resultado = new ArrayList<>();
        for (Object[] fila : loteUbicacionRepository.findInconsistencias()) {
            int stock = ((Number) fila[3]).intValue();
            int suma = ((Number) fila[4]).intValue();
            resultado.add(IntegridadUbicacionResponse.builder()
                    .loteId(((Number) fila[0]).intValue())
                    .loteNumero((String) fila[1])
                    .productoNombre((String) fila[2])
                    .stockTotal(stock)
                    .sumaUbicaciones(suma)
                    .diferencia(stock - suma)
                    .build());
        }
        return resultado;
    }

    // ============================================================
    // APOYO
    // ============================================================

    private Ubicacion obtenerEntidad(Integer id) {
        return ubicacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ubicación no encontrada con ID: " + id));
    }

    private void asignarComoDefecto(Ubicacion ubicacion) {
        for (Ubicacion otra : ubicacionRepository.findByTipoAndEsDefectoTrue(ubicacion.getTipo())) {
            if (!otra.getId().equals(ubicacion.getId()) && Boolean.TRUE.equals(otra.getEsDefecto())) {
                otra.setEsDefecto(false);
                ubicacionRepository.save(otra);
            }
        }
        if (!Boolean.TRUE.equals(ubicacion.getEsDefecto())) {
            ubicacion.setEsDefecto(true);
            ubicacionRepository.save(ubicacion);
        }
    }

    private void reasignarDefectoSiHaceFalta(Ubicacion desactivada) {
        long quedan = ubicacionRepository.countByTipoAndEsDefectoTrue(desactivada.getTipo());
        if (quedan > 0) {
            return;
        }
        List<Ubicacion> candidatas =
                ubicacionRepository.findByTipoAndActivaTrueOrderByCodigoAsc(desactivada.getTipo());
        if (!candidatas.isEmpty()) {
            Ubicacion nueva = candidatas.get(0);
            nueva.setEsDefecto(true);
            ubicacionRepository.save(nueva);
        }
    }

    private boolean tieneStock(Integer ubicacionId) {
        Integer total = loteUbicacionRepository.sumCantidadByUbicacionId(ubicacionId);
        return total != null && total > 0;
    }

    private int saldo(Integer ubicacionId) {
        Integer total = loteUbicacionRepository.sumCantidadByUbicacionId(ubicacionId);
        return total == null ? 0 : total;
    }

    private String normalizarCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new BusinessException("El código de la ubicación es obligatorio.");
        }
        return codigo.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private String descripcionEstado(Ubicacion ubicacion) {
        return ubicacion.getCodigo() + " (" + ubicacion.getTipo() + ", "
                + (Boolean.TRUE.equals(ubicacion.getActiva()) ? "activa" : "inactiva") + ")";
    }

    private void auditar(AuditoriaEvento.Accion accion, String descripcion,
                         String anterior, String nuevo, Integer id) {
        auditoriaRegistroService.registrar(accion, MODULO, descripcion,
                anterior, nuevo, String.valueOf(id));
    }

    private UbicacionResponse toResponse(Ubicacion ubicacion, int saldoTotal) {
        return UbicacionResponse.builder()
                .id(ubicacion.getId())
                .codigo(ubicacion.getCodigo())
                .nombre(ubicacion.getNombre())
                .tipo(ubicacion.getTipo())
                .descripcion(ubicacion.getDescripcion())
                .activa(ubicacion.getActiva())
                .esDefecto(ubicacion.getEsDefecto())
                .fechaCreacion(ubicacion.getFechaCreacion())
                .saldoTotal(saldoTotal)
                .build();
    }
}
