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
 * Binarios del comprobante electrónico (XML, PDF y CDR).
 * Se guardan en una tabla aparte con carga perezosa para que los listados no
 * los traigan. El CDR puede ser ficticio mientras el proveedor sea SIMULADO.
 */
@Entity
@Table(name = "comprobante_archivos",
        uniqueConstraints = @UniqueConstraint(name = "uk_comprobante_archivos_comprobante",
                columnNames = "comprobante_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComprobanteArchivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_id", nullable = false)
    private ComprobanteElectronico comprobante;

    @Column(name = "xml_contenido", columnDefinition = "MEDIUMTEXT")
    private String xmlContenido;

    @Lob
    @Column(name = "pdf_contenido", columnDefinition = "LONGBLOB")
    private byte[] pdfContenido;

    @Lob
    @Column(name = "cdr_contenido", columnDefinition = "LONGBLOB")
    private byte[] cdrContenido;

    @Column(name = "xml_firmado", nullable = false)
    @Builder.Default
    private Boolean xmlFirmado = false;

    @Column(name = "advertencia_firma", length = 255)
    private String advertenciaFirma;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
