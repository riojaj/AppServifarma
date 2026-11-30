package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "sugerencias_reposicion", uniqueConstraints = @UniqueConstraint(
        name = "uk_sugerencia_reposicion_fecha_producto",
        columnNames = {"fecha", "producto_id"}))
@Getter
@Setter
@NoArgsConstructor
public class SugerenciaReposicion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "cantidad_sugerida", nullable = false)
    private Integer cantidadSugerida;

    @Column(name = "cantidad_editada", nullable = false)
    private Integer cantidadEditada;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_sugerido_id")
    private Proveedor proveedorSugerido;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id")
    private Proveedor proveedor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSugerencia estado = EstadoSugerencia.PENDIENTE;

    @Column(name = "stock_actual", nullable = false)
    private Integer stockActual;

    @Column(name = "stock_minimo", nullable = false)
    private Integer stockMinimo;

    @Column(name = "ventas_90_dias", nullable = false)
    private Long ventas90Dias;

    @Column(name = "promedio_diario", nullable = false)
    private Double promedioDiario;

    @Column(name = "precio_estimado", precision = 10, scale = 2)
    private BigDecimal precioEstimado;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_edicion_id")
    private Usuario usuarioEdicion;

    @Column(name = "fecha_edicion")
    private LocalDateTime fechaEdicion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_aprobacion_id")
    private Usuario usuarioAprobacion;

    @Column(name = "fecha_aprobacion")
    private LocalDateTime fechaAprobacion;

    @PrePersist
    void prePersist() {
        LocalDateTime ahora = LocalDateTime.now();
        if (creadoEn == null) creadoEn = ahora;
        if (actualizadoEn == null) actualizadoEn = ahora;
        if (estado == null) estado = EstadoSugerencia.PENDIENTE;
        if (cantidadEditada == null) cantidadEditada = cantidadSugerida == null ? 0 : cantidadSugerida;
        if (stockActual == null) stockActual = 0;
        if (stockMinimo == null) stockMinimo = 0;
        if (ventas90Dias == null) ventas90Dias = 0L;
        if (promedioDiario == null) promedioDiario = 0.0;
    }

    @PreUpdate
    void preUpdate() {
        actualizadoEn = LocalDateTime.now();
    }

    public enum EstadoSugerencia {
        PENDIENTE,
        APROBADA,
        CONVERTIDA,
        DESCARTADA
    }
}
