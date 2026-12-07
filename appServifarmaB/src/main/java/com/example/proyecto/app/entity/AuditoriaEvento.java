package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Registro inmutable de la bitácora de auditoría (RF34).
 * Todas las columnas son de solo inserción: no se actualizan ni se eliminan
 * desde la aplicación (salvo la purga automática por retención).
 */
@Entity
@Table(name = "auditoria_evento")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditoriaEvento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(updatable = false)
    private Long id;

    @Column(name = "usuario_id", updatable = false)
    private Integer usuarioId;

    @Column(name = "usuario_nombre", length = 100, updatable = false)
    private String usuarioNombre;

    @Column(name = "fecha_hora", nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 255, updatable = false)
    private String dispositivo;

    @Column(length = 50, updatable = false)
    private String modulo;

    @Enumerated(EnumType.STRING)
    @Column(length = 40, nullable = false, updatable = false)
    private Accion accion;

    @Column(length = 500, updatable = false)
    private String descripcion;

    @Column(name = "valor_anterior", columnDefinition = "TEXT", updatable = false)
    private String valorAnterior;

    @Column(name = "valor_nuevo", columnDefinition = "TEXT", updatable = false)
    private String valorNuevo;

    @Column(length = 100, updatable = false)
    private String referencia;

    @PrePersist
    void prePersist() {
        if (fechaHora == null) {
            fechaHora = LocalDateTime.now();
        }
    }

    /**
     * Acciones críticas auditables del sistema.
     */
    public enum Accion {
        LOGIN_EXITOSO,
        LOGIN_FALLIDO,
        LOGOUT,
        VENTA_REGISTRADA,
        VENTA_ANULADA,
        DEVOLUCION,
        ELIMINACION_MASIVA,
        AJUSTE_STOCK,
        MERMA_STOCK,
        CAMBIO_PRECIO,
        APERTURA_CAJA,
        CIERRE_CAJA,
        USUARIO_CREADO,
        USUARIO_ACTUALIZADO,
        USUARIO_ELIMINADO,
        CAMBIO_ROL,
        CAMBIO_ESTADO_USUARIO,
        CAMBIO_CONTRASENA,
        PROVEEDOR_CREADO,
        PROVEEDOR_ACTUALIZADO,
        PROVEEDOR_ELIMINADO,
        CATEGORIA_CREADA,
        CATEGORIA_ACTUALIZADA,
        CATEGORIA_ELIMINADA,
        FABRICANTE_CREADO,
        FABRICANTE_ACTUALIZADO,
        FABRICANTE_ELIMINADO,
        PRODUCTO_CREADO,
        PRODUCTO_ACTUALIZADO,
        PRODUCTO_ELIMINADO,
        LOTE_CREADO,
        LOTE_ACTUALIZADO,
        LOTE_ELIMINADO,
        LOTE_DETERIORADO,
        LOTE_VENCIDO,
        COMPRA_REGISTRADA,
        RECEPCION_MERCADERIA,
        GENERACION_REPOSICION,
        EDICION_REPOSICION,
        APROBACION_REPOSICION,
        CONVERSION_REPOSICION,
        COBRO_SIMULADO_INICIADO,
        COBRO_SIMULADO_CONFIRMADO,
        COBRO_SIMULADO_RECHAZADO,
        COBRO_SIMULADO_CANCELADO,
        COBRO_SIMULADO_EXPIRADO,
        ALERTA_LEIDA,
        ALERTA_RESUELTA,
        CORREO_CONFIGURACION_ACTUALIZADA,
        CORREO_CONTRASENA_MODIFICADA,
        CORREO_REINTENTO,
        CORREO_CANCELADO,
        CORREO_RESUMEN_ALERTAS_ENCOLADO,
        CORREO_CIERRE_CAJA_ENCOLADO,
        ORDEN_COMPRA_ENVIADA,
        ORDEN_COMPRA_REENVIADA,
        COMPROBANTE_EMITIDO,
        COMPROBANTE_ENVIADO,
        COMPROBANTE_ACEPTADO,
        COMPROBANTE_RECHAZADO,
        COMPROBANTE_SIN_CONEXION,
        COMPROBANTE_ERROR_ENVIO,
        COMPROBANTE_ERROR_CONFIGURACION,
        COMPROBANTE_REENVIO_MANUAL,
        COMPROBANTE_CLIENTE_CORREGIDO,
        COMPROBANTE_NOTA_CREDITO_EMITIDA,
        COMPROBANTE_CONFIGURACION_ACTUALIZADA,
        COMPROBANTE_CREDENCIAL_ACTUALIZADA,
        COMPROBANTE_PRUEBA_CONEXION,
        UBICACION_CREADA,
        UBICACION_ACTUALIZADA,
        UBICACION_DESACTIVADA,
        UBICACION_ELIMINADA,
        TRASLADO_UBICACION,
        REDISTRIBUCION_UBICACION,
        TRANSFERENCIA_SOLICITADA,
        TRANSFERENCIA_COMPLETADA,
        TRANSFERENCIA_ANULADA,
        EXPORTACION_INDICADORES_PDF
    }
}
