package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Bandeja única de alertas del sistema (RF06, absorbe RF30).
 * La clave activa evita duplicados simultáneos: mientras la alerta siga en
 * estado 'nueva' o 'leida' conserva la clave; al resolverse se libera.
 */
@Entity
@Table(name = "alertas",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_alertas_clave_activa",
                columnNames = "clave_activa"),
        indexes = {
                @Index(name = "idx_alertas_tipo_referencia_estado", columnList = "tipo, referencia, estado"),
                @Index(name = "idx_alertas_estado_fecha", columnList = "estado, fecha_creacion")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(length = 40, nullable = false)
    private TipoAlerta tipo;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private Severidad severidad;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private EstadoAlerta estado = EstadoAlerta.nueva;

    @Column(length = 200, nullable = false)
    private String titulo;

    @Column(length = 500)
    private String mensaje;

    /**
     * ID del producto, lote o caja según el tipo. En la alerta resumen de
     * reposición se deja nulo.
     */
    private Integer referencia;

    /**
     * Umbral aplicado (stock mínimo, días de vencimiento u horas de caja).
     */
    private Integer umbral;

    /**
     * Clave lógica tipo + referencia + umbral mientras la alerta está activa.
     * Es null cuando la alerta ya fue resuelta, permitiendo recrearla después.
     */
    @Column(name = "clave_activa", length = 160)
    private String claveActiva;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_lectura")
    private LocalDateTime fechaLectura;

    @Column(name = "fecha_resolucion")
    private LocalDateTime fechaResolucion;

    @Column(name = "resuelto_por", length = 100)
    private String resueltoPor;

    @PrePersist
    void prePersist() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (estado == null) {
            estado = EstadoAlerta.nueva;
        }
    }

    public enum TipoAlerta {
        STOCK_BAJO,
        PROXIMO_VENCIMIENTO,
        LOTE_VENCIDO,
        SUGERENCIA_REPOSICION,
        CAJA_ABIERTA_MAS_DE_24H,
        COMPROBANTE_RECHAZADO,
        COMPROBANTE_ERROR_CONFIGURACION,
        COMPROBANTE_PENDIENTE_ANTIGUO,
        INCONSISTENCIA_UBICACION,
        TRANSFERENCIA_PENDIENTE
    }

    public enum Severidad {
        BAJA,
        MEDIA,
        ALTA,
        CRITICA
    }

    public enum EstadoAlerta {
        nueva,
        leida,
        resuelta
    }
}
