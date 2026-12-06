package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.repository.ComprobanteElectronicoRepository;
import com.example.proyecto.app.service.ComprobanteEnvioService;
import com.example.proyecto.app.service.ParametroSistemaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Orquesta el lote de envío de comprobantes sin abrir una transacción larga
 * alrededor de la llamada al proveedor (RF33, parte 2).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ComprobanteEnvioServiceImpl implements ComprobanteEnvioService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String CLAVE_LOTE = "comprobante_lote_reenvio";
    private static final int LOTE_DEFECTO = 20;
    private static final int LOTE_MAXIMO = 100;

    private final ComprobanteElectronicoRepository comprobanteRepository;
    private final ComprobanteEnvioWorker worker;
    private final ParametroSistemaService parametroSistemaService;

    @Override
    public void enviar(Long comprobanteId) {
        worker.procesar(comprobanteId);
    }

    @Override
    public int procesarPendientes(int limite) {
        try {
            worker.recuperarEstancados();
        } catch (RuntimeException e) {
            log.error("No se pudieron recuperar los comprobantes estancados", e);
        }

        int maximo = resolverLimite(limite);
        List<Long> ids = comprobanteRepository.buscarIdsParaEnvio(
                ComprobanteElectronico.EstadoComprobante.PENDIENTE,
                List.of(ComprobanteElectronico.EstadoEnvio.EN_COLA,
                        ComprobanteElectronico.EstadoEnvio.SIN_CONEXION),
                LocalDateTime.now(ZONA),
                PageRequest.of(0, maximo));

        int procesados = 0;
        for (Long id : ids) {
            try {
                if (worker.procesar(id)) {
                    procesados++;
                }
            } catch (RuntimeException e) {
                log.error("Error al procesar el comprobante {}; se continúa con el resto del lote: {}",
                        id, e.getMessage(), e);
            }
        }
        if (!ids.isEmpty()) {
            log.info("Lote de comprobantes: {} seleccionados, {} procesados", ids.size(), procesados);
        }
        return procesados;
    }

    private int resolverLimite(int limite) {
        int configurado = parametroInt(CLAVE_LOTE, LOTE_DEFECTO);
        int solicitado = limite <= 0 ? configurado : limite;
        return Math.max(1, Math.min(solicitado, LOTE_MAXIMO));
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
}
