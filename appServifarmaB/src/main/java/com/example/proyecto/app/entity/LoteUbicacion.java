package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Saldo de un lote en una ubicación física (RF36).
 * La suma de todos los saldos de un lote debe ser exactamente su stock total.
 */
@Entity
@Table(name = "lote_ubicaciones",
        uniqueConstraints = @UniqueConstraint(name = "uk_lote_ubicaciones_lote_ubicacion",
                columnNames = {"lote_id", "ubicacion_id"}),
        indexes = {
                @Index(name = "idx_lote_ubicaciones_lote", columnList = "lote_id"),
                @Index(name = "idx_lote_ubicaciones_ubicacion", columnList = "ubicacion_id")
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoteUbicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ubicacion_id", nullable = false)
    private Ubicacion ubicacion;

    @Column(nullable = false)
    private Integer cantidad;
}
