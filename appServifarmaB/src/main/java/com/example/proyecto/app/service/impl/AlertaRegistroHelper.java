package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.Alerta;
import com.example.proyecto.app.repository.AlertaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inserta alertas en una transacción independiente. Si dos ejecuciones
 * simultáneas intentan crear la misma clave activa, la restricción única
 * rechaza una y aquí se ignora sin abortar el resto de la detección (RF06).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertaRegistroHelper {

    private final AlertaRepository alertaRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = DataIntegrityViolationException.class)
    public boolean crear(Alerta alerta) {
        try {
            alertaRepository.saveAndFlush(alerta);
            return true;
        } catch (DataIntegrityViolationException e) {
            log.debug("Alerta duplicada detectada por la restricción única [{}]: {}",
                    alerta.getClaveActiva(), e.getMessage());
            return false;
        }
    }
}
