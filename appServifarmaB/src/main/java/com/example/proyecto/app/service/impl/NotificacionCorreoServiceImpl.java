package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.Alerta;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.CorreoCola;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.event.CierreCajaEvent;
import com.example.proyecto.app.repository.AlertaRepository;
import com.example.proyecto.app.repository.CorreoColaRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.EnvioCorreoService;
import com.example.proyecto.app.service.NotificacionCorreoService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.util.PlantillaCorreo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificacionCorreoServiceImpl implements NotificacionCorreoService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String CLAVE_HORA_RESUMEN = "correo_hora_resumen";
    private static final String HORA_RESUMEN_DEFECTO = "07:00";
    private static final String CLAVE_RAZON_SOCIAL = "RAZON_SOCIAL";
    private static final String NOMBRE_BOTICA_DEFECTO = "ServiFarma";
    private static final int LIMITE_TABLA = 15;
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Pattern PATRON_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final List<Alerta.EstadoAlerta> ESTADOS_ACTIVOS = List.of(
            Alerta.EstadoAlerta.nueva, Alerta.EstadoAlerta.leida);
    private static final List<Alerta.TipoAlerta> TIPOS_RESUMEN = List.of(
            Alerta.TipoAlerta.LOTE_VENCIDO,
            Alerta.TipoAlerta.PROXIMO_VENCIMIENTO,
            Alerta.TipoAlerta.STOCK_BAJO);

    private final AlertaRepository alertaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CorreoColaRepository correoColaRepository;
    private final EnvioCorreoService envioCorreoService;
    private final ParametroSistemaService parametroSistemaService;
    private final AuditoriaRegistroService auditoriaRegistroService;

    private LocalDate ultimoAvisoSinCorreo;

    @Override
    public int enviarResumenAlertasDiario() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        if (ahora.toLocalTime().isBefore(horaResumen())) {
            log.debug("Resumen diario de alertas: aún no es la hora configurada");
            return 0;
        }

        List<Usuario> admins = administradoresConCorreo();
        if (admins.isEmpty()) {
            advertirSinCorreos("Resumen diario de alertas");
            return 0;
        }

        String fecha = ahora.format(FORMATO_FECHA);
        List<String> claves = clavesResumen(admins, fecha);
        if (claves.stream().allMatch(correoColaRepository::existsByClaveIdempotencia)) {
            log.debug("Resumen diario de alertas {} ya fue encolado", fecha);
            return 0;
        }

        List<Alerta> alertas = alertaRepository.findByEstadoInAndTipoIn(ESTADOS_ACTIVOS, TIPOS_RESUMEN);
        long criticas = alertas.stream()
                .filter(a -> a.getSeveridad() == Alerta.Severidad.CRITICA).count();
        long altas = alertas.stream()
                .filter(a -> a.getSeveridad() == Alerta.Severidad.ALTA).count();
        if (criticas == 0 && altas == 0) {
            log.debug("Resumen diario de alertas {} omitido: no hay alertas CRITICA ni ALTA", fecha);
            return 0;
        }

        String botica = nombreBotica();
        String asunto = "Resumen de alertas " + fecha + " - " + botica;
        String html = construirResumenHtml(alertas, ahora, botica);
        String texto = construirResumenTexto(alertas, ahora);
        String referencia = "RESUMEN_ALERTAS:" + fecha;

        int encolados = 0;
        for (int i = 0; i < admins.size(); i++) {
            Usuario admin = admins.get(i);
            String clave = claves.get(i);
            if (correoColaRepository.existsByClaveIdempotencia(clave)) {
                continue;
            }
            CorreoCola correo = envioCorreoService.encolarSeguro(TipoCorreo.RESUMEN_ALERTAS,
                    admin.getCorreo().trim(), asunto, html, texto, clave, referencia,
                    null, null, null);
            if (correo != null) {
                encolados++;
            }
        }

        if (encolados > 0) {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.CORREO_RESUMEN_ALERTAS_ENCOLADO, "CORREOS",
                    "Resumen diario de alertas encolado",
                    null,
                    "fecha=" + fecha + ", destinatarios=" + encolados
                            + ", criticas=" + criticas + ", altas=" + altas,
                    referencia);
            log.info("Resumen diario de alertas {} encolado para {} administrador(es); "
                    + "{} crítica(s), {} alta(s)", fecha, encolados, criticas, altas);
        }
        return encolados;
    }

    @Override
    public void enviarResumenCierreCaja(CierreCajaEvent evento) {
        if (evento == null || evento.getCajaId() == null) {
            log.warn("Cierre de caja sin datos suficientes para notificar por correo");
            return;
        }

        List<Usuario> admins = administradoresConCorreo();
        if (admins.isEmpty()) {
            log.warn("Cierre de caja {}: no hay administradores activos con correo; "
                    + "no se encola la notificación", evento.getCajaId());
            return;
        }

        String botica = nombreBotica();
        String fecha = evento.getFechaCierre() != null
                ? evento.getFechaCierre().format(FORMATO_FECHA)
                : LocalDateTime.now(ZONA).format(FORMATO_FECHA);
        String asunto = "Cierre de caja #" + evento.getCajaId() + " - " + fecha + " - " + botica;
        String html = construirCierreHtml(evento, botica);
        String texto = construirCierreTexto(evento);
        String base = "CIERRE_CAJA_" + evento.getCajaId();
        String referencia = "CAJA:" + evento.getCajaId();

        int encolados = 0;
        for (Usuario admin : admins) {
            String clave = claveConDestinatario(base, admins.size(), admin.getCorreo());
            if (correoColaRepository.existsByClaveIdempotencia(clave)) {
                continue;
            }
            CorreoCola correo = envioCorreoService.encolarSeguro(TipoCorreo.CIERRE_CAJA,
                    admin.getCorreo().trim(), asunto, html, texto, clave, referencia,
                    null, null, null);
            if (correo != null) {
                encolados++;
            }
        }

        if (encolados > 0) {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.CORREO_CIERRE_CAJA_ENCOLADO, "CORREOS",
                    "Resumen de cierre de caja encolado",
                    null,
                    "caja=" + evento.getCajaId() + ", destinatarios=" + encolados
                            + ", diferencia=" + moneda(evento.getDiferencia()),
                    referencia);
            log.info("Cierre de caja {} encolado para {} administrador(es)", evento.getCajaId(), encolados);
        }
    }

    private String construirResumenHtml(List<Alerta> alertas, LocalDateTime ahora, String botica) {
        List<Alerta> vencidos = filtrar(alertas, Alerta.TipoAlerta.LOTE_VENCIDO);
        List<Alerta> porVencer = filtrar(alertas, Alerta.TipoAlerta.PROXIMO_VENCIMIENTO);
        List<Alerta> stock = filtrar(alertas, Alerta.TipoAlerta.STOCK_BAJO);

        vencidos.sort(Comparator
                .comparingInt((Alerta a) -> pesoSeveridad(a.getSeveridad())).reversed()
                .thenComparing(Alerta::getFechaCreacion,
                        Comparator.nullsLast(Comparator.reverseOrder())));
        porVencer.sort(Comparator
                .comparingInt((Alerta a) -> a.getUmbral() == null ? Integer.MAX_VALUE : a.getUmbral())
                .thenComparing((Alerta a) -> pesoSeveridad(a.getSeveridad()), Comparator.reverseOrder())
                .thenComparing(Alerta::getFechaCreacion,
                        Comparator.nullsLast(Comparator.reverseOrder())));
        stock.sort(Comparator
                .comparingInt((Alerta a) -> pesoSeveridad(a.getSeveridad())).reversed()
                .thenComparing(Alerta::getFechaCreacion,
                        Comparator.nullsLast(Comparator.reverseOrder())));

        Map<Integer, Long> porUmbral = porVencer.stream().collect(Collectors.groupingBy(
                a -> a.getUmbral() == null ? 0 : a.getUmbral(),
                TreeMap::new,
                Collectors.counting()));
        long agotados = stock.stream()
                .filter(a -> a.getSeveridad() == Alerta.Severidad.CRITICA).count();
        long bajos = stock.size() - agotados;

        StringBuilder contenido = new StringBuilder();
        contenido.append("<p style=\"margin:0 0 16px;\">Alertas vigentes al ")
                .append(ahora.format(FORMATO_FECHA_HORA))
                .append(". Este resumen se genera automáticamente.</p>");
        contenido.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;margin:0 0 20px;font-size:13px;\">")
                .append(PlantillaCorreo.dato("Lotes vencidos", String.valueOf(vencidos.size())))
                .append(PlantillaCorreo.dato("Próximos a vencer", resumenUmbrales(porUmbral)))
                .append(PlantillaCorreo.dato("Stock bajo o agotado",
                        stock.size() + " (agotados: " + agotados + ", bajo mínimo: " + bajos + ")"))
                .append("</table>");

        contenido.append(seccion("Lotes vencidos", vencidos, false));
        contenido.append(seccion("Próximos a vencer", porVencer, true));
        contenido.append(seccion("Productos con stock bajo o agotado", stock, false));

        return PlantillaCorreo.envolver(botica, "Resumen de alertas", contenido.toString());
    }

    private String construirResumenTexto(List<Alerta> alertas, LocalDateTime ahora) {
        List<Alerta> vencidos = filtrar(alertas, Alerta.TipoAlerta.LOTE_VENCIDO);
        List<Alerta> porVencer = filtrar(alertas, Alerta.TipoAlerta.PROXIMO_VENCIMIENTO);
        List<Alerta> stock = filtrar(alertas, Alerta.TipoAlerta.STOCK_BAJO);
        vencidos.sort(Comparator.comparingInt((Alerta a) -> pesoSeveridad(a.getSeveridad())).reversed());
        porVencer.sort(Comparator.comparingInt(
                (Alerta a) -> a.getUmbral() == null ? Integer.MAX_VALUE : a.getUmbral()));
        stock.sort(Comparator.comparingInt((Alerta a) -> pesoSeveridad(a.getSeveridad())).reversed());

        long agotados = stock.stream()
                .filter(a -> a.getSeveridad() == Alerta.Severidad.CRITICA).count();
        Map<Integer, Long> porUmbral = porVencer.stream().collect(Collectors.groupingBy(
                a -> a.getUmbral() == null ? 0 : a.getUmbral(),
                TreeMap::new,
                Collectors.counting()));

        StringBuilder texto = new StringBuilder();
        texto.append("RESUMEN DE ALERTAS - ").append(ahora.format(FORMATO_FECHA_HORA)).append("\n")
                .append("Lotes vencidos: ").append(vencidos.size()).append("\n")
                .append("Próximos a vencer: ").append(resumenUmbrales(porUmbral)).append("\n")
                .append("Stock bajo o agotado: ").append(stock.size())
                .append(" (agotados: ").append(agotados)
                .append(", bajo mínimo: ").append(stock.size() - agotados).append(")\n");
        agregarSeccionTexto(texto, "LOTES VENCIDOS", vencidos, false);
        agregarSeccionTexto(texto, "PRÓXIMOS A VENCER", porVencer, true);
        agregarSeccionTexto(texto, "STOCK BAJO O AGOTADO", stock, false);
        return texto.toString();
    }

    private String construirCierreHtml(CierreCajaEvent evento, String botica) {
        BigDecimal diferencia = evento.getDiferencia() == null ? BigDecimal.ZERO : evento.getDiferencia();
        StringBuilder contenido = new StringBuilder();
        contenido.append("<p style=\"margin:0 0 16px;\">Se registró el cierre de la caja #")
                .append(evento.getCajaId()).append(".</p>");
        contenido.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;margin:0 0 20px;font-size:13px;\">")
                .append(PlantillaCorreo.dato("Apertura", fechaHora(evento.getFechaApertura())))
                .append(PlantillaCorreo.dato("Cierre", fechaHora(evento.getFechaCierre())))
                .append(PlantillaCorreo.dato("Usuario de apertura", valorTexto(evento.getUsuarioApertura())))
                .append(PlantillaCorreo.dato("Usuario de cierre", valorTexto(evento.getUsuarioCierre())))
                .append(PlantillaCorreo.dato("Monto de apertura", moneda(evento.getMontoApertura())))
                .append(PlantillaCorreo.dato("Ventas netas (después de devoluciones)",
                        moneda(evento.getTotalVentas())))
                .append(PlantillaCorreo.dato("Devoluciones aprobadas", moneda(evento.getTotalDevoluciones())))
                .append(PlantillaCorreo.dato("Ventas simuladas", moneda(evento.getTotalVentasSimuladas())))
                .append(PlantillaCorreo.dato("Efectivo esperado", moneda(evento.getTotalEfectivoEsperado())))
                .append(PlantillaCorreo.dato("Monto declarado", moneda(evento.getMontoDeclarado())))
                .append(PlantillaCorreo.datoDestacado("Diferencia", moneda(diferencia),
                        diferencia.compareTo(BigDecimal.ZERO) != 0))
                .append("</table>");

        List<String[]> filas = new ArrayList<>();
        if (evento.getTotalesPorMedioPago() != null) {
            evento.getTotalesPorMedioPago().forEach((medio, total) ->
                    filas.add(new String[]{medio, moneda(total)}));
        }
        contenido.append("<h2 style=\"margin:0 0 8px;font-size:16px;color:#243447;\">")
                .append("Totales por medio de pago</h2>")
                .append(PlantillaCorreo.tabla(new String[]{"Medio de pago", "Total"}, filas));

        if (diferencia.compareTo(BigDecimal.ZERO) != 0) {
            contenido.append("<p style=\"margin:0;padding:10px 12px;background:#fff3cd;")
                    .append("border:1px solid #ffe69c;border-radius:6px;color:#664d03;\">")
                    .append("Se detectó una diferencia en el efectivo. Revise el detalle del cierre.")
                    .append("</p>");
        }
        return PlantillaCorreo.envolver(botica, "Cierre de caja #" + evento.getCajaId(),
                contenido.toString());
    }

    private String construirCierreTexto(CierreCajaEvent evento) {
        StringBuilder texto = new StringBuilder();
        texto.append("CIERRE DE CAJA #").append(evento.getCajaId()).append("\n")
                .append("Apertura: ").append(fechaHora(evento.getFechaApertura())).append("\n")
                .append("Cierre: ").append(fechaHora(evento.getFechaCierre())).append("\n")
                .append("Usuario de apertura: ").append(valorTexto(evento.getUsuarioApertura())).append("\n")
                .append("Usuario de cierre: ").append(valorTexto(evento.getUsuarioCierre())).append("\n")
                .append("Monto de apertura: ").append(moneda(evento.getMontoApertura())).append("\n")
                .append("Ventas netas (después de devoluciones): ")
                .append(moneda(evento.getTotalVentas())).append("\n")
                .append("Devoluciones aprobadas: ").append(moneda(evento.getTotalDevoluciones())).append("\n")
                .append("Ventas simuladas: ").append(moneda(evento.getTotalVentasSimuladas())).append("\n")
                .append("Efectivo esperado: ").append(moneda(evento.getTotalEfectivoEsperado())).append("\n")
                .append("Monto declarado: ").append(moneda(evento.getMontoDeclarado())).append("\n")
                .append("Diferencia: ").append(moneda(evento.getDiferencia())).append("\n\n")
                .append("TOTALES POR MEDIO DE PAGO\n");
        if (evento.getTotalesPorMedioPago() == null || evento.getTotalesPorMedioPago().isEmpty()) {
            texto.append("- Sin registros.\n");
        } else {
            evento.getTotalesPorMedioPago().forEach((medio, total) ->
                    texto.append("- ").append(medio).append(": ").append(moneda(total)).append("\n"));
        }
        return texto.toString();
    }

    private String seccion(String titulo, List<Alerta> alertas, boolean conUmbral) {
        StringBuilder html = new StringBuilder();
        html.append("<h2 style=\"margin:22px 0 8px;font-size:16px;color:#243447;\">")
                .append(PlantillaCorreo.escapar(titulo))
                .append(" (").append(alertas.size()).append(")</h2>");
        List<String[]> filas = alertas.stream().limit(LIMITE_TABLA)
                .map(a -> conUmbral
                        ? new String[]{a.getUmbral() == null ? "-" : a.getUmbral() + " días",
                                valorTexto(a.getTitulo()), valorTexto(a.getMensaje())}
                        : new String[]{valorTexto(a.getTitulo()), valorTexto(a.getMensaje())})
                .toList();
        String[] cabeceras = conUmbral
                ? new String[]{"Vence en", "Alerta", "Detalle"}
                : new String[]{"Alerta", "Detalle"};
        html.append(PlantillaCorreo.tabla(cabeceras, filas));
        if (alertas.size() > LIMITE_TABLA) {
            html.append("<p style=\"margin:-8px 0 18px;color:#6c757d;\">y ")
                    .append(alertas.size() - LIMITE_TABLA)
                    .append(" alerta(s) más. Revise el centro de alertas para el detalle completo.</p>");
        }
        return html.toString();
    }

    private void agregarSeccionTexto(StringBuilder texto, String titulo,
                                     List<Alerta> alertas, boolean conUmbral) {
        texto.append("\n").append(titulo).append(" (").append(alertas.size()).append(")\n");
        if (alertas.isEmpty()) {
            texto.append("- Sin registros.\n");
            return;
        }
        alertas.stream().limit(LIMITE_TABLA).forEach(a -> {
            if (conUmbral) {
                texto.append("- [").append(a.getUmbral() == null ? "-" : a.getUmbral() + " días")
                        .append("] ");
            } else {
                texto.append("- ");
            }
            texto.append(valorTexto(a.getTitulo())).append(": ").append(valorTexto(a.getMensaje())).append("\n");
        });
        if (alertas.size() > LIMITE_TABLA) {
            texto.append("- y ").append(alertas.size() - LIMITE_TABLA).append(" más.\n");
        }
    }

    private List<Alerta> filtrar(List<Alerta> alertas, Alerta.TipoAlerta tipo) {
        return alertas.stream()
                .filter(a -> a.getTipo() == tipo)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private String resumenUmbrales(Map<Integer, Long> porUmbral) {
        if (porUmbral.isEmpty()) {
            return "Sin registros";
        }
        return porUmbral.entrySet().stream()
                .map(e -> "Hasta " + e.getKey() + " días: " + e.getValue())
                .collect(Collectors.joining(" | "));
    }

    private int pesoSeveridad(Alerta.Severidad severidad) {
        if (severidad == null) {
            return 0;
        }
        return switch (severidad) {
            case CRITICA -> 4;
            case ALTA -> 3;
            case MEDIA -> 2;
            case BAJA -> 1;
        };
    }

    private LocalTime horaResumen() {
        String valor = parametroSistemaService.obtenerValorPorClave(CLAVE_HORA_RESUMEN);
        if (valor == null || valor.isBlank()) {
            return parsearHora(HORA_RESUMEN_DEFECTO);
        }
        try {
            return LocalTime.parse(valor.trim(), FORMATO_HORA);
        } catch (DateTimeParseException e) {
            log.warn("Valor inválido para '{}': {}. Se usa {}", CLAVE_HORA_RESUMEN, valor,
                    HORA_RESUMEN_DEFECTO);
            return parsearHora(HORA_RESUMEN_DEFECTO);
        }
    }

    private LocalTime parsearHora(String valor) {
        return LocalTime.parse(valor, FORMATO_HORA);
    }

    private void advertirSinCorreos(String contexto) {
        LocalDate hoy = LocalDate.now(ZONA);
        if (!hoy.equals(ultimoAvisoSinCorreo)) {
            log.warn("{}: no hay administradores activos con correo configurado; no se envía nada",
                    contexto);
            ultimoAvisoSinCorreo = hoy;
        }
    }

    private List<Usuario> administradoresConCorreo() {
        return usuarioRepository.findAdminsActivosConCorreo().stream()
                .filter(u -> correoValido(u.getCorreo()))
                .collect(Collectors.toMap(
                        u -> u.getCorreo().trim().toLowerCase(Locale.ROOT),
                        u -> u,
                        (a, b) -> a,
                        LinkedHashMap::new))
                .values().stream().toList();
    }

    private boolean correoValido(String correo) {
        return correo != null && !correo.isBlank() && PATRON_EMAIL.matcher(correo.trim()).matches();
    }

    private List<String> clavesResumen(List<Usuario> admins, String fecha) {
        String base = "RESUMEN_ALERTAS_" + fecha;
        return admins.stream()
                .map(u -> claveConDestinatario(base, admins.size(), u.getCorreo()))
                .toList();
    }

    private String claveConDestinatario(String base, int totalDestinatarios, String correo) {
        if (totalDestinatarios <= 1) {
            return base;
        }
        String normalizado = correo.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]", "_");
        return base + "_" + normalizado;
    }

    private String nombreBotica() {
        String valor = parametroSistemaService.obtenerValorPorClave(CLAVE_RAZON_SOCIAL);
        return valor == null || valor.isBlank() ? NOMBRE_BOTICA_DEFECTO : valor.trim();
    }

    private String moneda(BigDecimal valor) {
        BigDecimal seguro = valor == null ? BigDecimal.ZERO : valor;
        return "S/ " + seguro.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String fechaHora(LocalDateTime valor) {
        return valor == null ? "-" : valor.format(FORMATO_FECHA_HORA);
    }

    private String valorTexto(String valor) {
        return valor == null || valor.isBlank() ? "-" : valor.trim();
    }
}
