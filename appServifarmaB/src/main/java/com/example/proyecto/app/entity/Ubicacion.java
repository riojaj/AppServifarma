package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Ubicación física del stock (RF36): almacén, vitrina, estante o refrigerado.
 */
@Entity
@Table(name = "ubicaciones",
        uniqueConstraints = @UniqueConstraint(name = "uk_ubicaciones_codigo", columnNames = "codigo"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ubicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 20)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoUbicacion tipo;

    @Column(length = 255)
    private String descripcion;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activa = true;

    @Column(name = "es_defecto", nullable = false)
    @Builder.Default
    private Boolean esDefecto = false;

    @CreationTimestamp
    @Column(name = "fecha_creacion", updatable = false)
    private LocalDateTime fechaCreacion;

    public enum TipoUbicacion {
        ALMACEN,
        VITRINA,
        ESTANTE,
        REFRIGERADO
    }
}
