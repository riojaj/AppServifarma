package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.UbicacionCantidad;
import com.example.proyecto.app.dto.response.LoteUbicacionResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.LoteUbicacion;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.TrasladoUbicacion;
import com.example.proyecto.app.entity.Ubicacion;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.exception.StockInsuficienteException;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.LoteUbicacionRepository;
import com.example.proyecto.app.repository.TransferenciaStockRepository;
import com.example.proyecto.app.repository.TrasladoUbicacionRepository;
import com.example.proyecto.app.repository.UbicacionRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoteStockServiceImpl implements LoteStockService {

    private static final String MODULO = "UBICACIONES";

    static final String CLAVE_PRIORIDAD_INGRESO = "ubicacion_prioridad_ingreso";
    static final String CLAVE_PRIORIDAD_PICKING = "ubicacion_prioridad_picking";
    static final String PRIORIDAD_INGRESO_DEFECTO = "ALMACEN,VITRINA,ESTANTE,REFRIGERADO";
    static final String PRIORIDAD_PICKING_DEFECTO = "VITRINA,ESTANTE,ALMACEN,REFRIGERADO";

    private final LoteRepository loteRepository;
    private final UbicacionRepository ubicacionRepository;
    private final LoteUbicacionRepository loteUbicacionRepository;
    private final TrasladoUbicacionRepository trasladoUbicacionRepository;
    private final TransferenciaStockRepository transferenciaStockRepository;
    private final ParametroSistemaService parametroSistemaService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;

    // ============================================================
    // INGRESO / SALIDA
    // ============================================================

    @Override
    @Transactional
    public Ubicacion resolverUbicacionIngreso(Producto producto, Integer ubicacionId) {
        if (ubicacionId != null) {
            Ubicacion ubicacion = ubicacionRepository.findById(ubicacionId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Ubicación no encontrada con ID: " + ubicacionId));
            if (!Boolean.TRUE.equals(ubicacion.getActiva())) {
                throw new ParametroInvalidoException(
                        "La ubicación '" + ubicacion.getCodigo() + "' está inactiva.");
            }
            validarCadenaFrio(producto, ubicacion);
            return ubicacion;
        }

        if (esCadenaFrio(producto)) {
            Ubicacion refrigerado = buscarActiva(Ubicacion.TipoUbicacion.REFRIGERADO);
            if (refrigerado == null) {
                throw new ResourceNotFoundException(
                        "El producto requiere cadena de frío y no hay una ubicación REFRIGERADO "
                        + "activa configurada.");
            }
            return refrigerado;
        }

        for (Ubicacion.TipoUbicacion tipo : prioridad(
                CLAVE_PRIORIDAD_INGRESO, PRIORIDAD_INGRESO_DEFECTO)) {
            Ubicacion ubicacion = buscarActiva(tipo);
            if (ubicacion != null) {
                return ubicacion;
            }
        }
        throw new ResourceNotFoundException(
                "No hay ubicaciones activas configuradas para registrar el ingreso.");
    }

    @Override
    @Transactional
    public void ingresar(Integer loteId, Integer ubicacionId, int cantidad, String motivo) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad a ingresar debe ser mayor a cero.");
        }
        Lote lote = bloquearLote(loteId);
        Ubicacion ubicacion = resolverUbicacionIngreso(lote.getProducto(), ubicacionId);

        LoteUbicacion saldo = obtenerOCrear(lote, ubicacion);
        saldo.setCantidad((saldo.getCantidad() == null ? 0 : saldo.getCantidad()) + cantidad);
        loteUbicacionRepository.save(saldo);

        lote.setCantidad(lote.getCantidad() + cantidad);
        if (lote.getEstado() == Lote.EstadoLote.agotado) {
            lote.setEstado(Lote.EstadoLote.activo);
        }
        loteRepository.save(lote);
        log.debug("Ingreso RF36: lote {} +{} en ubicación {} ({})",
                loteId, cantidad, ubicacion.getCodigo(), motivo);
    }

    @Override
    @Transactional
    public void retirar(Integer loteId, Integer ubicacionId, int cantidad, String motivo) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad a retirar debe ser mayor a cero.");
        }
        Lote lote = bloquearLote(loteId);
        LoteUbicacion saldo = loteUbicacionRepository
                .findByLoteIdAndUbicacionId(loteId, ubicacionId)
                .orElseThrow(() -> new StockInsuficienteException(
                        "El lote " + lote.getLote() + " no tiene stock en la ubicación indicada."));
        int disponible = saldo.getCantidad() == null ? 0 : saldo.getCantidad();
        if (disponible < cantidad) {
            throw new StockInsuficienteException(
                    "Stock insuficiente en la ubicación " + saldo.getUbicacion().getCodigo()
                    + ": disponible " + disponible + ", solicitado " + cantidad + ".");
        }

        descontarSaldo(saldo, cantidad);
        int nuevoTotal = lote.getCantidad() - cantidad;
        if (nuevoTotal < 0) {
            throw new StockInsuficienteException(
                    "El stock total del lote no puede quedar negativo.");
        }
        lote.setCantidad(nuevoTotal);
        if (nuevoTotal == 0 && lote.getEstado() == Lote.EstadoLote.activo) {
            lote.setEstado(Lote.EstadoLote.agotado);
        }
        loteRepository.save(lote);
    }

    @Override
    @Transactional
    public void retirarDesdeDisponibles(Integer loteId, int cantidad, String motivo) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad a retirar debe ser mayor a cero.");
        }
        Lote lote = bloquearLote(loteId);
        if (lote.getCantidad() == null || lote.getCantidad() < cantidad) {
            throw new StockInsuficienteException(
                    "Stock insuficiente en el lote " + lote.getLote() + ": disponible "
                    + lote.getCantidad() + ", solicitado " + cantidad + ".");
        }

        // Salvaguarda para lotes previos a RF36 sin desglose por ubicación.
        if (loteUbicacionRepository.findByLoteId(loteId).isEmpty()) {
            Ubicacion porDefecto = resolverUbicacionIngreso(lote.getProducto(), null);
            loteUbicacionRepository.save(LoteUbicacion.builder()
                    .lote(lote)
                    .ubicacion(porDefecto)
                    .cantidad(lote.getCantidad())
                    .build());
        }

        int restante = cantidad;
        for (LoteUbicacion saldo : ubicacionesConSaldoPorPrioridad(loteId)) {
            if (restante == 0) {
                break;
            }
            int disponible = saldo.getCantidad() == null ? 0 : saldo.getCantidad();
            int tomar = Math.min(disponible, restante);
            if (tomar <= 0) {
                continue;
            }
            descontarSaldo(saldo, tomar);
            restante -= tomar;
        }
        if (restante > 0) {
            throw new StockInsuficienteException(
                    "No hay saldo por ubicación suficiente para retirar " + cantidad
                    + " unidad(es) del lote " + lote.getLote() + ".");
        }

        int nuevoTotal = lote.getCantidad() - cantidad;
        lote.setCantidad(nuevoTotal);
        if (nuevoTotal == 0 && lote.getEstado() == Lote.EstadoLote.activo) {
            lote.setEstado(Lote.EstadoLote.agotado);
        }
        loteRepository.save(lote);
    }

    // ============================================================
    // TRASLADOS / REDISTRIBUCIÓN
    // ============================================================

    @Override
    @Transactional
    public void trasladar(Integer loteId, Integer origenId, Integer destinoId,
                          int cantidad, String motivo) {
        trasladarInterno(loteId, origenId, destinoId, cantidad, motivo, null);
    }

    @Override
    @Transactional
    public void trasladar(Integer loteId, Integer origenId, Integer destinoId,
                          int cantidad, String motivo, Integer transferenciaId) {
        trasladarInterno(loteId, origenId, destinoId, cantidad, motivo, transferenciaId);
    }

    private void trasladarInterno(Integer loteId, Integer origenId, Integer destinoId,
                                  int cantidad, String motivo, Integer transferenciaId) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad a trasladar debe ser mayor a cero.");
        }
        if (origenId.equals(destinoId)) {
            throw new ParametroInvalidoException(
                    "La ubicación de origen y destino no pueden ser la misma.");
        }
        Lote lote = bloquearLote(loteId);
        Ubicacion origen = obtenerActiva(origenId);
        Ubicacion destino = obtenerActiva(destinoId);
        validarCadenaFrio(lote.getProducto(), destino);

        LoteUbicacion saldoOrigen = loteUbicacionRepository
                .findByLoteIdAndUbicacionId(loteId, origenId)
                .orElseThrow(() -> new StockInsuficienteException(
                        "El lote no tiene stock en la ubicación de origen."));
        if (saldoOrigen.getCantidad() < cantidad) {
            throw new StockInsuficienteException(
                    "Stock insuficiente en " + origen.getCodigo() + ": disponible "
                    + saldoOrigen.getCantidad() + ", solicitado " + cantidad + ".");
        }

        descontarSaldo(saldoOrigen, cantidad);
        LoteUbicacion saldoDestino = obtenerOCrear(lote, destino);
        saldoDestino.setCantidad((saldoDestino.getCantidad() == null ? 0 : saldoDestino.getCantidad()) + cantidad);
        loteUbicacionRepository.save(saldoDestino);

        TrasladoUbicacion traslado = TrasladoUbicacion.builder()
                .lote(lote)
                .origen(origen)
                .destino(destino)
                .cantidad(cantidad)
                .usuario(securityUtils.getUsuarioAutenticado())
                .motivo(motivo)
                .transferencia(transferenciaId == null ? null
                        : transferenciaStockRepository.getReferenceById(transferenciaId))
                .build();
        trasladoUbicacionRepository.save(traslado);

        auditar(AuditoriaEvento.Accion.TRASLADO_UBICACION,
                "Traslado de " + cantidad + " unidad(es) del lote " + lote.getLote()
                + " de " + origen.getCodigo() + " a " + destino.getCodigo(),
                origen.getCodigo(), destino.getCodigo(), lote.getId());
    }

    @Override
    @Transactional
    public void redistribuir(Integer loteId, List<UbicacionCantidad> distribucion, String motivo) {
        if (distribucion == null || distribucion.isEmpty()) {
            throw new ParametroInvalidoException("Debe indicar la distribución de ubicaciones.");
        }
        Lote lote = bloquearLote(loteId);

        Map<Integer, Integer> objetivo = new LinkedHashMap<>();
        int suma = 0;
        for (UbicacionCantidad item : distribucion) {
            if (item.getCantidad() == null || item.getCantidad() < 0) {
                throw new ParametroInvalidoException(
                        "Las cantidades de la distribución no pueden ser negativas.");
            }
            Ubicacion ubicacion = obtenerActiva(item.getUbicacionId());
            validarCadenaFrio(lote.getProducto(), ubicacion);
            objetivo.merge(ubicacion.getId(), item.getCantidad(), Integer::sum);
            suma += item.getCantidad();
        }

        if (suma != lote.getCantidad()) {
            throw new ParametroInvalidoException(
                    "La suma de la distribución (" + suma
                    + ") debe coincidir con el stock total del lote (" + lote.getCantidad() + ").");
        }

        List<LoteUbicacion> actuales = loteUbicacionRepository.findByLoteId(loteId);
        String anterior = resumenDistribucion(actuales);

        Map<Integer, LoteUbicacion> porUbicacion = new LinkedHashMap<>();
        for (LoteUbicacion actual : actuales) {
            porUbicacion.put(actual.getUbicacion().getId(), actual);
        }

        for (Map.Entry<Integer, Integer> entry : objetivo.entrySet()) {
            LoteUbicacion fila = porUbicacion.remove(entry.getKey());
            if (entry.getValue() == 0) {
                if (fila != null) {
                    loteUbicacionRepository.delete(fila);
                }
                continue;
            }
            if (fila == null) {
                Ubicacion ubicacion = obtenerActiva(entry.getKey());
                fila = LoteUbicacion.builder()
                        .lote(lote)
                        .ubicacion(ubicacion)
                        .cantidad(entry.getValue())
                        .build();
            } else {
                fila.setCantidad(entry.getValue());
            }
            loteUbicacionRepository.save(fila);
        }

        for (LoteUbicacion sobrante : porUbicacion.values()) {
            loteUbicacionRepository.delete(sobrante);
        }

        auditar(AuditoriaEvento.Accion.REDISTRIBUCION_UBICACION,
                "Redistribución del lote " + lote.getLote() + " (" + motivo + ")",
                anterior, resumenDistribucion(loteUbicacionRepository.findByLoteId(loteId)),
                lote.getId());
    }

    // ============================================================
    // SALVAGUARDA / CONSULTA
    // ============================================================

    @Override
    @Transactional
    public void asegurarSaldoInicial(Integer loteId) {
        Lote lote = bloquearLote(loteId);
        if (lote.getCantidad() == null || lote.getCantidad() <= 0) {
            return;
        }
        if (!loteUbicacionRepository.findByLoteId(loteId).isEmpty()) {
            return;
        }
        Ubicacion ubicacion = resolverUbicacionIngreso(lote.getProducto(), null);
        LoteUbicacion saldo = LoteUbicacion.builder()
                .lote(lote)
                .ubicacion(ubicacion)
                .cantidad(lote.getCantidad())
                .build();
        loteUbicacionRepository.save(saldo);
        log.info("RF36: saldo inicial del lote {} ({}) asignado a ubicación {}",
                lote.getId(), lote.getLote(), ubicacion.getCodigo());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoteUbicacionResponse> obtenerDistribucion(Integer loteId) {
        List<LoteUbicacion> filas = loteUbicacionRepository.findDistribucionPorLote(loteId);
        List<LoteUbicacionResponse> respuesta = new ArrayList<>();
        for (LoteUbicacion fila : filas) {
            respuesta.add(LoteUbicacionResponse.builder()
                    .id(fila.getId())
                    .loteId(fila.getLote().getId())
                    .loteNumero(fila.getLote().getLote())
                    .ubicacionId(fila.getUbicacion().getId())
                    .ubicacionCodigo(fila.getUbicacion().getCodigo())
                    .ubicacionNombre(fila.getUbicacion().getNombre())
                    .ubicacionTipo(fila.getUbicacion().getTipo())
                    .cantidad(fila.getCantidad())
                    .build());
        }
        return respuesta;
    }

    /**
     * Ubicaciones de un lote con saldo, ordenadas según la prioridad de picking
     * configurada (vitrina/estante antes que almacén). Usado por PickingService.
     */
    @Transactional(readOnly = true)
    public List<LoteUbicacion> ubicacionesConSaldoPorPrioridad(Integer loteId) {
        List<Ubicacion.TipoUbicacion> orden = prioridad(
                CLAVE_PRIORIDAD_PICKING, PRIORIDAD_PICKING_DEFECTO);
        List<LoteUbicacion> filas =
                loteUbicacionRepository.findByLoteIdAndCantidadGreaterThan(loteId, 0);
        Comparator<LoteUbicacion> porCantidadDesc = Comparator.comparingInt(
                (LoteUbicacion f) -> f.getCantidad() == null ? 0 : f.getCantidad()).reversed();
        Comparator<LoteUbicacion> porCodigo = Comparator.comparing(
                f -> f.getUbicacion().getCodigo(), Comparator.nullsLast(String::compareTo));
        filas.sort(Comparator.comparingInt((LoteUbicacion f) -> {
            int indice = orden.indexOf(f.getUbicacion().getTipo());
            return indice < 0 ? Integer.MAX_VALUE : indice;
        }).thenComparing(porCantidadDesc).thenComparing(porCodigo));
        return filas;
    }

    // ============================================================
    // APOYO
    // ============================================================

    private Lote bloquearLote(Integer loteId) {
        return loteRepository.findByIdForUpdate(loteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lote no encontrado con ID: " + loteId));
    }

    private Ubicacion obtenerActiva(Integer ubicacionId) {
        Ubicacion ubicacion = ubicacionRepository.findById(ubicacionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ubicación no encontrada con ID: " + ubicacionId));
        if (!Boolean.TRUE.equals(ubicacion.getActiva())) {
            throw new ParametroInvalidoException(
                    "La ubicación '" + ubicacion.getCodigo() + "' está inactiva.");
        }
        return ubicacion;
    }

    private LoteUbicacion obtenerOCrear(Lote lote, Ubicacion ubicacion) {
        return loteUbicacionRepository
                .findByLoteIdAndUbicacionId(lote.getId(), ubicacion.getId())
                .orElseGet(() -> LoteUbicacion.builder()
                        .lote(lote)
                        .ubicacion(ubicacion)
                        .cantidad(0)
                        .build());
    }

    private void descontarSaldo(LoteUbicacion saldo, int cantidad) {
        int actual = saldo.getCantidad() == null ? 0 : saldo.getCantidad();
        int nuevo = actual - cantidad;
        if (nuevo <= 0) {
            loteUbicacionRepository.delete(saldo);
        } else {
            saldo.setCantidad(nuevo);
            loteUbicacionRepository.save(saldo);
        }
    }

    private Ubicacion buscarActiva(Ubicacion.TipoUbicacion tipo) {
        return ubicacionRepository.findFirstByTipoAndEsDefectoTrueAndActivaTrue(tipo)
                .orElseGet(() -> {
                    List<Ubicacion> activas =
                            ubicacionRepository.findByTipoAndActivaTrueOrderByCodigoAsc(tipo);
                    return activas.isEmpty() ? null : activas.get(0);
                });
    }

    private boolean esCadenaFrio(Producto producto) {
        return producto != null && Boolean.TRUE.equals(producto.getRequiereCadenaFrio());
    }

    private void validarCadenaFrio(Producto producto, Ubicacion ubicacion) {
        if (esCadenaFrio(producto) && ubicacion.getTipo() != Ubicacion.TipoUbicacion.REFRIGERADO) {
            throw new ParametroInvalidoException(
                    "El producto '" + producto.getNombre() + "' requiere cadena de frío: "
                    + "solo puede almacenarse en ubicaciones de tipo REFRIGERADO.");
        }
    }

    private List<Ubicacion.TipoUbicacion> prioridad(String clave, String porDefecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            valor = porDefecto;
        }
        List<Ubicacion.TipoUbicacion> tipos = new ArrayList<>();
        for (String parte : valor.split(",")) {
            String limpio = parte.trim().toUpperCase(Locale.ROOT);
            if (limpio.isEmpty()) {
                continue;
            }
            try {
                Ubicacion.TipoUbicacion tipo = Ubicacion.TipoUbicacion.valueOf(limpio);
                if (!tipos.contains(tipo)) {
                    tipos.add(tipo);
                }
            } catch (IllegalArgumentException e) {
                log.warn("Tipo de ubicación inválido en '{}': {}", clave, limpio);
            }
        }
        if (tipos.isEmpty()) {
            for (String parte : porDefecto.split(",")) {
                tipos.add(Ubicacion.TipoUbicacion.valueOf(parte.trim()));
            }
        }
        return tipos;
    }

    private String resumenDistribucion(List<LoteUbicacion> filas) {
        StringBuilder sb = new StringBuilder();
        for (LoteUbicacion fila : filas) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(fila.getUbicacion().getCodigo()).append("=").append(fila.getCantidad());
        }
        return sb.length() == 0 ? "sin ubicaciones" : sb.toString();
    }

    private void auditar(AuditoriaEvento.Accion accion, String descripcion,
                         String anterior, String nuevo, Integer loteId) {
        auditoriaRegistroService.registrar(accion, MODULO, descripcion,
                anterior, nuevo, String.valueOf(loteId));
    }
}
