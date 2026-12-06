package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Correo pendiente de envío dentro de la cola persistente (RF40).
 * El contenido del adjunto NO se guarda aquí, sino en {@link CorreoAdjunto},
 * para que los listados no carguen archivos.
 */
@Entity
@Table(name = "cola_correos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorreoCola {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private TipoCorreo tipo;

    @Column(length = 255, nullable = false)
    private String destinatario;

    @Column(length = 255, nullable = false)
    private String asunto;

    @Lob
    @Column(name = "cuerpo_html")
    private String cuerpoHtml;

    @Lob
    @Column(name = "cuerpo_texto")
    private String cuerpoTexto;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    @Builder.Default
    private EstadoCorreo estado = EstadoCorreo.PENDIENTE;

    @Builder.Default
    private Integer intentos = 0;

    @Column(name = "proximo_intento")
    private LocalDateTime proximoIntento;

    @Lob
    @Column(name = "ultimo_error")
    private String ultimoError;

    @Column(name = "clave_idempotencia", length = 191, nullable = false, unique = true)
    private String claveIdempotencia;

    @Column(length = 100)
    private String referencia;

    @Column(name = "adjunto_nombre", length = 255)
    private String adjuntoNombre;

    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "usuario_nombre", length = 100)
    private String usuarioNombre;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "fecha_ultimo_intento")
    private LocalDateTime fechaUltimoIntento;

    @PrePersist
    void prePersist() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (estado == null) {
            estado = EstadoCorreo.PENDIENTE;
        }
        if (intentos == null) {
            intentos = 0;
        }
    }

    public enum TipoCorreo {
        RESUMEN_ALERTAS,
        CIERRE_CAJA,
        ORDEN_COMPRA,
        PRUEBA
    }

    public enum EstadoCorreo {
        PENDIENTE,
        ENVIANDO,
        ENVIADO,
        EN_ESPERA_CONEXION,
        FALLIDO,
        CANCELADO
    }
}
