package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Detalle de una devolución (RF32): producto, lote, cantidad, estado del
 * producto, monto y destino (stock cuando {@code reponerStock} es true; merma
 * cuando es false).
 */
@Entity
@Table(name = "detalle_devoluciones")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetalleDevolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "devolucion_id", nullable = false)
    private Devolucion devolucion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_venta_id", nullable = false)
    private DetalleVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @Column(nullable = false)
    private Integer cantidad;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_producto", length = 20, nullable = false)
    private EstadoProducto estadoProducto;

    @Column(name = "monto_devuelto", precision = 10, scale = 2, nullable = false)
    private BigDecimal montoDevuelto;

    @Column(name = "reponer_stock", nullable = false)
    private Boolean reponerStock;

    @Column(length = 255)
    private String observacion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum EstadoProducto {
        apto,
        danado,
        vencido
    }
}
