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
 * Cabecera de una devolución o anulación de venta (RF32).
 * El campo {@code tipo} se reutiliza como alcance: {@code anulacion} representa
 * una devolución TOTAL y {@code devolucion} una devolución PARCIAL.
 */
@Entity
@Table(name = "devoluciones")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Devolucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Tipo tipo;

    @Column(length = 255, nullable = false)
    private String motivo;

    @Column(name = "monto_devuelto", precision = 10, scale = 2, nullable = false)
    private BigDecimal montoDevuelto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_solicitante_id", nullable = false)
    private Usuario usuarioSolicitante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_autorizador_id")
    private Usuario usuarioAutorizador;

    @Column(name = "fecha_autorizacion")
    private LocalDateTime fechaAutorizacion;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private Estado estado = Estado.aprobada;

    @Column(length = 255)
    private String observacion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * Valores alineados con el ENUM de la base de datos.
     */
    public enum Tipo {
        devolucion,
        anulacion
    }

    public enum Estado {
        pendiente,
        aprobada,
        rechazada
    }
}
