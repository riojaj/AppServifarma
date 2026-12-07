package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Trazabilidad de la ubicación física desde la que salió cada unidad de una
 * venta (RF36 parte 2).
 */
@Entity
@Table(name = "detalle_venta_ubicaciones",
        indexes = {
                @Index(name = "idx_detalle_venta_ubicaciones_detalle", columnList = "detalle_venta_id"),
                @Index(name = "idx_detalle_venta_ubicaciones_lote", columnList = "lote_id")
        })
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleVentaUbicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "detalle_venta_id", nullable = false)
    private DetalleVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ubicacion_id", nullable = false)
    private Ubicacion ubicacion;

    @Column(nullable = false)
    private Integer cantidad;
}
