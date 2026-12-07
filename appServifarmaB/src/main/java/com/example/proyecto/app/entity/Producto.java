package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "productos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fabricante_id")
    private Fabricante fabricante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(length = 200, nullable = false)
    private String nombre;

    @Column(name = "codigo_barras", length = 50, unique = true)
    private String codigoBarras;

    @Column(name = "principio_activo", length = 150)
    private String principioActivo;

    @Column(length = 255)
    private String imagen;

    @Column(name = "es_generico")
    @Builder.Default
    private Boolean esGenerico = false;

    // Auto-relación: producto genérico asociado
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_generico_id")
    private Producto productoGenerico;

    @Column(name = "precio_venta_actual", precision = 10, scale = 2, nullable = false)
    private BigDecimal precioVentaActual;

    @Column(name = "stock_minimo", nullable = false)
    @Builder.Default
    private Integer stockMinimo = 5;

    /**
     * Tipo de afectación del IGV para el comprobante electrónico (RF33).
     * Se agrega con valor por defecto GRAVADO para no alterar el comportamiento
     * actual; el contador debe validar la clasificación de cada producto.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "afectacion_igv", nullable = false, length = 20)
    @Builder.Default
    private AfectacionIgv afectacionIgv = AfectacionIgv.GRAVADO;

    /**
     * RF36: indica si el producto exige cadena de frío. Su stock solo puede
     * ubicarse en ubicaciones de tipo REFRIGERADO.
     */
    @Column(name = "requiere_cadena_frio", nullable = false)
    @Builder.Default
    private Boolean requiereCadenaFrio = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relaciones inversas
    @OneToMany(mappedBy = "productoGenerico")
    private List<Producto> productosGenericos; // Productos que tienen este como genérico

    @OneToMany(mappedBy = "producto")
    private List<Lote> lotes;

    public enum AfectacionIgv {
        GRAVADO,
        EXONERADO,
        INAFECTO
    }
}