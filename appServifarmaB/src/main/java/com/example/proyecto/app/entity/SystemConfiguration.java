package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Configuración dinámica del sistema (RF: módulo de Configuraciones Dinámicas).
 *
 * Guarda pares clave-valor que sobrescriben valores de application.properties
 * sin reiniciar el servidor. Solo se permiten las claves de la lista blanca
 * definida en {@code ConfigurationServiceImpl} (datasource, jpa, server.port y
 * jwt.secret quedan bloqueadas).
 */
@Entity
@Table(name = "system_configurations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemConfiguration {

    /** Clave del parámetro (ej. "jwt.expiration", "spring.mail.username"). */
    @Id
    @Column(name = "config_key", length = 100, nullable = false)
    private String key;

    /** Valor del parámetro. TEXT para admitir claves/secretos largos. */
    @Column(name = "config_value", columnDefinition = "TEXT")
    private String value;

    @Column(name = "description", length = 200)
    private String description;

    /** Usuario administrador que realizó el último cambio. */
    @Column(name = "updated_by", length = 50)
    private String updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
