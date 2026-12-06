package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Correlativo por serie de comprobante (RF33).
 * El número se asigna dentro de la misma transacción de la venta con bloqueo
 * pesimista; nunca se usan secuencias ni autoincrement para el correlativo.
 */
@Entity
@Table(name = "series_comprobante",
        uniqueConstraints = @UniqueConstraint(name = "uk_series_comprobante_tipo_serie",
                columnNames = {"tipo", "serie"}),
        indexes = @Index(name = "idx_series_comprobante_tipo_activa", columnList = "tipo, activa"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SerieComprobante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ComprobanteElectronico.TipoComprobante tipo;

    @Column(nullable = false, length = 10)
    private String serie;

    @Column(name = "ultimo_correlativo", nullable = false)
    @Builder.Default
    private Long ultimoCorrelativo = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activa = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
