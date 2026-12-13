package com.example.proyecto.app.unit.service;

import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.entity.*;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.PermisoDenegadoException;
import com.example.proyecto.app.mapper.OrdenCompraMapper;
import com.example.proyecto.app.repository.*;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.EmailService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.ReposicionService;
import com.example.proyecto.app.service.impl.OrdenCompraServiceImpl;
import com.example.proyecto.app.util.OrdenCompraPdfGenerator;
import com.example.proyecto.app.util.SecurityUtils;
import com.example.proyecto.app.util.UmbralVencimientoProvider;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrdenCompraServiceImplRf31Test {

    @Mock OrdenCompraRepository ordenRepository;
    @Mock ProveedorRepository proveedorRepository;
    @Mock ProductoRepository productoRepository;
    @Mock ParametroSistemaRepository parametroRepository;
    @Mock ReposicionService reposicionService;
    @Mock SecurityUtils securityUtils;
    @Mock OrdenCompraPdfGenerator pdfGenerator;
    @Mock EmailService emailService;
    @Mock OrdenCompraMapper ordenCompraMapper;
    @Mock LoteRepository loteRepository;
    @Mock MovimientoStockRepository movimientoStockRepository;
    @Mock HistorialCostoRepository historialCostoRepository;
    @Mock AuditoriaRegistroService auditoriaRegistroService;
    @Mock UmbralVencimientoProvider umbralVencimientoProvider;
    @Mock LoteStockService loteStockService;
    @Mock DetalleOrdenCompraRepository detalleOrdenCompraRepository;

    @InjectMocks OrdenCompraServiceImpl service;

    private Usuario usuario;
    private Proveedor proveedor;
    private Producto producto;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(1);
        usuario.setNombreCompleto("Admin");

        proveedor = new Proveedor();
        proveedor.setId(10);
        proveedor.setRazonSocial("Prov SA");

        producto = new Producto();
        producto.setId(100);
        producto.setNombre("Paracetamol");
    }

    private RegistroCompraRequest compraRequest(LocalDate vencimiento) {
        RegistroCompraRequest.Linea l = new RegistroCompraRequest.Linea();
        l.setProductoId(100);
        l.setLote("L-001");
        l.setFechaVencimiento(vencimiento);
        l.setCantidad(10);
        l.setCostoUnitario(new BigDecimal("2.50"));
        RegistroCompraRequest req = new RegistroCompraRequest();
        req.setProveedorId(10);
        req.setNumeroFactura("F-001");
        req.setLineas(List.of(l));
        return req;
    }

    private void stubsCompraBase(LocalDate vencimiento) {
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(proveedorRepository.findById(10)).thenReturn(Optional.of(proveedor));
        when(ordenRepository.existsByProveedorIdAndNumeroFactura(10, "F-001")).thenReturn(false);
        when(productoRepository.findById(100)).thenReturn(Optional.of(producto));
        when(umbralVencimientoProvider.obtenerMeses()).thenReturn(6);
        when(ordenCompraMapper.toEntity(any(RegistroCompraRequest.class))).thenAnswer(inv -> {
            OrdenCompra o = new OrdenCompra();
            o.setDetalles(new ArrayList<>());
            return o;
        });
        when(ordenCompraMapper.toDetalle(any(RegistroCompraRequest.Linea.class))).thenAnswer(inv -> {
            RegistroCompraRequest.Linea l = inv.getArgument(0);
            DetalleOrdenCompra d = new DetalleOrdenCompra();
            d.setCantidadSolicitada(l.getCantidad());
            d.setPrecioCompraEstimado(l.getCostoUnitario());
            d.setLote(l.getLote());
            d.setFechaVencimiento(l.getFechaVencimiento());
            d.setCantidadRecibida(0);
            return d;
        });
        when(ordenRepository.save(any(OrdenCompra.class))).thenAnswer(inv -> {
            OrdenCompra o = inv.getArgument(0);
            o.setId(99);
            return o;
        });
    }

    @Test
    void crearCompra_registraAuditoriaYGuarda() {
        stubsCompraBase(LocalDate.now().plusMonths(8));

        OrdenCompraResponse resp = service.crearCompra(compraRequest(LocalDate.now().plusMonths(8)));

        assertThat(resp).isNotNull();
        verify(ordenRepository).save(argThat(o ->
                "F-001".equals(o.getNumeroFactura())
                        && o.getDetalles().size() == 1
                        && o.getDetalles().get(0).getCantidadRecibida() == 0));
        verify(auditoriaRegistroService).registrar(eq(AuditoriaEvento.Accion.COMPRA_REGISTRADA),
                eq("COMPRAS"), anyString(), isNull(), contains("lineas=1"), eq("ORDEN:99"));
    }

    @Test
    void crearCompra_sinFactura_generaNumeroAutomatico() {
        RegistroCompraRequest req = compraRequest(LocalDate.now().plusMonths(8));
        req.setNumeroFactura(null);
        stubsCompraBase(LocalDate.now().plusMonths(8));

        OrdenCompraResponse resp = service.crearCompra(req);

        assertThat(resp.getNumeroFactura())
                .isEqualTo("F001-00000099");
    }

    @Test
    void siguienteCodigoLote_usaUltimoIdMasUno() {
        DetalleOrdenCompra ultimo = new DetalleOrdenCompra();
        ultimo.setId(41);
        when(detalleOrdenCompraRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(ultimo));

        assertThat(service.siguienteCodigoLote())
                .isEqualTo("LOTE-" + LocalDate.now().getYear() + "-000042");
    }

    @Test
    void crearCompra_sinLote_generaCodigoLoteAutomatico() {
        RegistroCompraRequest req = compraRequest(LocalDate.now().plusMonths(8));
        req.getLineas().get(0).setLote(null);
        stubsCompraBase(LocalDate.now().plusMonths(8));

        OrdenCompraResponse resp = service.crearCompra(req);

        assertThat(resp.getDetalles().get(0).getLote())
                .isEqualTo("LOTE-" + LocalDate.now().getYear() + "-000001");
    }

    @Test
    void siguienteNumeroFactura_usaUltimoIdMasUno() {
        OrdenCompra ultima = new OrdenCompra();
        ultima.setId(41);
        when(ordenRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(ultima));

        assertThat(service.siguienteNumeroFactura())
                .isEqualTo("F001-00000042");
    }

    @Test
    void crearCompra_facturaDuplicada_lanzaDuplicado() {
        when(proveedorRepository.findById(10)).thenReturn(Optional.of(proveedor));
        when(ordenRepository.existsByProveedorIdAndNumeroFactura(10, "F-001")).thenReturn(true);

        assertThatThrownBy(() -> service.crearCompra(compraRequest(LocalDate.now().plusMonths(8))))
                .isInstanceOf(DuplicadoException.class)
                .hasMessageContaining("factura");
        verify(ordenRepository, never()).save(any());
    }

    @Test
    void crearCompra_vencimientoCorto_noAdmin_rechaza() {
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(proveedorRepository.findById(10)).thenReturn(Optional.of(proveedor));
        when(ordenRepository.existsByProveedorIdAndNumeroFactura(10, "F-001")).thenReturn(false);
        when(productoRepository.findById(100)).thenReturn(Optional.of(producto));
        when(umbralVencimientoProvider.obtenerMeses()).thenReturn(6);
        when(ordenCompraMapper.toEntity(any(RegistroCompraRequest.class))).thenAnswer(inv -> {
            OrdenCompra o = new OrdenCompra();
            o.setDetalles(new ArrayList<>());
            return o;
        });
        when(ordenCompraMapper.toDetalle(any(RegistroCompraRequest.Linea.class))).thenAnswer(inv -> {
            RegistroCompraRequest.Linea l = inv.getArgument(0);
            DetalleOrdenCompra d = new DetalleOrdenCompra();
            d.setCantidadSolicitada(l.getCantidad());
            d.setPrecioCompraEstimado(l.getCostoUnitario());
            d.setLote(l.getLote());
            d.setFechaVencimiento(l.getFechaVencimiento());
            d.setCantidadRecibida(0);
            return d;
        });
        when(securityUtils.hasRole("admin")).thenReturn(false);

        assertThatThrownBy(() -> service.crearCompra(compraRequest(LocalDate.now().plusMonths(2))))
                .isInstanceOf(PermisoDenegadoException.class)
                .hasMessageContaining("administrador");
    }

    @Test
    void crearCompra_vencimientoCorto_admin_autoriza() {
        stubsCompraBase(LocalDate.now().plusMonths(2));
        when(securityUtils.hasRole("admin")).thenReturn(true);

        assertThatCode(() -> service.crearCompra(compraRequest(LocalDate.now().plusMonths(2))))
                .doesNotThrowAnyException();
        verify(ordenRepository).save(any(OrdenCompra.class));
    }

    @Test
    void recepcionar_parcial_actualizaStockYLote() {
        OrdenCompra orden = ordenCompraBase();
        DetalleOrdenCompra det = orden.getDetalles().get(0);
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(ordenRepository.findById(99)).thenReturn(Optional.of(orden));
        when(umbralVencimientoProvider.obtenerMeses()).thenReturn(6);
        when(loteRepository.findByLote("L-001")).thenReturn(Optional.empty());
        when(loteRepository.save(any(Lote.class))).thenAnswer(inv -> { Lote l = inv.getArgument(0); l.setId(5); return l; });
        when(ordenRepository.save(any(OrdenCompra.class))).thenAnswer(inv -> inv.getArgument(0));

        RecepcionRequest.Linea rl = new RecepcionRequest.Linea();
        rl.setDetalleId(det.getId());
        rl.setCantidadRecibida(4);
        RecepcionRequest req = new RecepcionRequest();
        req.setLineas(List.of(rl));

        service.recepcionar(99, req);

        assertThat(det.getCantidadRecibida()).isEqualTo(4);
        assertThat(orden.getEstado()).isEqualTo(OrdenCompra.EstadoOrden.borrador);
        verify(movimientoStockRepository).save(argThat(m ->
                m.getTipoMovimiento() == MovimientoStock.TipoMovimiento.compra && m.getCantidad() == 4));
        verify(historialCostoRepository).save(argThat(h ->
                "F-001".equals(h.getNumeroFactura())
                        && h.getCostoUnitario().compareTo(new BigDecimal("2.50")) == 0
                        && "L-001".equals(h.getLote())));
        verify(auditoriaRegistroService).registrar(eq(AuditoriaEvento.Accion.RECEPCION_MERCADERIA),
                eq("COMPRAS"), contains("parcial"), isNull(), anyString(), eq("ORDEN:99"));
    }

    @Test
    void recepcionar_completa_marcaRecibida() {
        OrdenCompra orden = ordenCompraBase();
        DetalleOrdenCompra det = orden.getDetalles().get(0);
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(ordenRepository.findById(99)).thenReturn(Optional.of(orden));
        when(umbralVencimientoProvider.obtenerMeses()).thenReturn(6);
        when(loteRepository.findByLote("L-001")).thenReturn(Optional.empty());
        when(loteRepository.save(any(Lote.class))).thenAnswer(inv -> { Lote l = inv.getArgument(0); l.setId(5); return l; });
        when(ordenRepository.save(any(OrdenCompra.class))).thenAnswer(inv -> inv.getArgument(0));

        RecepcionRequest.Linea rl = new RecepcionRequest.Linea();
        rl.setDetalleId(det.getId());
        rl.setCantidadRecibida(10);
        RecepcionRequest req = new RecepcionRequest();
        req.setLineas(List.of(rl));

        service.recepcionar(99, req);

        assertThat(orden.getEstado()).isEqualTo(OrdenCompra.EstadoOrden.recibida);
    }

    @Test
    void recepcionar_excedePendiente_lanzaParametroInvalido() {
        OrdenCompra orden = ordenCompraBase();
        DetalleOrdenCompra det = orden.getDetalles().get(0);
        det.setCantidadRecibida(8);
        when(ordenRepository.findById(99)).thenReturn(Optional.of(orden));

        RecepcionRequest.Linea rl = new RecepcionRequest.Linea();
        rl.setDetalleId(det.getId());
        rl.setCantidadRecibida(5); // pendiente es 2
        RecepcionRequest req = new RecepcionRequest();
        req.setLineas(List.of(rl));

        assertThatThrownBy(() -> service.recepcionar(99, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("pendiente");
        verify(loteRepository, never()).save(any());
    }

    @Test
    void crearCompra_facturaDuplicadaEnLote_lanzaDuplicado() {
        when(proveedorRepository.findById(10)).thenReturn(Optional.of(proveedor));
        when(ordenRepository.existsByProveedorIdAndNumeroFactura(10, "F-001")).thenReturn(false);
        when(loteRepository.existsByProveedorIdAndNumeroFactura(10, "F-001")).thenReturn(true);

        assertThatThrownBy(() -> service.crearCompra(compraRequest(LocalDate.now().plusMonths(8))))
                .isInstanceOf(DuplicadoException.class)
                .hasMessageContaining("factura");
        verify(ordenRepository, never()).save(any());
    }

    @Test
    void recepcionar_precioVentaVacio_usaPrecioVigenteDelProducto() {
        producto.setPrecioVentaActual(new BigDecimal("18.00"));
        OrdenCompra orden = ordenCompraBase();
        DetalleOrdenCompra det = orden.getDetalles().get(0);
        when(securityUtils.getUsuarioAutenticado()).thenReturn(usuario);
        when(ordenRepository.findById(99)).thenReturn(Optional.of(orden));
        when(umbralVencimientoProvider.obtenerMeses()).thenReturn(6);
        when(loteRepository.findByLote("L-001")).thenReturn(Optional.empty());
        when(loteRepository.save(any(Lote.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ordenRepository.save(any(OrdenCompra.class))).thenAnswer(inv -> inv.getArgument(0));

        RecepcionRequest.Linea rl = new RecepcionRequest.Linea();
        rl.setDetalleId(det.getId());
        rl.setCantidadRecibida(10);
        RecepcionRequest req = new RecepcionRequest();
        req.setLineas(List.of(rl));

        service.recepcionar(99, req);

        ArgumentCaptor<Lote> captor = ArgumentCaptor.forClass(Lote.class);
        verify(loteRepository).save(captor.capture());
        assertThat(captor.getValue().getPrecioVenta()).isEqualByComparingTo("18.00");
    }

    private OrdenCompra ordenCompraBase() {
        DetalleOrdenCompra det = new DetalleOrdenCompra();
        det.setId(1);
        det.setProducto(producto);
        det.setCantidadSolicitada(10);
        det.setPrecioCompraEstimado(new BigDecimal("2.50"));
        det.setLote("L-001");
        det.setFechaVencimiento(LocalDate.now().plusMonths(8));
        det.setCantidadRecibida(0);

        OrdenCompra orden = new OrdenCompra();
        orden.setId(99);
        orden.setProveedor(proveedor);
        orden.setUsuario(usuario);
        orden.setEstado(OrdenCompra.EstadoOrden.borrador);
        orden.setNumeroFactura("F-001");
        orden.setTotal(new BigDecimal("25.00"));
        orden.setDetalles(new ArrayList<>(List.of(det)));
        det.setOrdenCompra(orden);
        return orden;
    }
}
