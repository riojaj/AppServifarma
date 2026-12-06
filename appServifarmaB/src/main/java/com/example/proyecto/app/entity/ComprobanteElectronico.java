package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Comprobante electrónico emitido (RF33).
 *
 * <p>Un comprobante electrónico se crea en la misma transacción de la venta y
 * nunca se elimina ni se modifica su número. Los cambios posteriores solo
 * afectan al estado de envío/respuesta del proveedor.</p>
 *
 * <p>Las ventas anteriores a RF33 no generan comprobantes retroactivos: para
 * ellas se mantiene la boleta PDF interna generada por el POS. El campo
 * {@code esElectronico} distingue ambos conceptos.</p>
 */
@Entity
@Table(name = "comprobantes_electronicos",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_comprobantes_serie_correlativo",
                        columnNames = {"serie", "correlativo"}),
                @UniqueConstraint(name = "uk_comprobantes_numero_completo",
                        columnNames = {"numero_completo"})
        },
        indexes = {
                @Index(name = "idx_comprobantes_estado_proximo", columnList = "estado, proximo_intento"),
                @Index(name = "idx_comprobantes_venta", columnList = "venta_id"),
                @Index(name = "idx_comprobantes_referencia", columnList = "comprobante_referencia_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComprobanteElectronico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoComprobante tipo;

    @Column(nullable = false, length = 10)
    private String serie;

    @Column(nullable = false)
    private Long correlativo;

    @Column(name = "numero_completo", nullable = false, length = 30)
    private String numeroCompleto;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String moneda = "PEN";

    // Snapshot del emisor
    @Column(name = "emisor_ruc", length = 11)
    private String emisorRuc;

    @Column(name = "emisor_razon_social", length = 200)
    private String emisorRazonSocial;

    @Column(name = "emisor_direccion", length = 250)
    private String emisorDireccion;

    @Column(name = "emisor_ubigeo", length = 10)
    private String emisorUbigeo;

    // Snapshot del cliente
    @Column(name = "cliente_tipo_documento", length = 20)
    private String clienteTipoDocumento;

    @Column(name = "cliente_numero_documento", length = 20)
    private String clienteNumeroDocumento;

    @Column(name = "cliente_nombre", length = 200)
    private String clienteNombre;

    @Column(name = "cliente_direccion", length = 250)
    private String clienteDireccion;

    // Montos coherentes con las líneas
    @Column(name = "op_gravada", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal opGravada = BigDecimal.ZERO;

    @Column(name = "op_exonerada", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal opExonerada = BigDecimal.ZERO;

    @Column(name = "op_inafecta", precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal opInafecta = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal igv = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal total = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal vuelto = BigDecimal.ZERO;

    // Forma de pago resumida y desglose de RF35
    @Column(name = "forma_pago", length = 100)
    private String formaPago;

    @Column(name = "desglose_pagos", columnDefinition = "TEXT")
    private String desglosePagos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EstadoComprobante estado = EstadoComprobante.PENDIENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_envio", nullable = false, length = 20)
    @Builder.Default
    private EstadoEnvio estadoEnvio = EstadoEnvio.EN_COLA;

    @Column(nullable = false)
    @Builder.Default
    private Integer intentos = 0;

    @Column(name = "proximo_intento")
    private LocalDateTime proximoIntento;

    @Column(name = "codigo_respuesta", length = 30)
    private String codigoRespuesta;

    @Column(name = "mensaje_respuesta", columnDefinition = "TEXT")
    private String mensajeRespuesta;

    @Column(name = "hash_xml", length = 64)
    private String hashXml;

    @Column(name = "ruta_xml", length = 255)
    private String rutaXml;

    @Column(name = "ruta_pdf", length = 255)
    private String rutaPdf;

    @Column(name = "ruta_cdr", length = 255)
    private String rutaCdr;

    @Column(length = 30)
    private String proveedor;

    @Column(name = "usuario_emisor", length = 100)
    private String usuarioEmisor;

    /**
     * Comprobante que modifica una nota de crédito (parte 2 de RF33).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_referencia_id")
    private ComprobanteElectronico comprobanteReferencia;

    @Column(name = "motivo_nota", length = 255)
    private String motivoNota;

    /**
     * Nota de crédito interna de RF32 que originó este comprobante electrónico.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nota_credito_id")
    private NotaCredito notaCredito;

    /**
     * Indica que el rechazo fue por datos del cliente y, por tanto, admite
     * corrección administrativa sin cambiar el número del comprobante.
     */
    @Column(name = "rechazo_datos_cliente", nullable = false)
    @Builder.Default
    private Boolean rechazoDatosCliente = false;

    @Column(name = "es_electronico", nullable = false)
    @Builder.Default
    private Boolean esElectronico = true;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_envio")
    private LocalDateTime fechaEnvio;

    @Column(name = "fecha_aceptacion")
    private LocalDateTime fechaAceptacion;

    @OneToMany(mappedBy = "comprobante", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ComprobanteDetalle> detalles = new ArrayList<>();

    /**
     * Binarios de carga perezosa: los listados nunca cargan XML/PDF/CDR.
     */
    @OneToOne(mappedBy = "comprobante", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    private ComprobanteArchivo archivo;

    @PrePersist
    void prePersist() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
        if (fechaEmision == null) {
            fechaEmision = fechaCreacion;
        }
        if (esElectronico == null) {
            esElectronico = true;
        }
        if (rechazoDatosCliente == null) {
            rechazoDatosCliente = false;
        }
    }

    /**
     * Código SUNAT del tipo de comprobante (03 boleta, 01 factura, ...).
     */
    public String getTipoCodigo() {
        return tipo != null ? tipo.getCodigoSunat() : null;
    }

    public enum TipoComprobante {
        BOLETA("03", "BOLETA DE VENTA ELECTRÓNICA"),
        FACTURA("01", "FACTURA ELECTRÓNICA"),
        NOTA_CREDITO("07", "NOTA DE CRÉDITO ELECTRÓNICA"),
        NOTA_DEBITO("08", "NOTA DE DÉBITO ELECTRÓNICA");

        private final String codigoSunat;
        private final String descripcion;

        TipoComprobante(String codigoSunat, String descripcion) {
            this.codigoSunat = codigoSunat;
            this.descripcion = descripcion;
        }

        public String getCodigoSunat() {
            return codigoSunat;
        }

        public String getDescripcion() {
            return descripcion;
        }
    }

    public enum EstadoComprobante {
        PENDIENTE,
        ACEPTADO,
        RECHAZADO
    }

    public enum EstadoEnvio {
        SIN_ENVIAR,
        EN_COLA,
        ENVIANDO,
        SIN_CONEXION,
        ENVIADO
    }
}
