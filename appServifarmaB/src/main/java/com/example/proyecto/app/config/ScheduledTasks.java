package com.example.proyecto.app.config;

import com.example.proyecto.app.service.AlertaService;
import com.example.proyecto.app.service.InventarioService;
import com.example.proyecto.app.service.ReposicionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Configuración de tareas programadas del sistema.
 * Implementa RF06 (bandeja única de alertas), RF08 y RF18.
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class ScheduledTasks {

    private final InventarioService inventarioService;
    private final ReposicionService reposicionService;
    private final AlertaService alertaService;

    /**
     * Actualiza el estado de los lotes vencidos automáticamente.
     * Requisito: RF2 - Gestión de lotes con control automático de caducidad.
     */
    @Scheduled(cron = "0 0 1 * * ?", zone = "America/Lima")
    public void actualizarLotesVencidos() {
        try {
            log.info("Iniciando tarea programada: Actualización de lotes vencidos");
            int lotesActualizados = inventarioService.actualizarEstadoLotesVencidos();
            log.info("Tarea completada: {} lotes marcados como vencidos", lotesActualizados);
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al actualizar lotes vencidos", e);
        }
    }

    /**
     * Genera la lista de reposición sugerida automáticamente.
     * Requisito: RF18 - Generación de pedidos de reposición sugeridos.
     */
    @Scheduled(cron = "0 0 6 * * ?", zone = "America/Lima")
    public void generarReposicionSugerida() {
        ejecutarGeneracion("programada");
    }

    @Scheduled(cron = "0 * * * * ?", zone = "America/Lima")
    public void generarReposicionSugeridaConfigurada() {
        ejecutarGeneracion("configurada");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void generarReposicionAlArrancar() {
        try {
            reposicionService.ejecutarGeneracionAlArrancar();
        } catch (DataAccessException | IllegalStateException e) {
            log.error("Error al generar la reposición sugerida al arrancar", e);
        }
    }

    private void ejecutarGeneracion(String origen) {
        try {
            log.info("Iniciando generación de reposición sugerida ({})", origen);
            reposicionService.ejecutarGeneracionDiaria();
            log.info("Generación de reposición sugerida ({}) finalizada", origen);
        } catch (DataAccessException | IllegalStateException e) {
            log.error("Error al ejecutar la generación de reposición sugerida ({})", origen, e);
        }
    }

    /**
     * RF06: stock bajo y caja abierta más de lo permitido.
     * fixedDelay de 30 segundos con consultas agregadas.
     */
    @Scheduled(fixedDelay = 30000, zone = "America/Lima")
    public void detectarAlertasOperativas() {
        try {
            alertaService.detectarAlertasOperativas();
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al detectar alertas operativas", e);
        }
        try {
            alertaService.detectarAlertasTransferenciasPendientes();
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al detectar alertas de transferencias pendientes (RF37)", e);
        }
    }

    /**
     * RF06: próximos vencimientos, lotes vencidos y sugerencias de reposición.
     * Se ejecuta cada 10 minutos.
     */
    @Scheduled(cron = "0 */10 * * * *", zone = "America/Lima")
    public void detectarAlertasInventario() {
        ejecutarDeteccionInventario("programada");
    }

    /**
     * RF06 + RF33: comprobantes rechazados, con error de configuración o
     * pendientes más de 24 horas. Se ejecuta cada 15 minutos.
     */
    @Scheduled(cron = "0 */15 * * * *", zone = "America/Lima")
    public void detectarAlertasComprobantes() {
        try {
            alertaService.detectarAlertasComprobantes();
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al detectar alertas de comprobantes", e);
        }
    }

    /**
     * RF06: la detección de inventario también corre al arrancar.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void detectarAlertasInventarioAlArrancar() {
        ejecutarDeteccionInventario("al arrancar");
    }

    /**
     * RF36: detecta lotes cuyo stock total no coincide con la suma de sus
     * saldos por ubicación. Se ejecuta diariamente a las 2:00.
     */
    @Scheduled(cron = "0 0 2 * * ?", zone = "America/Lima")
    public void detectarIntegridadUbicaciones() {
        try {
            log.info("Iniciando detección de integridad de ubicaciones (RF36)");
            alertaService.detectarAlertasIntegridadUbicacion();
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al detectar integridad de ubicaciones", e);
        }
    }

    private void ejecutarDeteccionInventario(String origen) {
        try {
            log.debug("Iniciando detección de alertas de inventario ({})", origen);
            alertaService.detectarAlertasInventario();
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al detectar alertas de inventario ({})", origen, e);
        }
    }

    /**
     * Actualiza automáticamente el estado de lotes agotados (cantidad = 0).
     * Requisito: RF2 - Gestión automática de estado de lotes.
     */
    @Scheduled(cron = "0 0 8-20 * * ?", zone = "America/Lima")
    public void actualizarLotesAgotados() {
        try {
            log.debug("Verificando lotes agotados...");
            int lotesActualizados = inventarioService.actualizarEstadoLotesAgotados();
            if (lotesActualizados > 0) {
                log.info("Se actualizaron {} lotes a estado 'agotado'", lotesActualizados);
            }
        } catch (DataAccessException e) {
            log.error("Error al actualizar lotes agotados", e);
        }
    }
}
