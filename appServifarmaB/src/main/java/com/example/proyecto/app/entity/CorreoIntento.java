package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Historial de intentos de envío de un correo (RF40).
 */
@Entity
@Table(name = "correo_intentos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorreoIntento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "correo_id", nullable = false)
    private CorreoCola correo;

    @Column(name = "fecha_intento", nullable = false, updatable = false)
    private LocalDateTime fechaIntento;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private ResultadoIntento resultado;

    @Lob
    @Column(name = "causa")
    private String causa;

    @PrePersist
    void prePersist() {
        if (fechaIntento == null) {
            fechaIntento = LocalDateTime.now();
        }
    }

    public enum ResultadoIntento {
        EXITOSO,
        FALLIDO,
        ERROR_CONEXION,
        ERROR_AUTENTICACION,
        ERROR_VALIDACION
    }
}
