package com.example.proyecto.app.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "detalle_ordenes_compra")
@Getter
@Setter
@NoArgsConstructor
public class DetalleOrdenCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orden_compra_id", nullable = false)
    private OrdenCompra ordenCompra;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "cantidad_solicitada", nullable = false)
    private Integer cantidadSolicitada;

    // Costo unitario real de la compra (RF31).
    @Column(name = "precio_compra_estimado", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioCompraEstimado;

    // Código de lote que ingresa con esta compra (RF31).
    @Column(length = 50)
    private String lote;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(name = "precio_venta", precision = 10, scale = 2)
    private BigDecimal precioVenta;

    // Acumulado de unidades efectivamente recibidas: permite recepciones parciales (RF31).
    @Column(name = "cantidad_recibida", nullable = false)
    private Integer cantidadRecibida = 0;

    /** Unidades todavía pendientes de recepción. */
    public int pendiente() {
        return cantidadSolicitada - (cantidadRecibida == null ? 0 : cantidadRecibida);
    }
}
