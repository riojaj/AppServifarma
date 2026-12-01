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
 * Pago asociado a una venta (RF35).
 * Permite registrar uno o varios pagos por venta y distinguir los cobros
 * simulados de la pasarela de desarrollo mediante {@code esSimulado}.
 */
@Entity
@Table(name = "venta_pagos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VentaPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    /**
     * Referencia opcional al carrito del POS cuando el cobro se inicia
     * antes de registrar la venta.
     */
    @Column(name = "carrito_id", length = 100)
    private String carritoId;

    @Enumerated(EnumType.STRING)
    @Column(name = "medio_pago", length = 20, nullable = false)
    private Venta.MedioPago medioPago;

    @Column(precision = 10, scale = 2, nullable = false)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    @Builder.Default
    private EstadoPago estado = EstadoPago.PENDIENTE;

    @Column(name = "es_simulado", nullable = false)
    @Builder.Default
    private Boolean esSimulado = false;

    @Column(name = "codigo_operacion", length = 50)
    private String codigoOperacion;

    @Column(name = "qr_payload", columnDefinition = "TEXT")
    private String qrPayload;

    @Column(name = "codigo_autorizacion", length = 50)
    private String codigoAutorizacion;

    @Column(name = "marca_tarjeta", length = 30)
    private String marcaTarjeta;

    @Column(name = "ultimos4", length = 4)
    private String ultimos4;

    @Column(name = "fecha_creacion")
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_expiracion")
    private LocalDateTime fechaExpiracion;

    @Column(name = "fecha_confirmacion")
    private LocalDateTime fechaConfirmacion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (esSimulado == null) {
            esSimulado = false;
        }
        if (estado == null) {
            estado = EstadoPago.PENDIENTE;
        }
    }

    public enum EstadoPago {
        PENDIENTE,
        CONFIRMADO,
        RECHAZADO,
        EXPIRADO
    }
}
