package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Solicitud de transferencia de stock de un lote entre ubicaciones (RF37).
 * El stock solo se mueve al completar, reutilizando LoteStockService (RF36);
 * al solicitar no se reserva ni se descuenta inventario.
 */
@Entity
@Table(name = "transferencias_stock",
        uniqueConstraints = @UniqueConstraint(name = "uk_transferencias_stock_codigo", columnNames = "codigo"),
        indexes = {
                @Index(name = "idx_transferencias_stock_estado_fecha", columnList = "estado, fecha_solicitud"),
                @Index(name = "idx_transferencias_stock_lote", columnList = "lote_id"),
                @Index(name = "idx_transferencias_stock_usuario_solicita", columnList = "usuario_solicita_id")
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransferenciaStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 12, unique = true)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ubicacion_origen_id", nullable = false)
    private Ubicacion ubicacionOrigen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ubicacion_destino_id", nullable = false)
    private Ubicacion ubicacionDestino;

    @Column(nullable = false)
    private Integer cantidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EstadoTransferencia estado = EstadoTransferencia.SOLICITADA;

    @Column(nullable = false, length = 255)
    private String motivo;

    @Column(name = "motivo_anulacion", length = 255)
    private String motivoAnulacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_solicita_id", nullable = false)
    private Usuario usuarioSolicita;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDateTime fechaSolicitud;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_resuelve_id")
    private Usuario usuarioResuelve;

    @Column(name = "fecha_resolucion")
    private LocalDateTime fechaResolucion;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    public enum EstadoTransferencia {
        SOLICITADA,
        COMPLETADA,
        ANULADA
    }
}
