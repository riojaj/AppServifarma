package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Snapshot de una línea del comprobante electrónico (RF33).
 * No referencia al producto ni al lote: conserva los datos tal como se
 * emitieron para que el comprobante sea inmutable.
 */
@Entity
@Table(name = "comprobante_detalles",
        indexes = @Index(name = "idx_comprobante_detalles_comprobante",
                columnList = "comprobante_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComprobanteDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_id", nullable = false)
    private ComprobanteElectronico comprobante;

    @Column(nullable = false)
    private Integer item;

    @Column(length = 50)
    private String codigo;

    @Column(length = 200)
    private String descripcion;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String unidad = "NIU";

    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal cantidad;

    @Column(name = "valor_unitario", precision = 12, scale = 6, nullable = false)
    private BigDecimal valorUnitario;

    @Column(name = "precio_unitario", precision = 12, scale = 6, nullable = false)
    private BigDecimal precioUnitario;

    @Enumerated(EnumType.STRING)
    @Column(name = "afectacion_igv", nullable = false, length = 20)
    private Producto.AfectacionIgv afectacionIgv;

    @Column(name = "igv_linea", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal igvLinea = BigDecimal.ZERO;

    @Column(name = "total_linea", precision = 12, scale = 2, nullable = false)
    private BigDecimal totalLinea;
}
