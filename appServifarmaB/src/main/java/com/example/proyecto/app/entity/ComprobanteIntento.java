package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Historial de intentos de envío de un comprobante electrónico (RF33, parte 2).
 * Cada intento conserva el resultado, el error saneado y la duración, sin
 * reemplazar los datos del comprobante original.
 */
@Entity
@Table(name = "comprobante_intentos",
        indexes = @Index(name = "idx_comprobante_intentos_comprobante_fecha",
                columnList = "comprobante_id, fecha_intento"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComprobanteIntento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_id", nullable = false)
    private ComprobanteElectronico comprobante;

    @Column(name = "numero_intento", nullable = false)
    private Integer numeroIntento;

    @Column(name = "fecha_intento", nullable = false)
    private LocalDateTime fechaIntento;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ComprobanteElectronico.EstadoComprobante resultado;

    @Column(name = "codigo_respuesta", length = 30)
    private String codigoRespuesta;

    @Column(columnDefinition = "TEXT")
    private String mensaje;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_error", nullable = false, length = 30)
    @Builder.Default
    private TipoError tipoError = TipoError.NINGUNO;

    @Column(name = "duracion_ms")
    private Long duracionMs;

    public enum TipoError {
        NINGUNO,
        VALIDACION,
        CONEXION,
        AUTENTICACION,
        CONFIGURACION,
        DESCONOCIDO
    }
}
