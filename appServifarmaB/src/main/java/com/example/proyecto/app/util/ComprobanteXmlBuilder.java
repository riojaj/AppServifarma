package com.example.proyecto.app.util;

import com.example.proyecto.app.entity.ComprobanteDetalle;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.Producto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Constructor de un XML UBL 2.1 de "buen esfuerzo" para el comprobante (RF33).
 *
 * <p><strong>Importante:</strong> este XML NO está validado contra los esquemas
 * oficiales de SUNAT y NO está firmado digitalmente. Se genera con la estructura
 * general (cabecera, emisor, cliente, líneas, impuestos y leyenda) para que un
 * proveedor real pueda reemplazar o completar la implementación más adelante.</p>
 */
public final class ComprobanteXmlBuilder {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final String NS_INVOICE =
            "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
    private static final String NS_CREDIT_NOTE =
            "urn:oasis:names:specification:ubl:schema:xsd:CreditNote-2";
    private static final String NS_CAC =
            "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    private static final String NS_CBC =
            "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
    private static final String NS_EXT =
            "urn:oasis:names:specification:ubl:schema:xsd:CommonExtensionComponents-2";

    private ComprobanteXmlBuilder() {
    }

    public static String construir(ComprobanteElectronico comprobante,
                                   List<ComprobanteDetalle> detalles,
                                   String montoEnLetras) {
        StringBuilder xml = new StringBuilder(4096);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<Invoice xmlns=\"").append(NS_INVOICE).append("\"")
                .append(" xmlns:cac=\"").append(NS_CAC).append("\"")
                .append(" xmlns:cbc=\"").append(NS_CBC).append("\"")
                .append(" xmlns:ext=\"").append(NS_EXT).append("\">\n");

        xml.append("  <cbc:UBLVersionID>2.1</cbc:UBLVersionID>\n");
        xml.append("  <cbc:CustomizationID>2.0</cbc:CustomizationID>\n");
        xml.append("  <cbc:ID>").append(esc(comprobante.getNumeroCompleto())).append("</cbc:ID>\n");
        xml.append("  <cbc:IssueDate>").append(comprobante.getFechaEmision().format(FECHA))
                .append("</cbc:IssueDate>\n");
        xml.append("  <cbc:IssueTime>").append(comprobante.getFechaEmision().format(HORA))
                .append("</cbc:IssueTime>\n");
        xml.append("  <cbc:InvoiceTypeCode listID=\"0101\">")
                .append(comprobante.getTipo().getCodigoSunat()).append("</cbc:InvoiceTypeCode>\n");
        xml.append("  <cbc:DocumentCurrencyCode>").append(esc(comprobante.getMoneda()))
                .append("</cbc:DocumentCurrencyCode>\n");
        xml.append("  <cbc:Note languageLocaleID=\"1000\">").append(esc(montoEnLetras))
                .append("</cbc:Note>\n");
        xml.append("  <cbc:Note>DOCUMENTO DE PRUEBA - SIN VALIDEZ FISCAL - XML NO VALIDADO NI FIRMADO</cbc:Note>\n");

        agregarEmisor(xml, comprobante);
        agregarCliente(xml, comprobante);
        agregarImpuestos(xml, comprobante);
        agregarTotales(xml, comprobante);
        agregarLineas(xml, detalles);

        xml.append("</Invoice>\n");
        return xml.toString();
    }

    /**
     * XML UBL 2.1 de nota de crédito (tipo 07). Al igual que la factura/boleta,
     * es un documento de prueba no validado ni firmado realmente.
     */
    public static String construirNotaCredito(ComprobanteElectronico nota,
                                              List<ComprobanteDetalle> detalles,
                                              String montoEnLetras) {
        StringBuilder xml = new StringBuilder(4096);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<CreditNote xmlns=\"").append(NS_CREDIT_NOTE).append("\"")
                .append(" xmlns:cac=\"").append(NS_CAC).append("\"")
                .append(" xmlns:cbc=\"").append(NS_CBC).append("\"")
                .append(" xmlns:ext=\"").append(NS_EXT).append("\">\n");

        xml.append("  <cbc:UBLVersionID>2.1</cbc:UBLVersionID>\n");
        xml.append("  <cbc:CustomizationID>2.0</cbc:CustomizationID>\n");
        xml.append("  <cbc:ID>").append(esc(nota.getNumeroCompleto())).append("</cbc:ID>\n");
        xml.append("  <cbc:IssueDate>").append(nota.getFechaEmision().format(FECHA))
                .append("</cbc:IssueDate>\n");
        xml.append("  <cbc:IssueTime>").append(nota.getFechaEmision().format(HORA))
                .append("</cbc:IssueTime>\n");
        xml.append("  <cbc:DocumentCurrencyCode>").append(esc(nota.getMoneda()))
                .append("</cbc:DocumentCurrencyCode>\n");
        xml.append("  <cbc:Note languageLocaleID=\"1000\">").append(esc(montoEnLetras))
                .append("</cbc:Note>\n");
        xml.append("  <cbc:Note>NOTA DE CRÉDITO DE PRUEBA - SIN VALIDEZ FISCAL - XML NO VALIDADO NI FIRMADO</cbc:Note>\n");

        ComprobanteElectronico referencia = nota.getComprobanteReferencia();
        String referenciaId = referencia == null ? "" : referencia.getNumeroCompleto();
        String referenciaTipo = referencia == null ? "01" : esc(referencia.getTipoCodigo());
        boolean anulacionTotal = referencia != null
                && nota.getTotal() != null && referencia.getTotal() != null
                && nota.getTotal().compareTo(referencia.getTotal()) == 0;
        xml.append("  <cac:DiscrepancyResponse>\n");
        xml.append("    <cbc:ReferenceID>").append(esc(referenciaId)).append("</cbc:ReferenceID>\n");
        xml.append("    <cbc:ResponseCode>").append(anulacionTotal ? "01" : "02")
                .append("</cbc:ResponseCode>\n");
        xml.append("    <cbc:Description>").append(esc(nota.getMotivoNota()))
                .append("</cbc:Description>\n");
        xml.append("  </cac:DiscrepancyResponse>\n");
        xml.append("  <cac:BillingReference>\n");
        xml.append("    <cac:InvoiceDocumentReference>\n");
        xml.append("      <cbc:ID>").append(esc(referenciaId)).append("</cbc:ID>\n");
        xml.append("      <cbc:DocumentTypeCode>").append(referenciaTipo)
                .append("</cbc:DocumentTypeCode>\n");
        xml.append("    </cac:InvoiceDocumentReference>\n");
        xml.append("  </cac:BillingReference>\n");

        agregarEmisor(xml, nota);
        agregarCliente(xml, nota);
        agregarImpuestos(xml, nota);
        agregarTotales(xml, nota);
        agregarLineasNotaCredito(xml, detalles);

        xml.append("</CreditNote>\n");
        return xml.toString();
    }

    private static void agregarLineasNotaCredito(StringBuilder xml, List<ComprobanteDetalle> detalles) {
        if (detalles == null) {
            return;
        }
        for (ComprobanteDetalle linea : detalles) {
            BigDecimal base = nz(linea.getTotalLinea()).subtract(nz(linea.getIgvLinea()));
            xml.append("  <cac:CreditNoteLine>\n");
            xml.append("    <cbc:ID>").append(linea.getItem()).append("</cbc:ID>\n");
            xml.append("    <cbc:CreditedQuantity unitCode=\"").append(esc(linea.getUnidad()))
                    .append("\">").append(decimal2(linea.getCantidad())).append("</cbc:CreditedQuantity>\n");
            xml.append("    <cbc:LineExtensionAmount currencyID=\"PEN\">").append(decimal2(base))
                    .append("</cbc:LineExtensionAmount>\n");
            xml.append("    <cac:PricingReference>\n");
            xml.append("      <cac:AlternativeConditionPrice>\n");
            xml.append("        <cbc:PriceAmount currencyID=\"PEN\">").append(decimal6(linea.getPrecioUnitario()))
                    .append("</cbc:PriceAmount>\n");
            xml.append("        <cbc:PriceTypeCode>01</cbc:PriceTypeCode>\n");
            xml.append("      </cac:AlternativeConditionPrice>\n");
            xml.append("    </cac:PricingReference>\n");
            xml.append("    <cac:TaxTotal>\n");
            xml.append("      <cbc:TaxAmount currencyID=\"PEN\">").append(decimal2(linea.getIgvLinea()))
                    .append("</cbc:TaxAmount>\n");
            agregarSubtotalLinea(xml, linea, base);
            xml.append("    </cac:TaxTotal>\n");
            xml.append("    <cac:Item>\n");
            xml.append("      <cbc:Description>").append(esc(linea.getDescripcion()))
                    .append("</cbc:Description>\n");
            xml.append("    </cac:Item>\n");
            xml.append("    <cac:Price>\n");
            xml.append("      <cbc:PriceAmount currencyID=\"PEN\">").append(decimal6(linea.getValorUnitario()))
                    .append("</cbc:PriceAmount>\n");
            xml.append("    </cac:Price>\n");
            xml.append("  </cac:CreditNoteLine>\n");
        }
    }

    private static void agregarEmisor(StringBuilder xml, ComprobanteElectronico c) {
        xml.append("  <cac:AccountingSupplierParty>\n");
        xml.append("    <cac:Party>\n");
        xml.append("      <cac:PartyIdentification>\n");
        xml.append("        <cbc:ID schemeID=\"6\">").append(esc(c.getEmisorRuc())).append("</cbc:ID>\n");
        xml.append("      </cac:PartyIdentification>\n");
        xml.append("      <cac:PartyLegalEntity>\n");
        xml.append("        <cbc:RegistrationName>").append(esc(c.getEmisorRazonSocial()))
                .append("</cbc:RegistrationName>\n");
        xml.append("        <cac:RegistrationAddress>\n");
        xml.append("          <cbc:ID>").append(esc(c.getEmisorUbigeo())).append("</cbc:ID>\n");
        xml.append("          <cbc:AddressTypeCode>0000</cbc:AddressTypeCode>\n");
        xml.append("          <cac:AddressLine>\n");
        xml.append("            <cbc:Line>").append(esc(c.getEmisorDireccion())).append("</cbc:Line>\n");
        xml.append("          </cac:AddressLine>\n");
        xml.append("        </cac:RegistrationAddress>\n");
        xml.append("      </cac:PartyLegalEntity>\n");
        xml.append("    </cac:Party>\n");
        xml.append("  </cac:AccountingSupplierParty>\n");
    }

    private static void agregarCliente(StringBuilder xml, ComprobanteElectronico c) {
        String tipo = c.getClienteTipoDocumento() == null ? "VARIOS" : c.getClienteTipoDocumento();
        String numero = c.getClienteNumeroDocumento() == null ? "00000000" : c.getClienteNumeroDocumento();
        xml.append("  <cac:AccountingCustomerParty>\n");
        xml.append("    <cac:Party>\n");
        xml.append("      <cac:PartyIdentification>\n");
        xml.append("        <cbc:ID schemeID=\"").append(codigoDocumento(tipo)).append("\">")
                .append(esc(numero)).append("</cbc:ID>\n");
        xml.append("      </cac:PartyIdentification>\n");
        xml.append("      <cac:PartyLegalEntity>\n");
        xml.append("        <cbc:RegistrationName>").append(esc(c.getClienteNombre()))
                .append("</cbc:RegistrationName>\n");
        if (c.getClienteDireccion() != null && !c.getClienteDireccion().isBlank()) {
            xml.append("        <cac:RegistrationAddress>\n");
            xml.append("          <cac:AddressLine>\n");
            xml.append("            <cbc:Line>").append(esc(c.getClienteDireccion())).append("</cbc:Line>\n");
            xml.append("          </cac:AddressLine>\n");
            xml.append("        </cac:RegistrationAddress>\n");
        }
        xml.append("      </cac:PartyLegalEntity>\n");
        xml.append("    </cac:Party>\n");
        xml.append("  </cac:AccountingCustomerParty>\n");
    }

    private static void agregarImpuestos(StringBuilder xml, ComprobanteElectronico c) {
        xml.append("  <cac:TaxTotal>\n");
        xml.append("    <cbc:TaxAmount currencyID=\"PEN\">").append(decimal2(c.getIgv()))
                .append("</cbc:TaxAmount>\n");
        agregarSubtotalImpuesto(xml, c.getOpGravada(), c.getIgv(), "1000", "IGV", "VAT", "S");
        agregarSubtotalImpuesto(xml, c.getOpExonerada(), BigDecimal.ZERO, "9997", "EXONERADO", "VAT", "E");
        agregarSubtotalImpuesto(xml, c.getOpInafecta(), BigDecimal.ZERO, "9998", "INAFECTO", "VAT", "O");
        xml.append("  </cac:TaxTotal>\n");
    }

    private static void agregarSubtotalImpuesto(StringBuilder xml, BigDecimal base, BigDecimal impuesto,
                                                String codigo, String nombre, String tipoCodigo,
                                                String categoria) {
        if (base == null || base.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        xml.append("    <cac:TaxSubtotal>\n");
        xml.append("      <cbc:TaxableAmount currencyID=\"PEN\">").append(decimal2(base))
                .append("</cbc:TaxableAmount>\n");
        xml.append("      <cbc:TaxAmount currencyID=\"PEN\">").append(decimal2(impuesto))
                .append("</cbc:TaxAmount>\n");
        xml.append("      <cac:TaxCategory>\n");
        xml.append("        <cbc:ID>").append(categoria).append("</cbc:ID>\n");
        xml.append("        <cac:TaxScheme>\n");
        xml.append("          <cbc:ID>").append(codigo).append("</cbc:ID>\n");
        xml.append("          <cbc:Name>").append(nombre).append("</cbc:Name>\n");
        xml.append("          <cbc:TaxTypeCode>").append(tipoCodigo).append("</cbc:TaxTypeCode>\n");
        xml.append("        </cac:TaxScheme>\n");
        xml.append("      </cac:TaxCategory>\n");
        xml.append("    </cac:TaxSubtotal>\n");
    }

    private static void agregarTotales(StringBuilder xml, ComprobanteElectronico c) {
        BigDecimal bases = nz(c.getOpGravada()).add(nz(c.getOpExonerada())).add(nz(c.getOpInafecta()));
        xml.append("  <cac:LegalMonetaryTotal>\n");
        xml.append("    <cbc:LineExtensionAmount currencyID=\"PEN\">").append(decimal2(bases))
                .append("</cbc:LineExtensionAmount>\n");
        xml.append("    <cbc:TaxExclusiveAmount currencyID=\"PEN\">").append(decimal2(bases))
                .append("</cbc:TaxExclusiveAmount>\n");
        xml.append("    <cbc:TaxInclusiveAmount currencyID=\"PEN\">").append(decimal2(c.getTotal()))
                .append("</cbc:TaxInclusiveAmount>\n");
        xml.append("    <cbc:PayableAmount currencyID=\"PEN\">").append(decimal2(c.getTotal()))
                .append("</cbc:PayableAmount>\n");
        xml.append("  </cac:LegalMonetaryTotal>\n");
    }

    private static void agregarLineas(StringBuilder xml, List<ComprobanteDetalle> detalles) {
        if (detalles == null) {
            return;
        }
        for (ComprobanteDetalle linea : detalles) {
            BigDecimal base = nz(linea.getTotalLinea()).subtract(nz(linea.getIgvLinea()));
            xml.append("  <cac:InvoiceLine>\n");
            xml.append("    <cbc:ID>").append(linea.getItem()).append("</cbc:ID>\n");
            xml.append("    <cbc:InvoicedQuantity unitCode=\"").append(esc(linea.getUnidad()))
                    .append("\">").append(decimal2(linea.getCantidad())).append("</cbc:InvoicedQuantity>\n");
            xml.append("    <cbc:LineExtensionAmount currencyID=\"PEN\">").append(decimal2(base))
                    .append("</cbc:LineExtensionAmount>\n");
            xml.append("    <cac:PricingReference>\n");
            xml.append("      <cac:AlternativeConditionPrice>\n");
            xml.append("        <cbc:PriceAmount currencyID=\"PEN\">").append(decimal6(linea.getPrecioUnitario()))
                    .append("</cbc:PriceAmount>\n");
            xml.append("        <cbc:PriceTypeCode>01</cbc:PriceTypeCode>\n");
            xml.append("      </cac:AlternativeConditionPrice>\n");
            xml.append("    </cac:PricingReference>\n");
            xml.append("    <cac:TaxTotal>\n");
            xml.append("      <cbc:TaxAmount currencyID=\"PEN\">").append(decimal2(linea.getIgvLinea()))
                    .append("</cbc:TaxAmount>\n");
            agregarSubtotalLinea(xml, linea, base);
            xml.append("    </cac:TaxTotal>\n");
            xml.append("    <cac:Item>\n");
            xml.append("      <cbc:Description>").append(esc(linea.getDescripcion()))
                    .append("</cbc:Description>\n");
            xml.append("    </cac:Item>\n");
            xml.append("    <cac:Price>\n");
            xml.append("      <cbc:PriceAmount currencyID=\"PEN\">").append(decimal6(linea.getValorUnitario()))
                    .append("</cbc:PriceAmount>\n");
            xml.append("    </cac:Price>\n");
            xml.append("  </cac:InvoiceLine>\n");
        }
    }

    private static void agregarSubtotalLinea(StringBuilder xml, ComprobanteDetalle linea, BigDecimal base) {
        Producto.AfectacionIgv afectacion = linea.getAfectacionIgv() == null
                ? Producto.AfectacionIgv.GRAVADO : linea.getAfectacionIgv();
        String codigo;
        String nombre;
        String categoria;
        switch (afectacion) {
            case EXONERADO -> {
                codigo = "9997";
                nombre = "EXONERADO";
                categoria = "E";
            }
            case INAFECTO -> {
                codigo = "9998";
                nombre = "INAFECTO";
                categoria = "O";
            }
            default -> {
                codigo = "1000";
                nombre = "IGV";
                categoria = "S";
            }
        }
        xml.append("      <cac:TaxSubtotal>\n");
        xml.append("        <cbc:TaxableAmount currencyID=\"PEN\">").append(decimal2(base))
                .append("</cbc:TaxableAmount>\n");
        xml.append("        <cbc:TaxAmount currencyID=\"PEN\">").append(decimal2(linea.getIgvLinea()))
                .append("</cbc:TaxAmount>\n");
        xml.append("        <cac:TaxCategory>\n");
        xml.append("          <cbc:ID>").append(categoria).append("</cbc:ID>\n");
        xml.append("          <cac:TaxScheme>\n");
        xml.append("            <cbc:ID>").append(codigo).append("</cbc:ID>\n");
        xml.append("            <cbc:Name>").append(nombre).append("</cbc:Name>\n");
        xml.append("            <cbc:TaxTypeCode>VAT</cbc:TaxTypeCode>\n");
        xml.append("          </cac:TaxScheme>\n");
        xml.append("        </cac:TaxCategory>\n");
        xml.append("      </cac:TaxSubtotal>\n");
    }

    private static String codigoDocumento(String tipoDocumento) {
        if (tipoDocumento == null) {
            return "0";
        }
        return switch (tipoDocumento.toUpperCase()) {
            case "DNI" -> "1";
            case "RUC" -> "6";
            case "PASAPORTE" -> "7";
            default -> "0";
        };
    }

    private static BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private static String decimal2(BigDecimal valor) {
        return nz(valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String decimal6(BigDecimal valor) {
        return nz(valor).setScale(6, RoundingMode.HALF_UP).toPlainString();
    }

    private static String esc(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
