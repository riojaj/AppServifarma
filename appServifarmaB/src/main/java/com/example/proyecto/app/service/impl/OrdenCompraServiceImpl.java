package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.ActualizarOrdenCompraRequest;
import com.example.proyecto.app.dto.request.ItemReposicionRequest;
import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.request.UbicacionCantidad;
import com.example.proyecto.app.dto.response.EnvioOrdenResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.dto.response.UmbralVencimientoResponse;
import com.example.proyecto.app.entity.*;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import com.example.proyecto.app.entity.OrdenCompra.EstadoOrden;
import com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.PermisoDenegadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.OrdenCompraMapper;
import com.example.proyecto.app.repository.DetalleOrdenCompraRepository;
import com.example.proyecto.app.repository.HistorialCostoRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import com.example.proyecto.app.repository.OrdenCompraRepository;
import com.example.proyecto.app.repository.ParametroSistemaRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.repository.ProveedorRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.EnvioCorreoService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.OrdenCompraService;
import com.example.proyecto.app.service.ReposicionService;
import com.example.proyecto.app.util.OrdenCompraPdfGenerator;
import com.example.proyecto.app.util.PlantillaCorreo;
import com.example.proyecto.app.util.SecurityUtils;
import com.example.proyecto.app.util.UmbralVencimientoProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OrdenCompraServiceImpl implements OrdenCompraService {

    private final OrdenCompraRepository ordenRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoRepository productoRepository;
    private final ParametroSistemaRepository parametroRepository;
    private final DetalleOrdenCompraRepository detalleOrdenCompraRepository;
    private final ReposicionService reposicionService;
    private final SecurityUtils securityUtils;
    private final OrdenCompraPdfGenerator pdfGenerator;
    private final EnvioCorreoService envioCorreoService;
    private final OrdenCompraMapper ordenCompraMapper;
    private final LoteRepository loteRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final HistorialCostoRepository historialCostoRepository;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final UmbralVencimientoProvider umbralVencimientoProvider;
    private final LoteStockService loteStockService;

    // ------------------------------------------------------------------ crear

    @Override
    public List<OrdenCompraResponse> crearDesdeReposicion(List<ItemReposicionRequest> items) {
        List<ItemReposicionRequest> validos = items == null ? List.of() : items.stream()
                .filter(i -> i.getCantidad() != null && i.getCantidad() > 0).toList();
        if (validos.isEmpty()) throw bad("No hay productos con cantidad mayor a 0.");

        // Una orden por proveedor
        Map<Integer, List<ItemReposicionRequest>> porProveedor = new LinkedHashMap<>();
        for (ItemReposicionRequest i : validos) {
            if (i.getProductoId() == null || i.getProveedorId() == null) {
                throw bad("Hay productos sin proveedor asignado.");
            }
            porProveedor.computeIfAbsent(i.getProveedorId(), k -> new ArrayList<>()).add(i);
        }

        Usuario usuario = securityUtils.getUsuarioAutenticado();
        List<OrdenCompraResponse> creadas = new ArrayList<>();

        for (Map.Entry<Integer, List<ItemReposicionRequest>> entry : porProveedor.entrySet()) {
            Proveedor proveedor = proveedorRepository.findById(entry.getKey())
                    .orElseThrow(() -> bad("Proveedor no encontrado: " + entry.getKey()));

            OrdenCompra orden = new OrdenCompra();
            orden.setProveedor(proveedor);
            orden.setUsuario(usuario);
            orden.setEstado(EstadoOrden.borrador);

            for (ItemReposicionRequest item : entry.getValue()) {
                Producto producto = productoRepository.findById(item.getProductoId())
                        .orElseThrow(() -> bad("Producto no encontrado: " + item.getProductoId()));

                DetalleOrdenCompra d = new DetalleOrdenCompra();
                d.setOrdenCompra(orden);
                d.setProducto(producto);
                d.setCantidadSolicitada(item.getCantidad());
                // El precio se calcula en el servidor, no se confía en el que manda el navegador
                d.setPrecioCompraEstimado(reposicionService.precioEstimado(producto, proveedor));
                orden.getDetalles().add(d);
            }
            recalcularTotal(orden);
            ordenRepository.save(orden);
            log.info("Orden {} creada para proveedor {} (total {})", orden.getId(), proveedor.getRazonSocial(), orden.getTotal());
            creadas.add(toResponse(orden));
        }
        return creadas;
    }

    // ------------------------------------------------------------ consultar

    @Override
    @Transactional(readOnly = true)
    public List<OrdenCompraResponse> listar(String estado) {
        List<OrdenCompra> ordenes;
        if (estado == null || estado.isBlank()) {
            ordenes = ordenRepository.findAllByOrderByFechaCreacionDesc();
        } else {
            ordenes = ordenRepository.findByEstadoOrderByFechaCreacionDesc(parseEstado(estado));
        }
        return ordenes.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrdenCompraResponse obtener(Integer id) {
        return toResponse(buscar(id));
    }

    // ------------------------------------------------------------- guardar

    @Override
    public OrdenCompraResponse actualizar(Integer id, ActualizarOrdenCompraRequest req) {
        OrdenCompra orden = buscar(id);
        exigirBorrador(orden);

        orden.setNotas(req.getNotas() == null || req.getNotas().isBlank() ? null : req.getNotas().trim());

        if (req.getLineas() != null) {
            Map<Integer, ActualizarOrdenCompraRequest.Linea> porId = new HashMap<>();
            req.getLineas().forEach(l -> porId.put(l.getDetalleId(), l));

            Iterator<DetalleOrdenCompra> it = orden.getDetalles().iterator();
            while (it.hasNext()) {
                DetalleOrdenCompra d = it.next();
                ActualizarOrdenCompraRequest.Linea l = porId.get(d.getId());
                if (l == null) continue;
                // RF31: no se puede borrar ni reducir por debajo de lo ya recibido.
                int recibido = d.getCantidadRecibida() == null ? 0 : d.getCantidadRecibida();
                if (l.getCantidad() == null || l.getCantidad() <= 0) {
                    if (recibido > 0) {
                        throw bad("La línea de " + d.getProducto().getNombre()
                                + " ya recibió " + recibido + " unidad(es); no se puede eliminar.");
                    }
                    it.remove(); // orphanRemoval borra la línea
                    continue;
                }
                if (l.getCantidad() < recibido) {
                    throw bad("La línea de " + d.getProducto().getNombre() + " ya recibió " + recibido
                            + " unidad(es); la cantidad no puede bajar de ese valor.");
                }
                d.setCantidadSolicitada(l.getCantidad());
                if (l.getPrecio() != null) {
                    if (l.getPrecio().signum() < 0) throw bad("El precio no puede ser negativo.");
                    d.setPrecioCompraEstimado(l.getPrecio().setScale(2, RoundingMode.HALF_UP));
                }
            }
        }
        if (orden.getDetalles().isEmpty()) {
            throw bad("La orden debe tener al menos un producto. Si no la necesitas, anúlala.");
        }
        recalcularTotal(orden);
        return toResponse(ordenRepository.save(orden));
    }

    // ----------------------------------------------------------------- pdf

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdf(Integer id) {
        return pdfGenerator.generar(buscar(id));
    }

    // --------------------------------------------------------------- enviar

    @Override
    public EnvioOrdenResponse enviar(Integer id, String canal) {
        OrdenCompra orden = buscar(id);
        exigirBorrador(orden);

        String c = canal == null ? "" : canal.trim().toUpperCase();
        EnvioOrdenResponse respuesta = switch (c) {
            case "EMAIL" -> enviarPorEmail(orden);
            case "WHATSAPP" -> enviarPorWhatsapp(orden);
            default -> throw bad("Canal de envío no válido (use EMAIL o WHATSAPP).");
        };

        orden.setEstado(EstadoOrden.enviada);
        orden.setFechaEnvio(LocalDateTime.now());
        orden.setCanalEnvio(c);
        ordenRepository.save(orden);
        auditarEnvio(AuditoriaEvento.Accion.ORDEN_COMPRA_ENVIADA, orden, c, false);
        return respuesta;
    }

    @Override
    public EnvioOrdenResponse reenviar(Integer id, String canal, boolean confirmar) {
        OrdenCompra orden = buscar(id);
        if (!confirmar) {
            throw bad("Debe confirmar el reenvío de la orden.");
        }
        if (orden.getEstado() != EstadoOrden.enviada) {
            throw bad("Solo se pueden reenviar órdenes que ya fueron enviadas.");
        }

        String c = canal == null ? "" : canal.trim().toUpperCase();
        EnvioOrdenResponse respuesta = switch (c) {
            case "EMAIL" -> enviarPorEmail(orden);
            case "WHATSAPP" -> enviarPorWhatsapp(orden);
            default -> throw bad("Canal de envío no válido (use EMAIL o WHATSAPP).");
        };

        orden.setFechaEnvio(LocalDateTime.now());
        orden.setCanalEnvio(c);
        ordenRepository.save(orden);
        auditarEnvio(AuditoriaEvento.Accion.ORDEN_COMPRA_REENVIADA, orden, c, true);
        return respuesta;
    }

    private EnvioOrdenResponse enviarPorEmail(OrdenCompra orden) {
        String destino = orden.getProveedor().getEmail();
        if (destino == null || destino.isBlank()) {
            throw bad("El proveedor no tiene correo registrado.");
        }
        String numero = OrdenCompraPdfGenerator.numero(orden);
        byte[] pdf = pdfGenerator.generar(orden);
        String asunto = "Orden de compra " + numero + " - " + empresa();
        String html = cuerpoHtml(orden);
        String texto = cuerpoTexto(orden);
        // La fecha/hora permite que un reenvío explícito use una clave nueva.
        String clave = "OC_" + orden.getId() + "_"
                + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));

        try {
            CorreoCola encolado = envioCorreoService.encolar(TipoCorreo.ORDEN_COMPRA, destino.trim(),
                    asunto, html, texto, clave, "ORDEN:" + orden.getId(), pdf,
                    "OrdenCompra-" + numero + ".pdf", "application/pdf");
            if (encolado == null) {
                throw bad("No se pudo encolar el correo de la orden.");
            }
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al encolar la orden {}", orden.getId(), e);
            throw bad("No se pudo encolar el correo de la orden.");
        }

        log.info("Orden {} encolada para envío por correo a {}", orden.getId(), destino);
        return new EnvioOrdenResponse("EMAIL", null,
                "Orden encolada para envío por correo a " + destino);
    }

    private void auditarEnvio(AuditoriaEvento.Accion accion, OrdenCompra orden,
                              String canal, boolean reenvio) {
        String destino = "EMAIL".equals(canal) ? orden.getProveedor().getEmail() : "WHATSAPP";
        auditoriaRegistroService.registrar(
                accion, "COMPRAS",
                (reenvio ? "Reenvío de orden de compra " : "Envío de orden de compra ")
                        + OrdenCompraPdfGenerator.numero(orden) + " - "
                        + orden.getProveedor().getRazonSocial(),
                null,
                "canal=" + canal + ", destinatario=" + destino + ", total=" + orden.getTotal(),
                "ORDEN:" + orden.getId());
    }

    private EnvioOrdenResponse enviarPorWhatsapp(OrdenCompra orden) {
        String numero = normalizarCelular(orden.getProveedor().getTelefono());
        String texto = URLEncoder.encode(cuerpoTexto(orden), StandardCharsets.UTF_8).replace("+", "%20");
        String url = "https://wa.me/" + numero + "?text=" + texto;
        return new EnvioOrdenResponse("WHATSAPP", url, "Se abrió WhatsApp con la orden lista para enviar.");
    }

    /** Deja solo dígitos y agrega el prefijo 51 (Perú) a celulares de 9 dígitos. */
    private String normalizarCelular(String telefono) {
        String digitos = telefono == null ? "" : telefono.replaceAll("\\D", "");
        if (digitos.length() == 9 && digitos.startsWith("9")) return "51" + digitos;
        if (digitos.length() == 11 && digitos.startsWith("519")) return digitos;
        throw bad(
                "El teléfono del proveedor no parece un celular válido (9 dígitos que empiecen con 9).");
    }

    private String cuerpoHtml(OrdenCompra orden) {
        String contacto = orden.getProveedor().getContacto();
        StringBuilder contenido = new StringBuilder();
        contenido.append("<p style=\"margin:0 0 14px;\">Hola")
                .append(contacto == null || contacto.isBlank() ? "" : " " + PlantillaCorreo.escapar(contacto))
                .append(", le saluda ").append(PlantillaCorreo.escapar(empresa())).append(".</p>")
                .append("<p style=\"margin:0 0 14px;\">Solicitamos la siguiente orden de compra <strong>")
                .append(PlantillaCorreo.escapar(OrdenCompraPdfGenerator.numero(orden)))
                .append("</strong>:</p>")
                .append("<p style=\"margin:0 0 14px;\"><strong>Fecha:</strong> ")
                .append(fecha(orden.getFechaCreacion())).append("</p>");

        List<String[]> filas = new ArrayList<>();
        for (DetalleOrdenCompra d : orden.getDetalles()) {
            BigDecimal subtotal = d.getPrecioCompraEstimado()
                    .multiply(BigDecimal.valueOf(d.getCantidadSolicitada()));
            filas.add(new String[]{
                    String.valueOf(d.getCantidadSolicitada()),
                    d.getProducto().getNombre(),
                    moneda(d.getPrecioCompraEstimado()),
                    moneda(subtotal)
            });
        }
        contenido.append(PlantillaCorreo.tabla(
                new String[]{"Cantidad", "Producto", "Precio unit.", "Subtotal"}, filas));
        contenido.append("<p style=\"margin:0 0 14px;font-size:15px;\"><strong>Total estimado: ")
                .append(moneda(orden.getTotal())).append("</strong></p>");
        if (orden.getNotas() != null && !orden.getNotas().isBlank()) {
            contenido.append("<p style=\"margin:0 0 14px;\"><strong>Notas:</strong> ")
                    .append(PlantillaCorreo.escapar(orden.getNotas())).append("</p>");
        }
        contenido.append("<p style=\"margin:0;\">Quedamos atentos a su confirmación. Gracias.</p>");
        return PlantillaCorreo.envolver(empresa(),
                "Orden de compra " + OrdenCompraPdfGenerator.numero(orden), contenido.toString());
    }

    private String moneda(BigDecimal valor) {
        BigDecimal seguro = valor == null ? BigDecimal.ZERO : valor;
        return "S/ " + seguro.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String fecha(LocalDateTime valor) {
        return valor == null ? "-" : valor.format(
                java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private String cuerpoTexto(OrdenCompra orden) {
        StringBuilder sb = new StringBuilder();
        String contacto = orden.getProveedor().getContacto();
        sb.append("Hola").append(contacto == null || contacto.isBlank() ? "" : " " + contacto)
          .append(", le saluda ").append(empresa()).append(".\n")
          .append("Solicitamos la siguiente orden de compra ").append(OrdenCompraPdfGenerator.numero(orden))
          .append(":\n")
          .append("Fecha: ").append(fecha(orden.getFechaCreacion())).append("\n\n");
        for (DetalleOrdenCompra d : orden.getDetalles()) {
            sb.append("- ").append(d.getCantidadSolicitada()).append(" x ").append(d.getProducto().getNombre())
              .append(" (S/ ").append(d.getPrecioCompraEstimado()).append(" c/u)\n");
        }
        sb.append("\nTotal estimado: S/ ").append(orden.getTotal()).append("\n");
        if (orden.getNotas() != null && !orden.getNotas().isBlank()) sb.append("Notas: ").append(orden.getNotas()).append("\n");
        sb.append("\nQuedamos atentos a su confirmación. Gracias.");
        return sb.toString();
    }

    private String empresa() {
        return parametroRepository.findValorByClave("RAZON_SOCIAL").orElse("ServiFarma");
    }

    // --------------------------------------------------------------- anular

    @Override
    public OrdenCompraResponse anular(Integer id) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() == EstadoOrden.recibida || orden.getEstado() == EstadoOrden.anulada) {
            throw bad("Una orden " + orden.getEstado() + " no se puede anular.");
        }
        orden.setEstado(EstadoOrden.anulada);
        return toResponse(ordenRepository.save(orden));
    }

    // ================================================ RF31: registrar compra

    @Override
    @Transactional
    public OrdenCompraResponse crearCompra(RegistroCompraRequest req) {
        if (req == null || req.getLineas() == null || req.getLineas().isEmpty()) {
            throw bad("La compra debe tener al menos un producto.");
        }
        if (req.getProveedorId() == null) {
            throw bad("Debe indicar el proveedor de la compra.");
        }
        Proveedor proveedor = proveedorRepository.findById(req.getProveedorId())
                .orElseThrow(() -> noEncontrada("Proveedor no encontrado: " + req.getProveedorId()));

        // RF31: la misma factura/guía no puede registrarse dos veces para un proveedor.
        String factura = req.getNumeroFactura() == null || req.getNumeroFactura().trim().isEmpty()
                ? null : req.getNumeroFactura().trim();
        if (factura != null && (ordenRepository.existsByProveedorIdAndNumeroFactura(proveedor.getId(), factura)
                || loteRepository.existsByProveedorIdAndNumeroFactura(proveedor.getId(), factura))) {
            throw new DuplicadoException("La factura/guía N° " + factura
                    + " ya fue registrada para el proveedor " + proveedor.getRazonSocial());
        }

        Usuario usuario = securityUtils.getUsuarioAutenticado();
        OrdenCompra orden = ordenCompraMapper.toEntity(req);
        orden.setProveedor(proveedor);
        orden.setUsuario(usuario);
        orden.setNumeroFactura(factura);
        orden.setEstado(EstadoOrden.borrador);
        orden.setNotas(req.getNotas() == null || req.getNotas().isBlank() ? null : req.getNotas().trim());

        for (RegistroCompraRequest.Linea linea : req.getLineas()) {
            validarLineaCompra(linea);
            Producto producto = productoRepository.findById(linea.getProductoId())
                    .orElseThrow(() -> noEncontrada("Producto no encontrado: " + linea.getProductoId()));
            if (!linea.getFechaVencimiento().isAfter(LocalDate.now())) {
                throw bad("La fecha de vencimiento de '" + producto.getNombre() + "' debe ser una fecha futura.");
            }
            validarVencimiento(linea.getFechaVencimiento());

            DetalleOrdenCompra detalle = ordenCompraMapper.toDetalle(linea);
            detalle.setOrdenCompra(orden);
            detalle.setProducto(producto);
            if (linea.getPrecioVenta() != null) {
                detalle.setPrecioVenta(linea.getPrecioVenta().setScale(2, RoundingMode.HALF_UP));
            }
            orden.getDetalles().add(detalle);
        }
        recalcularTotal(orden);
        OrdenCompra guardada = ordenRepository.save(orden);

        // Factura automática: si no se indicó un número de factura/guía, se
        // genera uno correlativo interno (F001-########) para que el ingreso de
        // lotes siempre quede identificado, sin obligar a digitarlo.
        if (factura == null) {
            factura = formatoFacturaAutomatica(guardada.getId());
            guardada.setNumeroFactura(factura);
            guardada = ordenRepository.save(guardada);
        }

        // Código de lote automático (estándar LOTE-año-secuencia): si una línea
        // llega sin código, se genera aquí con la secuencia del detalle. El
        // campo no es editable en la pantalla de Gestión de Compras.
        boolean loteGenerado = false;
        int secuenciaFallback = -1;
        for (DetalleOrdenCompra detalle : guardada.getDetalles()) {
            if (detalle.getLote() == null || detalle.getLote().isBlank()) {
                if (detalle.getId() != null) {
                    detalle.setLote(formatoCodigoLote(detalle.getId()));
                } else {
                    if (secuenciaFallback < 0) {
                        secuenciaFallback = detalleOrdenCompraRepository.findTopByOrderByIdDesc()
                                .map(d -> d.getId() == null ? 0 : d.getId()).orElse(0);
                    }
                    detalle.setLote(formatoCodigoLote(++secuenciaFallback));
                }
                loteGenerado = true;
            }
        }
        if (loteGenerado) {
            guardada = ordenRepository.save(guardada);
        }

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.COMPRA_REGISTRADA, "COMPRAS",
                "Compra registrada: factura/guía " + (factura == null ? "N/A" : factura)
                        + " - " + proveedor.getRazonSocial(),
                null,
                "total=" + guardada.getTotal() + ", lineas=" + guardada.getDetalles().size(),
                "ORDEN:" + guardada.getId());
        log.info("Compra registrada: id={}, proveedor={}, factura={}, lineas={}",
                guardada.getId(), proveedor.getRazonSocial(), factura, guardada.getDetalles().size());
        return toResponse(guardada);
    }

    // =========================================== RF31: recepción de mercadería

    @Override
    @Transactional
    public OrdenCompraResponse recepcionar(Integer id, RecepcionRequest req) {
        OrdenCompra orden = buscar(id);
        if (orden.getEstado() == EstadoOrden.anulada) {
            throw bad("Una compra anulada no puede recibir mercadería.");
        }
        if (orden.getEstado() == EstadoOrden.recibida) {
            throw bad("La compra ya fue recibida en su totalidad.");
        }
        if (req == null || req.getLineas() == null || req.getLineas().isEmpty()) {
            throw bad("Debe indicar las cantidades recibidas en esta entrega.");
        }

        // Se resuelve el detalle de cada línea ANTES de tocar nada, para fallar con un mensaje claro.
        Map<Integer, RecepcionRequest.Linea> porDetalle = new LinkedHashMap<>();
        Map<Integer, DetalleOrdenCompra> detalles = new LinkedHashMap<>();
        for (RecepcionRequest.Linea linea : req.getLineas()) {
            if (linea.getDetalleId() == null) {
                throw bad("Hay líneas de recepción sin detalle asociado.");
            }
            if (linea.getCantidadRecibida() == null || linea.getCantidadRecibida() <= 0) {
                throw bad("Las cantidades recibidas deben ser mayores a cero.");
            }
            DetalleOrdenCompra detalle = orden.getDetalles().stream()
                    .filter(d -> d.getId().equals(linea.getDetalleId()))
                    .findFirst()
                    .orElseThrow(() -> noEncontrada("La línea " + linea.getDetalleId()
                            + " no pertenece a la compra " + id + "."));
            if (linea.getCantidadRecibida() > detalle.pendiente()) {
                throw bad("La línea de " + detalle.getProducto().getNombre() + " solo tiene "
                        + detalle.pendiente() + " unidad(es) pendiente(es); no se puede recibir "
                        + linea.getCantidadRecibida() + ".");
            }
            porDetalle.put(detalle.getId(), linea);
            detalles.put(detalle.getId(), detalle);
        }

        Usuario usuario = securityUtils.getUsuarioAutenticado();
        for (Map.Entry<Integer, DetalleOrdenCompra> entry : detalles.entrySet()) {
            RecepcionRequest.Linea linea = porDetalle.get(entry.getKey());
            DetalleOrdenCompra detalle = entry.getValue();
            aplicarFallbackLinea(detalle, linea); // órdenes antiguas sin lote/vencimiento
            validarVencimiento(detalle.getFechaVencimiento());
            BigDecimal precioVenta = linea.getPrecioVenta() != null
                    ? linea.getPrecioVenta().setScale(2, RoundingMode.HALF_UP)
                    : detalle.getPrecioVenta();
            if (precioVenta != null && precioVenta.signum() < 0) {
                throw bad("El precio de venta no puede ser negativo.");
            }
            recepcionarDetalle(orden, detalle, linea.getCantidadRecibida(), usuario, precioVenta, linea);
        }

        boolean completa = orden.getDetalles().stream().allMatch(d -> d.pendiente() == 0);
        if (completa) {
            orden.setEstado(EstadoOrden.recibida);
        }
        OrdenCompra guardada = ordenRepository.save(orden);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.RECEPCION_MERCADERIA, "COMPRAS",
                "Recepción de mercadería de la compra " + orden.getId() + " ("
                        + (completa ? "completa" : "parcial") + ") - "
                        + orden.getProveedor().getRazonSocial(),
                null,
                "lineas=" + porDetalle.size() + ", pendientesRestantes=" + pendientesTotales(orden)
                        + ", estado=" + guardada.getEstado()
                        + ", factura=" + (guardada.getNumeroFactura() == null ? "N/A" : guardada.getNumeroFactura()),
                "ORDEN:" + guardada.getId());
        log.info("Recepción registrada para la compra {}: {} (estado {})",
                guardada.getId(), completa ? "completa" : "parcial", guardada.getEstado());
        return toResponse(guardada);
    }

    /** Estándar de la factura automática: F001-######## (secuencia de 8 dígitos = id de la orden). */
    static String formatoFacturaAutomatica(Integer id) {
        return String.format(Locale.ROOT, "F001-%08d", id);
    }

    @Override
    @Transactional(readOnly = true)
    public String siguienteNumeroFactura() {
        int siguienteId = ordenRepository.findTopByOrderByIdDesc()
                .map(o -> o.getId() == null ? 0 : o.getId())
                .orElse(0) + 1;
        return formatoFacturaAutomatica(siguienteId);
    }

    /** Estándar de códigos automáticos: PREFIJO-año-secuencia de 6 dígitos. */
    static String formatoCodigoLote(Integer secuencia) {
        return String.format(Locale.ROOT, "LOTE-%04d-%06d", LocalDate.now().getYear(), secuencia);
    }

    @Override
    @Transactional(readOnly = true)
    public String siguienteCodigoLote() {
        int siguiente = detalleOrdenCompraRepository.findTopByOrderByIdDesc()
                .map(d -> d.getId() == null ? 0 : d.getId())
                .orElse(0) + 1;
        return formatoCodigoLote(siguiente);
    }

    @Override
    @Transactional(readOnly = true)
    public UmbralVencimientoResponse obtenerUmbralVencimiento() {
        int meses = umbralMesesVencimiento();
        return new UmbralVencimientoResponse(meses,
                "Los lotes que vencen en menos de " + meses + " meses requieren autorización de un administrador.");
    }

    // --------------------------------------------------------- helpers RF31

    private void validarLineaCompra(RegistroCompraRequest.Linea linea) {
        if (linea.getProductoId() == null) throw bad("Hay líneas de compra sin producto.");
        if (linea.getCantidad() == null || linea.getCantidad() <= 0) {
            throw bad("La cantidad debe ser mayor a cero.");
        }
        // El código de lote es automático (LOTE-año-secuencia): si viene vacío
        // se genera en crearCompra; solo se normaliza cuando viene indicado.
        if (linea.getFechaVencimiento() == null) {
            throw bad("Cada producto debe indicar la fecha de vencimiento.");
        }
        if (linea.getCostoUnitario() == null || linea.getCostoUnitario().signum() <= 0) {
            throw bad("El costo unitario debe ser mayor a cero.");
        }
        if (linea.getPrecioVenta() != null && linea.getPrecioVenta().signum() < 0) {
            throw bad("El precio de venta no puede ser negativo.");
        }
        if (linea.getLote() != null) linea.setLote(linea.getLote().trim());
    }

    /** Las órdenes creadas antes de RF31 no traen lote/vencimiento: se completan desde el request. */
    private void aplicarFallbackLinea(DetalleOrdenCompra detalle, RecepcionRequest.Linea linea) {
        if (detalle.getLote() == null || detalle.getLote().isBlank()) {
            if (linea.getLote() == null || linea.getLote().trim().isEmpty()) {
                throw bad("La línea de " + detalle.getProducto().getNombre()
                        + " no tiene código de lote; indíquelo en la recepción.");
            }
            detalle.setLote(linea.getLote().trim());
        }
        if (detalle.getFechaVencimiento() == null) {
            if (linea.getFechaVencimiento() == null) {
                throw bad("La línea de " + detalle.getProducto().getNombre()
                        + " no tiene fecha de vencimiento; indíquela en la recepción.");
            }
            detalle.setFechaVencimiento(linea.getFechaVencimiento());
        }
        if (!detalle.getFechaVencimiento().isAfter(LocalDate.now())) {
            throw bad("La fecha de vencimiento de " + detalle.getProducto().getNombre() + " ya pasó.");
        }
    }

    /**
     * RF31: bloquea los lotes que vencen en menos del umbral configurado en
     * parametros_sistema. Solo el rol 'admin' puede autorizar la excepción;
     * el resto de los usuarios recibe PermisoDenegadoException (403).
     */
    private void validarVencimiento(LocalDate fechaVencimiento) {
        long meses = ChronoUnit.MONTHS.between(LocalDate.now(), fechaVencimiento);
        int umbral = umbralMesesVencimiento();
        if (meses < umbral) {
            if (!securityUtils.hasRole("admin")) {
                throw new PermisoDenegadoException("El lote vence en " + meses + " mes(es), menos de los "
                        + umbral + " meses requeridos. Solo un administrador puede autorizar esta recepción.");
            }
            log.warn("Recepción con vencimiento corto autorizada por administrador: {} meses (umbral {})",
                    meses, umbral);
        }
    }

    /**
     * Lee el umbral desde parametros_sistema (insert idempotente si no existe).
     * La lógica vive en UmbralVencimientoProvider, compartida con LoteServiceImpl.
     */
    private int umbralMesesVencimiento() {
        return umbralVencimientoProvider.obtenerMeses();
    }

    /**
     * Crea o fusiona el lote, registra el movimiento de stock tipo 'compra'
     * y guarda el costo en el historial. Todo dentro de la transacción de la
     * recepción (sin llamadas externas) para cumplir el objetivo de < 2 s.
     */
    private void recepcionarDetalle(OrdenCompra orden, DetalleOrdenCompra detalle, int recibidas, Usuario usuario,
            BigDecimal precioVentaLinea, RecepcionRequest.Linea linea) {
        Producto producto = detalle.getProducto();
        Proveedor proveedor = orden.getProveedor();
        BigDecimal costo = detalle.getPrecioCompraEstimado();
        BigDecimal precioVenta = precioVentaLinea != null ? precioVentaLinea
                : (detalle.getPrecioVenta() != null ? detalle.getPrecioVenta()
                : (producto.getPrecioVentaActual() != null ? producto.getPrecioVentaActual() : BigDecimal.ZERO));
        if (precioVentaLinea != null) {
            detalle.setPrecioVenta(precioVentaLinea);
        }

        Lote lote = loteRepository.findByLote(detalle.getLote()).orElse(null);
        if (lote != null) {
            if (!Objects.equals(lote.getProducto().getId(), producto.getId())
                    || (lote.getProveedor() != null
                    && !Objects.equals(lote.getProveedor().getId(), proveedor.getId()))
                    || (lote.getProveedor() == null && proveedor != null)) {
                throw new DuplicadoException("El código de lote '" + detalle.getLote()
                        + "' ya existe y pertenece a otro producto o proveedor.");
            }
            lote.setPrecioCompra(costo);
            if (precioVentaLinea != null) {
                lote.setPrecioVenta(precioVentaLinea);
            }
            lote = loteRepository.save(lote);
        } else {
            lote = Lote.builder()
                    .producto(producto)
                    .proveedor(proveedor)
                    .lote(detalle.getLote())
                    .numeroFactura(orden.getNumeroFactura())
                    .fechaIngreso(LocalDate.now())
                    .fechaVencimiento(detalle.getFechaVencimiento())
                    .cantidad(0)
                    .precioCompra(costo)
                    .precioVenta(precioVenta)
                    .estado(Lote.EstadoLote.activo)
                    .build();
            lote = loteRepository.save(lote);
        }

        // RF36: el incremento de stock se aplica siempre a través de
        // LoteStockService, distribuyéndolo por ubicación.
        distribuirIngreso(lote, recibidas, linea, orden);

        movimientoStockRepository.save(MovimientoStock.builder()
                .lote(lote)
                .usuario(usuario)
                .tipoMovimiento(TipoMovimiento.compra)
                .cantidad(recibidas)
                .costoUnitario(costo)
                .observacion("Recepción de compra. Factura/guía: "
                        + (orden.getNumeroFactura() == null ? "N/A" : orden.getNumeroFactura()))
                .referenciaId(orden.getId())
                .build());

        historialCostoRepository.save(HistorialCosto.builder()
                .producto(producto)
                .proveedor(proveedor)
                .ordenCompra(orden)
                .numeroFactura(orden.getNumeroFactura())
                .lote(detalle.getLote())
                .costoUnitario(costo)
                .cantidad(recibidas)
                .build());

        detalle.setCantidadRecibida((detalle.getCantidadRecibida() == null ? 0 : detalle.getCantidadRecibida())
                + recibidas);
    }

    private void distribuirIngreso(Lote lote, int recibidas, RecepcionRequest.Linea linea,
                                   OrdenCompra orden) {
        String motivo = "Recepción de compra. Factura/guía: "
                + (orden.getNumeroFactura() == null ? "N/A" : orden.getNumeroFactura());
        List<UbicacionCantidad> distribucion = linea.getDistribucion();
        if (distribucion != null && !distribucion.isEmpty()) {
            int suma = distribucion.stream()
                    .mapToInt(item -> item.getCantidad() == null ? 0 : item.getCantidad())
                    .sum();
            if (suma != recibidas) {
                throw bad("La distribución por ubicación (" + suma
                        + ") debe sumar las unidades recibidas (" + recibidas + ").");
            }
            for (UbicacionCantidad item : distribucion) {
                if (item.getCantidad() != null && item.getCantidad() > 0) {
                    loteStockService.ingresar(lote.getId(), item.getUbicacionId(),
                            item.getCantidad(), motivo);
                }
            }
        } else {
            loteStockService.ingresar(lote.getId(), linea.getUbicacionId(), recibidas, motivo);
        }
    }

    private long pendientesTotales(OrdenCompra orden) {
        return orden.getDetalles().stream().mapToLong(DetalleOrdenCompra::pendiente).sum();
    }

    // -------------------------------------------------------------- helpers

    private OrdenCompra buscar(Integer id) {
        return ordenRepository.findById(id)
                .orElseThrow(() -> noEncontrada("Orden de compra no encontrada: " + id));
    }

    private void exigirBorrador(OrdenCompra o) {
        if (o.getEstado() != EstadoOrden.borrador) {
            throw bad("Solo las órdenes en borrador se pueden modificar o enviar.");
        }
    }

    private EstadoOrden parseEstado(String estado) {
        try {
            return EstadoOrden.valueOf(estado.trim().toLowerCase());
        } catch (IllegalArgumentException e) {
            throw bad("Estado no válido: " + estado);
        }
    }

    private void recalcularTotal(OrdenCompra orden) {
        BigDecimal total = orden.getDetalles().stream()
                .map(d -> d.getPrecioCompraEstimado().multiply(BigDecimal.valueOf(d.getCantidadSolicitada())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        orden.setTotal(total.setScale(2, RoundingMode.HALF_UP));
    }

    /** Error de negocio: el GlobalExceptionHandler lo devuelve como 400 con { mensaje }. */
    private BusinessException bad(String mensaje) {
        return new BusinessException(mensaje);
    }

    /** Recurso inexistente: el GlobalExceptionHandler lo devuelve como 404 con { mensaje }. */
    private ResourceNotFoundException noEncontrada(String mensaje) {
        return new ResourceNotFoundException(mensaje);
    }

    private OrdenCompraResponse toResponse(OrdenCompra o) {
        OrdenCompraResponse r = new OrdenCompraResponse();
        r.setId(o.getId());
        r.setNumero(OrdenCompraPdfGenerator.numero(o));
        r.setProveedorId(o.getProveedor().getId());
        r.setProveedorNombre(o.getProveedor().getRazonSocial());
        r.setProveedorEmail(o.getProveedor().getEmail());
        r.setProveedorTelefono(o.getProveedor().getTelefono());
        r.setUsuarioId(o.getUsuario().getId());
        r.setFechaCreacion(o.getFechaCreacion());
        r.setEstado(o.getEstado().name());
        r.setNumeroFactura(o.getNumeroFactura());
        r.setEstadoRecepcion(estadoRecepcion(o));
        r.setTotal(o.getTotal());
        r.setFechaEnvio(o.getFechaEnvio());
        r.setCanalEnvio(o.getCanalEnvio());
        r.setNotas(o.getNotas());
        r.setDetalles(o.getDetalles().stream().map(d -> {
            OrdenCompraResponse.Detalle x = new OrdenCompraResponse.Detalle();
            x.setId(d.getId());
            x.setProductoId(d.getProducto().getId());
            x.setProductoNombre(d.getProducto().getNombre());
            x.setCantidad(d.getCantidadSolicitada());
            x.setPrecio(d.getPrecioCompraEstimado());
            x.setSubtotal(d.getPrecioCompraEstimado().multiply(BigDecimal.valueOf(d.getCantidadSolicitada())));
            x.setLote(d.getLote());
            x.setFechaVencimiento(d.getFechaVencimiento());
            x.setPrecioVenta(d.getPrecioVenta());
            x.setCantidadRecibida(d.getCantidadRecibida() == null ? 0 : d.getCantidadRecibida());
            x.setPendiente(d.pendiente());
            return x;
        }).toList());
        return r;
    }

    /** Estado de recepción derivado de las cantidades recibidas (pendiente | parcial | recibida). */
    private String estadoRecepcion(OrdenCompra o) {
        long recibido = o.getDetalles().stream()
                .mapToLong(d -> d.getCantidadRecibida() == null ? 0 : d.getCantidadRecibida()).sum();
        long total = o.getDetalles().stream()
                .mapToLong(DetalleOrdenCompra::getCantidadSolicitada).sum();
        if (recibido == 0) return "pendiente";
        return recibido >= total ? "recibida" : "parcial";
    }
}
