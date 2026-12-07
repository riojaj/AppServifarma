package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Historial de traslados de stock entre ubicaciones (RF36).
 * Los traslados no generan merma ni cambian el stock total del lote.
 */
@Entity
@Table(name = "traslados_ubicacion",
        indexes = {
                @Index(name = "idx_traslados_ubicacion_lote", columnList = "lote_id"),
                @Index(name = "idx_traslados_ubicacion_fecha", columnList = "fecha"),
                @Index(name = "idx_traslados_ubicacion_transferencia", columnList = "transferencia_id")
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrasladoUbicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origen_id", nullable = false)
    private Ubicacion origen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destino_id", nullable = false)
    private Ubicacion destino;

    @Column(nullable = false)
    private Integer cantidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @CreationTimestamp
    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(length = 255)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transferencia_id")
    private TransferenciaStock transferencia;
}
