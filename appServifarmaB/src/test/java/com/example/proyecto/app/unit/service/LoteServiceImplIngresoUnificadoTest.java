package com.example.proyecto.app.unit.service;

import com.example.proyecto.app.dto.request.AjusteIngresoLoteRequest;
import com.example.proyecto.app.dto.request.LoteRequest;
import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.response.LoteResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.MovimientoStock;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.mapper.LoteMapper;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.repository.ProveedorRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.OrdenCompraService;
import com.example.proyecto.app.service.impl.LoteServiceImpl;
import com.example.proyecto.app.util.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LoteServiceImplIngresoUnificadoTest {

    @Mock LoteRepository loteRepository;
    @Mock ProductoRepository productoRepository;
    @Mock ProveedorRepository proveedorRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock MovimientoStockRepository movimientoStockRepository;
    @Mock LoteMapper loteMapper;
    @Mock AuditoriaRegistroService auditoriaRegistroService;
    @Mock SecurityUtils securityUtils;
    @Mock OrdenCompraService ordenCompraService;
    @Mock LoteStockService loteStockService;

    @InjectMocks LoteServiceImpl service;

    private Producto producto;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        producto = new Producto();
        producto.setId(100);
        producto.setNombre("Paracetamol");
        producto.setPrecioVentaActual(new BigDecimal("12.50"));

        usuario = new Usuario();
        usuario.setId(1);
    }

    @Test
    void crearLote_delegaRegistroEnRf31() {
        LoteRequest request = LoteRequest.builder()
                .productoId(100)
                .proveedorId(10)
                .lote("L-001")
                .numeroFactura("F-001")
                .fechaIngreso(LocalDate.now())
                .fechaVencimiento(LocalDate.now().plusMonths(8))
                .cantidad(20)
                .precioCompra(new BigDecimal("5.00"))
                .precioVenta(new BigDecimal("12.50"))
                .usuarioId(1)
                .build();

        Lote loteRegistrado = Lote.builder().id(7).lote("L-001").build();
        when(loteRepository.findByLote("L-001"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(loteRegistrado));
        when(ordenCompraService.crearCompra(any(RegistroCompraRequest.class)))
                .thenReturn(ordenResponse());
        when(ordenCompraService.recepcionar(eq(99), any(RecepcionRequest.class)))
                .thenReturn(ordenResponse());
        when(loteMapper.toResponse(any(Lote.class))).thenReturn(new LoteResponse());

        service.crearLote(request);

        verify(ordenCompraService).crearCompra(org.mockito.ArgumentMatchers.argThat(r ->
                r.getProveedorId().equals(10)
                        && "F-001".equals(r.getNumeroFactura())
                        && r.getLineas().size() == 1
                        && r.getLineas().get(0).getCantidad().equals(20)
                        && new BigDecimal("12.50").equals(r.getLineas().get(0).getPrecioVenta())));
        verify(ordenCompraService).recepcionar(eq(99), org.mockito.ArgumentMatchers.argThat(r ->
                r.getLineas().size() == 1
                        && r.getLineas().get(0).getDetalleId().equals(1)
                        && r.getLineas().get(0).getCantidadRecibida().equals(20)
                        && new BigDecimal("12.50").equals(r.getLineas().get(0).getPrecioVenta())));
        verify(movimientoStockRepository, never()).save(any());
        verify(auditoriaRegistroService, never()).registrar(eq(AuditoriaEvento.Accion.LOTE_CREADO),
                eq("INVENTARIO"), org.mockito.ArgumentMatchers.anyString(), any(), any(), any());
    }

    @Test
    void registrarAjusteIngreso_creaLoteSinProveedorConMovimientoAjuste() {
        AjusteIngresoLoteRequest request = AjusteIngresoLoteRequest.builder()
                .productoId(100)
                .lote("L-002")
                .fechaVencimiento(LocalDate.now().plusMonths(8))
                .cantidad(15)
                .motivo("Conteo físico inicial")
                .build();

        when(loteRepository.findByLote("L-002")).thenReturn(Optional.empty());
        when(productoRepository.findById(100)).thenReturn(Optional.of(producto));
        when(loteRepository.save(any(Lote.class))).thenAnswer(inv -> {
            Lote lote = inv.getArgument(0);
            lote.setId(8);
            return lote;
        });
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(loteMapper.toResponse(any(Lote.class))).thenReturn(new LoteResponse());

        service.registrarAjusteIngreso(request);

        ArgumentCaptor<Lote> loteCaptor = ArgumentCaptor.forClass(Lote.class);
        verify(loteRepository).save(loteCaptor.capture());
        Lote guardado = loteCaptor.getValue();
        assertThat(guardado.getProveedor()).isNull();
        assertThat(guardado.getNumeroFactura()).isNull();
        assertThat(guardado.getPrecioCompra()).isEqualByComparingTo("0");
        assertThat(guardado.getPrecioVenta()).isEqualByComparingTo("12.50");

        verify(movimientoStockRepository).save(org.mockito.ArgumentMatchers.argThat(m ->
                m.getTipoMovimiento() == MovimientoStock.TipoMovimiento.ajuste
                        && m.getCantidad().equals(15)
                        && "Conteo físico inicial".equals(m.getObservacion())));
        verify(auditoriaRegistroService).registrar(eq(AuditoriaEvento.Accion.AJUSTE_STOCK),
                eq("INVENTARIO"), org.mockito.ArgumentMatchers.contains("L-002"), any(), any(), eq("LOTE:8"));
    }

    private OrdenCompraResponse ordenResponse() {
        OrdenCompraResponse response = new OrdenCompraResponse();
        response.setId(99);
        OrdenCompraResponse.Detalle detalle = new OrdenCompraResponse.Detalle();
        detalle.setId(1);
        response.setDetalles(List.of(detalle));
        return response;
    }
}
