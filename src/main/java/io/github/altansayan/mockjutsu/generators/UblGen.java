package io.github.altansayan.mockjutsu.generators;


import io.github.altansayan.mockjutsu.UnknownDataTypeException;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;

/** UBL 2.1 E-Invoice and W3C XMLDSig generator. Mirrors ubl.py. */
public final class UblGen {
    private UblGen() {}

    private static final String[] INVOICE_TYPES = {"SATIS", "IADE", "TEVKIFAT", "ISTISNA"};
    private static final String[] CURRENCIES = {"TRY", "EUR", "USD", "GBP"};
    private static final int[] TAX_RATES = {1, 10, 20};   // Turkish VAT rates in force since 2023-07-10
    // WithholdingTaxTypeWithPercent pairs of the GİB UBL-TR code list
    private static final String[][] WITHHOLDING = {{"603", "70"}, {"606", "90"}, {"612", "90"}, {"624", "20"}};
    private static final String[] PRODUCT_NAMES = {
        "Yazilim Lisansi", "Danismanlik Hizmeti", "Donanim Ekipmani",
        "Egitim Hizmeti", "Teknik Destek", "Proje Yonetimi",
        "Network Altyapisi", "Bulut Depolama", "API Entegrasyonu",
        "Sistem Kurulumu"
    };
    private static final String[] UNIT_CODES = {"C62", "HUR", "MTR", "KGM", "LTR", "SET", "MON"};

    private static final String C14N_ALGO   = "http://www.w3.org/TR/2001/REC-xml-c14n-20010315";
    private static final String SIG_ALGO    = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
    private static final String DIGEST_ALGO = "http://www.w3.org/2001/04/xmlenc#sha256";
    private static final String ENV_ALGO    = "http://www.w3.org/2000/09/xmldsig#enveloped-signature";

    public static String generate(String type, String locale) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case "ubl_invoice" -> ublInvoice(rng);
            case "xmldsig"     -> xmldsig(rng);
            default -> throw new UnknownDataTypeException("Unknown UBL type '" + type + "'");
        };
    }

    /** GİB invoice number: 3 alphanumerics + year + 9-digit sequence, e.g. ABC2009123456789. */
    private static String gibInvoiceId(ThreadLocalRandom rng, int year) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) sb.append((char) ('A' + rng.nextInt(26)));
        return sb.append(year).append(String.format(java.util.Locale.ROOT, "%09d", rng.nextInt(1, 1_000_000_000))).toString();
    }

    private static String partyAddress(ThreadLocalRandom rng) {
        return "      <cac:PostalAddress>\n" +
            "        <cbc:StreetName>Örnek Sokak</cbc:StreetName>\n" +
            "        <cbc:BuildingNumber>" + rng.nextInt(1, 201) + "</cbc:BuildingNumber>\n" +
            "        <cbc:CitySubdivisionName>Kadıköy</cbc:CitySubdivisionName>\n" +
            "        <cbc:CityName>İstanbul</cbc:CityName>\n" +
            "        <cac:Country><cbc:Name>Türkiye</cbc:Name></cac:Country>\n" +
            "      </cac:PostalAddress>\n";
    }

    private static String money(String tag, String currency, double amount) {
        return "<cbc:" + tag + " currencyID=\"" + currency + "\">" + fmt2(amount) + "</cbc:" + tag + ">";
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** GİB UBL-TR 1.2 e-fatura (unsigned); each invoice type carries the elements the schematron requires. */
    private static String ublInvoice(ThreadLocalRandom rng) {
        java.time.ZonedDateTime now = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC);
        String invoiceId = gibInvoiceId(rng, now.getYear());
        String invoiceUuid = java.util.UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT);
        String issueDate = now.toLocalDate().toString();
        String issueTime = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", now.getHour(), now.getMinute(), now.getSecond());

        String invoiceType = INVOICE_TYPES[rng.nextInt(INVOICE_TYPES.length)];
        // Returns are only allowed under TEMELFATURA (or sector profiles).
        String profileId = "IADE".equals(invoiceType) || rng.nextBoolean() ? "TEMELFATURA" : "TICARIFATURA";
        String currency = CURRENCIES[rng.nextInt(CURRENCIES.length)];
        int taxRate = "ISTISNA".equals(invoiceType) ? 0 : TAX_RATES[rng.nextInt(TAX_RATES.length)];

        int nLines = rng.nextInt(1, 6);
        StringBuilder lineBlocks = new StringBuilder();
        double netAmount = 0.0;
        for (int i = 1; i <= nLines; i++) {
            int qty = rng.nextInt(1, 101);
            double unitPrice = round2(rng.nextDouble(10.0, 5000.0));
            double lineTotal = round2(qty * unitPrice);
            netAmount += lineTotal;
            lineBlocks.append("  <cac:InvoiceLine>\n")
                .append("    <cbc:ID>").append(i).append("</cbc:ID>\n")
                .append("    <cbc:InvoicedQuantity unitCode=\"").append(UNIT_CODES[rng.nextInt(UNIT_CODES.length)]).append("\">")
                .append(qty).append("</cbc:InvoicedQuantity>\n")
                .append("    ").append(money("LineExtensionAmount", currency, lineTotal)).append("\n")
                .append("    <cac:Item><cbc:Name>").append(PRODUCT_NAMES[rng.nextInt(PRODUCT_NAMES.length)]).append("</cbc:Name></cac:Item>\n")
                .append("    <cac:Price>").append(money("PriceAmount", currency, unitPrice)).append("</cac:Price>\n")
                .append("  </cac:InvoiceLine>\n");
        }
        netAmount = round2(netAmount);
        double taxAmount = round2(netAmount * taxRate / 100.0);
        double grossAmount = round2(netAmount + taxAmount);
        double withheld = 0.0;

        String billing = "";
        if ("IADE".equals(invoiceType)) {
            java.time.LocalDate original = now.toLocalDate().minusDays(rng.nextInt(1, 61));
            billing = "  <cac:BillingReference>\n" +
                "    <cac:InvoiceDocumentReference>\n" +
                "      <cbc:ID>" + gibInvoiceId(rng, original.getYear()) + "</cbc:ID>\n" +
                "      <cbc:IssueDate>" + original + "</cbc:IssueDate>\n" +
                "      <cbc:DocumentTypeCode>IADE</cbc:DocumentTypeCode>\n" +
                "    </cac:InvoiceDocumentReference>\n" +
                "  </cac:BillingReference>\n";
        }
        String exchange = "TRY".equals(currency) ? "" :
            "  <cac:PricingExchangeRate>\n" +
            "    <cbc:SourceCurrencyCode>" + currency + "</cbc:SourceCurrencyCode>\n" +
            "    <cbc:TargetCurrencyCode>TRY</cbc:TargetCurrencyCode>\n" +
            "    <cbc:CalculationRate>" + String.format(java.util.Locale.ROOT, "%.4f", rng.nextDouble(30.0, 70.0)) + "</cbc:CalculationRate>\n" +
            "  </cac:PricingExchangeRate>\n";
        String exemption = !"ISTISNA".equals(invoiceType) ? "" :
            "        <cbc:TaxExemptionReasonCode>350</cbc:TaxExemptionReasonCode>\n" +
            "        <cbc:TaxExemptionReason>Diğerleri</cbc:TaxExemptionReason>\n";
        String withholding = "";
        if ("TEVKIFAT".equals(invoiceType)) {
            String[] w = WITHHOLDING[rng.nextInt(WITHHOLDING.length)];
            withheld = round2(taxAmount * Integer.parseInt(w[1]) / 100.0);
            withholding = "  <cac:WithholdingTaxTotal>\n" +
                "    " + money("TaxAmount", currency, withheld) + "\n" +
                "    <cac:TaxSubtotal>\n" +
                "      " + money("TaxableAmount", currency, taxAmount) + "\n" +
                "      " + money("TaxAmount", currency, withheld) + "\n" +
                "      <cbc:Percent>" + w[1] + "</cbc:Percent>\n" +
                "      <cac:TaxCategory>\n" +
                "        <cac:TaxScheme><cbc:TaxTypeCode>" + w[0] + "</cbc:TaxTypeCode></cac:TaxScheme>\n" +
                "      </cac:TaxCategory>\n" +
                "    </cac:TaxSubtotal>\n" +
                "  </cac:WithholdingTaxTotal>\n";
        }
        double payableAmount = round2(grossAmount - withheld);

        String supplierVkn = IdentityGen.vkn(rng);
        String customerTckn = IdentityGen.tckn(rng);
        String supplierId = "      <cac:PartyIdentification><cbc:ID schemeID=\"VKN\">" + supplierVkn + "</cbc:ID></cac:PartyIdentification>\n";

        String xml =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
            "<Invoice xmlns=\"urn:oasis:names:specification:ubl:schema:xsd:Invoice-2\"\n" +
            "  xmlns:cac=\"urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2\"\n" +
            "  xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\"\n" +
            "  xmlns:ext=\"urn:oasis:names:specification:ubl:schema:xsd:CommonExtensionComponents-2\"\n" +
            "  xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n" +
            "  <ext:UBLExtensions><ext:UBLExtension><ext:ExtensionContent><mj:Unsigned xmlns:mj=\"urn:mockjutsu:unsigned\"/></ext:ExtensionContent></ext:UBLExtension></ext:UBLExtensions>\n" +
            "  <cbc:UBLVersionID>2.1</cbc:UBLVersionID>\n" +
            "  <cbc:CustomizationID>TR1.2</cbc:CustomizationID>\n" +
            "  <cbc:ProfileID>" + profileId + "</cbc:ProfileID>\n" +
            "  <cbc:ID>" + invoiceId + "</cbc:ID>\n" +
            "  <cbc:CopyIndicator>false</cbc:CopyIndicator>\n" +
            "  <cbc:UUID>" + invoiceUuid + "</cbc:UUID>\n" +
            "  <cbc:IssueDate>" + issueDate + "</cbc:IssueDate>\n" +
            "  <cbc:IssueTime>" + issueTime + "</cbc:IssueTime>\n" +
            "  <cbc:InvoiceTypeCode>" + invoiceType + "</cbc:InvoiceTypeCode>\n" +
            "  <cbc:DocumentCurrencyCode>" + currency + "</cbc:DocumentCurrencyCode>\n" +
            "  <cbc:LineCountNumeric>" + nLines + "</cbc:LineCountNumeric>\n" +
            billing +
            "  <cac:Signature>\n" +
            "    <cbc:ID schemeID=\"VKN_TCKN\">" + supplierVkn + "</cbc:ID>\n" +
            "    <cac:SignatoryParty>\n" +
            supplierId +
            partyAddress(rng) +
            "    </cac:SignatoryParty>\n" +
            "    <cac:DigitalSignatureAttachment>\n" +
            "      <cac:ExternalReference><cbc:URI>#Signature</cbc:URI></cac:ExternalReference>\n" +
            "    </cac:DigitalSignatureAttachment>\n" +
            "  </cac:Signature>\n" +
            "  <cac:AccountingSupplierParty>\n" +
            "    <cac:Party>\n" +
            supplierId +
            "      <cac:PartyName><cbc:Name>Mock Jutsu Örnek A.Ş.</cbc:Name></cac:PartyName>\n" +
            partyAddress(rng) +
            "      <cac:PartyTaxScheme><cac:TaxScheme><cbc:Name>Kadıköy</cbc:Name></cac:TaxScheme></cac:PartyTaxScheme>\n" +
            "    </cac:Party>\n" +
            "  </cac:AccountingSupplierParty>\n" +
            "  <cac:AccountingCustomerParty>\n" +
            "    <cac:Party>\n" +
            "      <cac:PartyIdentification><cbc:ID schemeID=\"TCKN\">" + customerTckn + "</cbc:ID></cac:PartyIdentification>\n" +
            partyAddress(rng) +
            "      <cac:Person><cbc:FirstName>Deneme</cbc:FirstName><cbc:FamilyName>Alıcı</cbc:FamilyName></cac:Person>\n" +
            "    </cac:Party>\n" +
            "  </cac:AccountingCustomerParty>\n" +
            exchange +
            "  <cac:TaxTotal>\n" +
            "    " + money("TaxAmount", currency, taxAmount) + "\n" +
            "    <cac:TaxSubtotal>\n" +
            "      " + money("TaxableAmount", currency, netAmount) + "\n" +
            "      " + money("TaxAmount", currency, taxAmount) + "\n" +
            "      <cbc:Percent>" + taxRate + "</cbc:Percent>\n" +
            "      <cac:TaxCategory>\n" +
            exemption +
            "        <cac:TaxScheme><cbc:Name>KDV</cbc:Name><cbc:TaxTypeCode>0015</cbc:TaxTypeCode></cac:TaxScheme>\n" +
            "      </cac:TaxCategory>\n" +
            "    </cac:TaxSubtotal>\n" +
            "  </cac:TaxTotal>\n" +
            withholding +
            "  <cac:LegalMonetaryTotal>\n" +
            "    " + money("LineExtensionAmount", currency, netAmount) + "\n" +
            "    " + money("TaxExclusiveAmount", currency, netAmount) + "\n" +
            "    " + money("TaxInclusiveAmount", currency, grossAmount) + "\n" +
            "    " + money("PayableAmount", currency, payableAmount) + "\n" +
            "  </cac:LegalMonetaryTotal>\n" +
            lineBlocks +
            "</Invoice>";

        return "{\"xml\":\"" + jsonEscape(xml) + "\"," +
            "\"invoice_id\":\"" + invoiceId + "\"," +
            "\"uuid\":\"" + invoiceUuid + "\"," +
            "\"issue_date\":\"" + issueDate + "\"," +
            "\"currency\":\"" + currency + "\"," +
            "\"profile_id\":\"" + profileId + "\"," +
            "\"invoice_type\":\"" + invoiceType + "\"," +
            "\"tax_rate\":" + taxRate + "," +
            "\"net_amount\":" + fmt2(netAmount) + "," +
            "\"tax_amount\":" + fmt2(taxAmount) + "," +
            "\"gross_amount\":" + fmt2(grossAmount) + "," +
            "\"withholding_amount\":" + fmt2(withheld) + "," +
            "\"payable_amount\":" + fmt2(payableAmount) + "," +
            "\"line_count\":" + nLines + "," +
            "\"ubl_version\":\"2.1\"}";
    }

    private static String fmt2(double v) {
        return String.format(java.util.Locale.US, "%.2f", v);
    }

    // ── W3C XMLDSig ───────────────────────────────────────────────────────────

    private static String xmldsig(ThreadLocalRandom rng) {
        String sigId = "Signature-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(java.util.Locale.ROOT);
        String refId = "Reference-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(java.util.Locale.ROOT);

        byte[] digestBytes = randomBytes(rng, 32);
        byte[] sigBytes = randomBytes(rng, 256);
        String digestValue = Base64.getEncoder().encodeToString(digestBytes);
        String signatureValue = Base64.getEncoder().encodeToString(sigBytes);
        String x509Cert = Base64.getEncoder().encodeToString(mockX509Der(rng));

        String xml =
            "<ds:Signature xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\" Id=\"" + sigId + "\">\n" +
            "  <ds:SignedInfo>\n" +
            "    <ds:CanonicalizationMethod Algorithm=\"" + C14N_ALGO + "\"/>\n" +
            "    <ds:SignatureMethod Algorithm=\"" + SIG_ALGO + "\"/>\n" +
            "    <ds:Reference Id=\"" + refId + "\" URI=\"\">\n" +
            "      <ds:Transforms>\n" +
            "        <ds:Transform Algorithm=\"" + ENV_ALGO + "\"/>\n" +
            "      </ds:Transforms>\n" +
            "      <ds:DigestMethod Algorithm=\"" + DIGEST_ALGO + "\"/>\n" +
            "      <ds:DigestValue>" + digestValue + "</ds:DigestValue>\n" +
            "    </ds:Reference>\n" +
            "  </ds:SignedInfo>\n" +
            "  <ds:SignatureValue Id=\"SignatureValue\">" + signatureValue + "</ds:SignatureValue>\n" +
            "  <ds:KeyInfo>\n" +
            "    <ds:X509Data>\n" +
            "      <ds:X509Certificate>" + x509Cert + "</ds:X509Certificate>\n" +
            "    </ds:X509Data>\n" +
            "  </ds:KeyInfo>\n" +
            "</ds:Signature>";

        StringBuilder json = new StringBuilder("{");
        json.append("\"xml\":\"").append(jsonEscape(xml)).append("\",");
        json.append("\"signature_id\":\"").append(sigId).append("\",");
        json.append("\"reference_id\":\"").append(refId).append("\",");
        json.append("\"algorithm\":\"").append(SIG_ALGO).append("\",");
        json.append("\"digest_method\":\"").append(DIGEST_ALGO).append("\",");
        json.append("\"c14n_method\":\"").append(C14N_ALGO).append("\",");
        json.append("\"digest_value\":\"").append(digestValue).append("\",");
        json.append("\"signature_value\":\"").append(signatureValue).append("\"");
        json.append("}");
        return json.toString();
    }

    // ── Minimal structurally-plausible X.509 DER mock (not cryptographically valid) ──

    private static byte[] mockX509Der(ThreadLocalRandom rng) {
        byte[] oidSha256Rsa = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x0b, 0x05, 0x00};
        byte[] serial = randomBytes(rng, 16);
        byte[] padTbs = randomBytes(rng, 800);
        byte[] padSig = randomBytes(rng, 256);

        java.io.ByteArrayOutputStream tbs = new java.io.ByteArrayOutputStream();
        tbs.writeBytes(new byte[]{(byte) 0xa0, 0x03, 0x02, 0x01, 0x02});
        tbs.writeBytes(new byte[]{0x02, (byte) serial.length});
        tbs.writeBytes(serial);
        tbs.writeBytes(oidSha256Rsa);
        tbs.writeBytes(padTbs);
        byte[] tbsBytes = tbs.toByteArray();

        java.io.ByteArrayOutputStream tbsSeq = new java.io.ByteArrayOutputStream();
        tbsSeq.writeBytes(new byte[]{0x30, (byte) 0x82});
        tbsSeq.writeBytes(len2Be(tbsBytes.length));
        tbsSeq.writeBytes(tbsBytes);
        byte[] tbsSeqBytes = tbsSeq.toByteArray();

        java.io.ByteArrayOutputStream cert = new java.io.ByteArrayOutputStream();
        cert.writeBytes(tbsSeqBytes);
        cert.writeBytes(oidSha256Rsa);
        cert.writeBytes(new byte[]{0x03, (byte) 0x82});
        cert.writeBytes(len2Be(padSig.length));
        cert.writeBytes(padSig);
        byte[] certBytes = cert.toByteArray();

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.writeBytes(new byte[]{0x30, (byte) 0x82});
        out.writeBytes(len2Be(certBytes.length));
        out.writeBytes(certBytes);
        return out.toByteArray();
    }

    private static byte[] len2Be(int len) {
        return new byte[]{(byte) ((len >> 8) & 0xFF), (byte) (len & 0xFF)};
    }

    private static byte[] randomBytes(ThreadLocalRandom rng, int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) b[i] = (byte) rng.nextInt(256);
        return b;
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default   -> sb.append(c);
            }
        }
        return sb.toString();
    }
}
