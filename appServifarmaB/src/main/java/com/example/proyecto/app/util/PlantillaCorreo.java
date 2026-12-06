package com.example.proyecto.app.util;

import java.util.List;

/**
 * Construcción de correos HTML con estilos en línea (RF40).
 * El proyecto no usa un motor de plantillas, así que se reutiliza este
 * compositor para mantener una apariencia consistente sin dependencias nuevas.
 */
public final class PlantillaCorreo {

    private static final String PLANTILLA = """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>{{TITULO}}</title>
            </head>
            <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#243447;">
              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background:#f4f6f8;">
                <tr>
                  <td align="center" style="padding:24px 12px;">
                    <table role="presentation" width="100%" cellpadding="0" cellspacing="0"
                           style="max-width:640px;background:#ffffff;border-radius:10px;overflow:hidden;
                                  box-shadow:0 2px 8px rgba(36,52,71,0.08);">
                      <tr>
                        <td style="background:#0d6efd;padding:22px 26px;color:#ffffff;">
                          <div style="font-size:13px;letter-spacing:0.4px;text-transform:uppercase;opacity:0.9;">{{BOTICA}}</div>
                          <h1 style="margin:6px 0 0;font-size:22px;line-height:1.3;">{{TITULO}}</h1>
                        </td>
                      </tr>
                      <tr>
                        <td style="padding:26px;font-size:14px;line-height:1.55;">
                          {{CONTENIDO}}
                        </td>
                      </tr>
                      <tr>
                        <td style="padding:16px 26px;background:#f8f9fa;color:#6c757d;font-size:12px;line-height:1.5;">
                          Correo automático de {{BOTICA}}. No responda a este mensaje.
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """;

    private PlantillaCorreo() {
    }

    public static String envolver(String nombreBotica, String titulo, String contenidoHtml) {
        String botica = escapar(nombreBotica == null || nombreBotica.isBlank()
                ? "ServiFarma" : nombreBotica.trim());
        String tituloSeguro = escapar(titulo);
        return PLANTILLA
                .replace("{{BOTICA}}", botica)
                .replace("{{TITULO}}", tituloSeguro)
                .replace("{{CONTENIDO}}", contenidoHtml == null ? "" : contenidoHtml);
    }

    public static String tabla(String[] cabeceras, List<String[]> filas) {
        if (filas == null || filas.isEmpty()) {
            return "<p style=\"margin:8px 0 18px;color:#6c757d;\">Sin registros para mostrar.</p>";
        }
        StringBuilder html = new StringBuilder();
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"border-collapse:collapse;margin:8px 0 18px;font-size:13px;\">");
        if (cabeceras != null && cabeceras.length > 0) {
            html.append("<tr>");
            for (String cabecera : cabeceras) {
                html.append("<th align=\"left\" style=\"padding:9px 10px;background:#eef3f8;")
                        .append("border:1px solid #dbe3ea;color:#243447;\">")
                        .append(escapar(cabecera)).append("</th>");
            }
            html.append("</tr>");
        }
        for (String[] fila : filas) {
            html.append("<tr>");
            for (String valor : fila) {
                html.append("<td style=\"padding:9px 10px;border:1px solid #e4e9ee;vertical-align:top;\">")
                        .append(escapar(valor)).append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</table>");
        return html.toString();
    }

    public static String dato(String etiqueta, String valor) {
        return "<tr>"
                + "<td style=\"padding:7px 10px;border:1px solid #e4e9ee;background:#f8f9fa;"
                + "font-weight:bold;width:45%;\">" + escapar(etiqueta) + "</td>"
                + "<td style=\"padding:7px 10px;border:1px solid #e4e9ee;\">" + escapar(valor) + "</td>"
                + "</tr>";
    }

    public static String datoDestacado(String etiqueta, String valor, boolean alerta) {
        String fondo = alerta ? "#f8d7da" : "#f8f9fa";
        String color = alerta ? "#842029" : "#243447";
        return "<tr>"
                + "<td style=\"padding:7px 10px;border:1px solid #e4e9ee;background:" + fondo + ";"
                + "font-weight:bold;width:45%;color:" + color + ";\">" + escapar(etiqueta) + "</td>"
                + "<td style=\"padding:7px 10px;border:1px solid #e4e9ee;background:" + fondo + ";"
                + "font-weight:bold;color:" + color + ";\">" + escapar(valor) + "</td>"
                + "</tr>";
    }

    public static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
