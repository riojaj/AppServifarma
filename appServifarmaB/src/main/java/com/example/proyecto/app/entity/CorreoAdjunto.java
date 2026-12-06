package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Adjunto PDF de un correo (RF40). Vive en una tabla aparte para que los
 * listados de la cola nunca carguen el contenido binario.
 */
@Entity
@Table(name = "correo_adjuntos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorreoAdjunto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "correo_id", nullable = false, unique = true)
    private CorreoCola correo;

    @Column(name = "nombre_archivo", length = 255, nullable = false)
    private String nombreArchivo;

    @Column(name = "tipo_contenido", length = 100)
    private String tipoContenido;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "contenido", nullable = false)
    private byte[] contenido;
}
