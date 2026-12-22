package io.github.altansayan.mockjutsu.masker;

import io.github.altansayan.mockjutsu.Registry;
import io.github.altansayan.mockjutsu.UnknownDataTypeException;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Regulation-compliant data masker. The rules are those of masker.py in mock-jutsu-api;
 * the {@code spec-check} CI job compares the output of both for every type and locale.
 *
 * <p>Fails closed: a value the rule does not recognise is masked generically (first 2 + last 2
 * characters stay), a rule that throws yields only {@code *}, an unknown type name throws.
 *
 * <p>Supported regulations: PCI DSS v4.0 §3.4.1, KVKK, GDPR Art.5, E.164,
 * SEPA/PSD2, US GLBA/IRS, UK HMRC/NHS, HIPAA, Telecom (3GPP/GSMA),
 * Network (RFC 791), Location (GDPR).
 */
public final class Masker {

    private Masker() {}

    /** The value may be shown as it is: not identifying, or already masked. */
    private static final UnaryOperator<String> KEEP = v -> v;

    private static final Pattern NON_DIGIT     = Pattern.compile("[^0-9]");
    private static final Pattern DIGIT         = Pattern.compile("[0-9]");
    private static final Pattern ALNUM_ASCII   = Pattern.compile("[A-Za-z0-9]");
    private static final Pattern WORD_CHAR     = Pattern.compile("\\w", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern TWO_DIGITS    = Pattern.compile("\\d{2}");
    private static final Pattern SGK           = Pattern.compile("(\\d{2}-)(\\d+)(-\\d+\\.\\d+-\\d+)");
    private static final Pattern ISO_DATE      = Pattern.compile("(\\d{4})([-/])(\\d{2})([-/])(\\d{2})");
    private static final Pattern YEAR          = Pattern.compile("(?<!\\d)\\d{4}(?!\\d)");
    private static final Pattern BALANCE       = Pattern.compile("(-?)(\\d+)(\\.\\d+)?");
    private static final Pattern COORDINATE    = Pattern.compile("(\\d+\\.\\d{2})\\d+");
    private static final Pattern KR_RRN        = Pattern.compile("(\\d{6})-(\\d)(\\d+)");
    private static final Pattern DATE8_DASH    = Pattern.compile("(\\d{8})-(.+)");
    private static final Pattern DATE6_DASH    = Pattern.compile("(\\d{6})-(.+)");
    private static final Pattern MRZ_RUN       = Pattern.compile("[A-Z0-9]{4,}");
    private static final Pattern HL7_FIELD     = Pattern.compile("(?<=\\|)[^|]{4,}");
    private static final Pattern ISO8583_PAN   = Pattern.compile("(?<=DE002:)\\d+");
    private static final Pattern VEHICLE_VIN   = Pattern.compile("['\"]vin['\"]\\s*:\\s*['\"]([^'\"]{5,})['\"]");
    private static final Pattern WALLET_SECRET = Pattern.compile("(\"(?:private_key|wif|keypair)\":\\s*\")[^\"]+");
    private static final Pattern POLICY_CLAIM  = Pattern.compile("(POL|CLM)-\\d{8}-\\d*(\\d{5})");
    private static final Pattern OIDC_TOKEN    = Pattern.compile("\"token\":\\s*\"eyJ[^\"]+");
    private static final Pattern MT103_BIC     = Pattern.compile("(BIC[:\\s]+)([A-Z]{4}[A-Z]{2}[A-Z0-9]{2})([A-Z0-9]*)");
    private static final Pattern MT103_IBAN    = Pattern.compile("(IBAN[:\\s]+)([A-Z]{2}\\d{2})([A-Z0-9]+)");
    private static final Pattern MT103_ACCOUNT = Pattern.compile("/ACC([A-Z0-9]+)");
    private static final Pattern FHIR_TEXT     = Pattern.compile("\"(family|given|text|value)\":\\s*\"(?:[^\"\\\\]|\\\\.)*\"");
    private static final Pattern FHIR_GIVEN    = Pattern.compile("\"given\":\\s*\\[[^\\]]*\\]");
    private static final Pattern FHIR_BIRTH    = Pattern.compile("\"birthDate\":\\s*\"(\\d{4})[^\"]*\"");
    private static final Pattern DOC_IBAN      =
        Pattern.compile("(?<![A-Za-z0-9])([A-Z]{2}\\d{2})([A-Z0-9]{7,26})([A-Z0-9]{4})(?![A-Za-z0-9])");
    private static final Pattern DOC_ACCOUNT   = Pattern.compile("(ACC:?)(\\d+)(\\d{4})(?!\\d)");

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String stars(int n) { return "*".repeat(Math.max(0, n)); }

    private static String first(String s, int n) { return s.substring(0, Math.min(n, s.length())); }

    private static String last(String s, int n) { return s.substring(Math.max(0, s.length() - n)); }

    private static String digitsOnly(String s) { return NON_DIGIT.matcher(s).replaceAll(""); }

    private static String maskDigits(String value, int showFirst, int showLast) {
        String d = digitsOnly(value);
        int n = d.length();
        return n <= showFirst + showLast ? stars(n)
            : first(d, showFirst) + stars(n - showFirst - showLast) + last(d, showLast);
    }

    private static String maskAlphanum(String s, int showFirst, int showLast) {
        int n = (int) s.chars().filter(Character::isLetterOrDigit).count();
        if (n <= showFirst + showLast) return stars(n);
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        for (char c : s.toCharArray()) {
            if (!Character.isLetterOrDigit(c)) { out.append(c); continue; }
            out.append(i < showFirst || i >= n - showLast ? c : '*');
            i++;
        }
        return out.toString();
    }

    private static String groupsOfFour(String raw) {
        StringBuilder sb = new StringBuilder(raw.length() + raw.length() / 4);
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && i % 4 == 0) sb.append(' ');
            sb.append(raw.charAt(i));
        }
        return sb.toString();
    }

    private static UnaryOperator<String> digits(int showFirst, int showLast) {
        return v -> maskDigits(v, showFirst, showLast);
    }

    private static UnaryOperator<String> alphanum(int showFirst, int showLast) {
        return v -> maskAlphanum(v, showFirst, showLast);
    }

    private static UnaryOperator<String> fixed(String masked) { return v -> masked; }

    private static UnaryOperator<String> replace(Pattern pattern, String replacement) {
        return v -> pattern.matcher(v).replaceAll(replacement);
    }

    // ── Type-specific maskers ─────────────────────────────────────────────────

    /** PCI SAD — everything goes, only structural characters stay. */
    private static String maskAll(String v) { return ALNUM_ASCII.matcher(v).replaceAll("*"); }

    private static String maskCardnum(String v) {
        String d = digitsOnly(v);
        int n = d.length();
        return n < 13 ? stars(n) : groupsOfFour(first(d, 6) + stars(n - 10) + last(d, 4));
    }

    private static String maskCardnumBin8(String v) {
        String d = digitsOnly(v);
        int n = d.length();
        return n < 13 ? stars(n) : groupsOfFour(first(d, 8) + stars(n - 12) + last(d, 4));
    }

    private static String maskIban(String v) {
        String s = v.replace(" ", "").toUpperCase(Locale.ROOT);
        int n = s.length();
        return n < 8 ? stars(n) : groupsOfFour(first(s, 4) + stars(n - 8) + last(s, 4));
    }

    /** Masks every IBAN and ACC account number inside a document; the rest stays readable. */
    private static String maskBankDocument(String v) {
        for (Pattern p : List.of(DOC_IBAN, DOC_ACCOUNT))
            v = p.matcher(v).replaceAll(m -> m.group(1) + stars(m.group(2).length()) + m.group(3));
        return v;
    }

    private static String maskSsn(String v) {
        String d = digitsOnly(v);
        return "***-**-" + last(d + stars(9 - d.length()), 4);
    }

    private static String maskEin(String v) {
        String d = digitsOnly(v);
        return first("**-" + stars(d.length() - 4) + last(d, 4), 10);
    }

    private static String maskNin(String v) {
        String s = v.replace(" ", "").toUpperCase(Locale.ROOT);
        return s.length() != 9 ? v : first(s, 2) + " ** ** ** " + last(s, 1);
    }

    private static String maskNhs(String v) {
        String d = digitsOnly(v);
        return d.length() != 10 ? maskDigits(d, 3, 1) : first(d, 3) + " *** ***" + last(d, 1);
    }

    private static String maskUtr(String v) {
        String d = digitsOnly(v);
        return first(d, 5) + stars(d.length() - 5);
    }

    private static String maskSgk(String v) {
        return SGK.matcher(v).replaceAll(m -> m.group(1) + stars(m.group(2).length()) + m.group(3));
    }

    private static String maskEmail(String v) {
        int at = v.indexOf('@');
        return at < 0 ? first(v, 2) + "***" : first(v.substring(0, at), 2) + "***" + v.substring(at);
    }

    private static String maskPhone(String v) {
        if (v.startsWith("+") && v.length() >= 4) {
            int prefix = v.charAt(1) == '1' || v.charAt(1) == '7' ? 2 : 3;   // +1, +7 — otherwise 2-digit code
            return first(v, prefix) + " *** *** ** " + last(digitsOnly(v.substring(prefix)), 2);
        }
        return "*** *** ** " + last(digitsOnly(v), 2);
    }

    private static String maskBirthdate(String v) {
        Matcher m = ISO_DATE.matcher(v);
        if (m.lookingAt()) return m.group(1) + m.group(2) + "**" + m.group(4) + "**";
        // other layouts (14.05.1990, 05/14/1990): only the year may stay
        Matcher year = YEAR.matcher(v);
        return (year.find() ? year.group() : "****") + "-**-**";
    }

    private static String maskName(String v) {
        String s = v.strip();
        if (s.isEmpty()) return v;
        StringBuilder sb = new StringBuilder();
        for (String word : s.split("\\s+")) sb.append(sb.isEmpty() ? "" : " ").append(word.charAt(0)).append("***");
        return sb.toString();
    }

    private static String maskPassport(String v) {
        String s = v.strip();
        return s.length() <= 4 ? stars(s.length()) : first(s, 2) + stars(s.length() - 4) + last(s, 2);
    }

    private static String maskPlate(String v) {
        String[] parts = v.strip().split("\\s+");
        if (parts.length >= 2) parts[1] = first(parts[1], 1) + stars(parts[1].length() - 1);
        return String.join(" ", parts);
    }

    private static String maskImei(String v) {
        String masked = maskDigits(v, 8, 2);
        StringBuilder sb = new StringBuilder(v.length());
        int i = 0;
        for (char c : v.toCharArray()) sb.append(c < '0' || c > '9' ? c : masked.charAt(i++));
        return sb.toString();
    }

    private static String maskBalance(String v) {
        Matcher m = BALANCE.matcher(v);
        if (!m.lookingAt()) return v;
        String whole = m.group(2);
        return m.group(1) + stars(whole.length() - 2) + last(whole, 2) + (m.group(3) == null ? "" : m.group(3));
    }

    private static String maskVin(String v) {
        return v.length() == 17 ? first(v, 9) + "****" + last(v, 4) : maskAlphanum(v, 4, 4);
    }

    private static String maskVehicle(String v) {
        return VEHICLE_VIN.matcher(v).replaceAll(
            m -> Matcher.quoteReplacement(m.group().replace(m.group(1), "***")));
    }

    private static String maskFhirPatient(String v) {
        v = FHIR_TEXT.matcher(v).replaceAll("\"$1\":\"***\"");
        v = FHIR_GIVEN.matcher(v).replaceAll("\"given\":[\"***\"]");
        return FHIR_BIRTH.matcher(v).replaceAll("\"birthDate\":\"$1-**-**\"");
    }

    private static String maskDicomUid(String v) {
        String[] parts = v.split("\\.", -1);
        return String.join(".", Arrays.copyOf(parts, Math.min(3, parts.length))) + ".*****";
    }

    private static String maskSessionId(String v) {
        String[] parts = v.split("-", -1);
        return parts.length == 5 ? parts[0] + "-****-****-****-" + parts[4] : first(v, 8) + "***...";
    }

    private static String maskIpv4(String v) {
        String[] parts = v.split("\\.", -1);
        return parts.length == 4 ? parts[0] + "." + parts[1] + ".*.*" : v;
    }

    private static String maskMac(String v) {
        String sep = v.contains("-") ? "-" : ":";
        String[] parts = v.split(sep, -1);
        return parts.length == 6 ? String.join(sep, parts[0], parts[1], parts[2], "**", "**", "**")
                                 : maskAlphanum(v, 2, 2);
    }

    private static String maskHandle(String v) {
        int at = 0;
        while (at < v.length() && v.charAt(at) == '@') at++;
        String name = v.substring(at);
        return "@" + (name.length() > 2 ? first(name, 2) + "***" : name);
    }

    private static String maskMt103(String v) {
        v = MT103_BIC.matcher(v).replaceAll("$1$2****");
        v = MT103_IBAN.matcher(v).replaceAll("$1$2****");
        return MT103_ACCOUNT.matcher(v).replaceAll("/ACC****");
    }

    private static String maskKrRrn(String v) {
        Matcher m = KR_RRN.matcher(v);
        return m.lookingAt() ? m.group(1) + "-" + m.group(2) + stars(m.group(3).length()) : maskAlphanum(v, 6, 1);
    }

    private static String maskAfterDash(Pattern dated, int showFirst, String v) {
        Matcher m = dated.matcher(v);
        return m.lookingAt() ? m.group(1) + "-****" : maskAlphanum(v, showFirst, 0);
    }

    // ── Rule table ────────────────────────────────────────────────────────────

    private static final Map<String, UnaryOperator<String>> RULES = new HashMap<>();

    private static void rule(UnaryOperator<String> masker, String... types) {
        for (String t : types)
            if (RULES.put(t, masker) != null) throw new IllegalStateException("duplicate masking rule: " + t);
    }

    static {
        // PCI SAD / credentials
        rule(fixed("***"), "cvv3");
        rule(fixed("****"), "cvv4", "pin");
        rule(Masker::maskAll, "track1_data", "track2_data", "chip_data", "pin_block", "pin_block_fmt3",
            "3ds_cavv", "password", "password_hash", "emv_arqc");
        // cards, banking
        rule(Masker::maskCardnum, "cardnum");
        rule(Masker::maskCardnumBin8, "cardnum_bin8");
        rule(fixed("**/**"), "expiry");
        rule(fixed("**"), "expirymonth", "expiryyear", "age");
        rule(Masker::maskIban, "iban");
        rule(Masker::maskBankDocument, "camt053", "mt940", "pain001", "sepa_mandate", "sepa_qr", "transaction");
        rule(Masker::maskBalance, "balance");
        rule(v -> first(v.strip(), 1) + stars(v.strip().length() - 1), "credit_score");
        rule(Masker::maskMt103, "swift_mt103");
        rule(v -> v.length() > 12 ? first(v, 12) + "***" : v, "psd2_consent");
        rule(v -> ISO8583_PAN.matcher(v).replaceAll(m -> maskCardnum(m.group())),
            "iso8583_auth_request", "iso8583_auth_response", "iso8583_reversal");
        rule(v -> v.length() >= 4 ? "**" + last(v, 2) : "****", "emv_atc");
        rule(v -> v.length() >= 12 ? first(v, 4) + "****" + last(v, 4) : maskAll(v), "emv_iad");
        // national identifiers
        rule(digits(2, 2), "tckn", "ykn");
        rule(digits(3, 3), "vkn", "taxid", "insurance_id", "inn", "inn_individual", "au_abn", "au_acn", "iata_ticket");
        rule(Masker::maskSgk, "sgk");
        rule(Masker::maskSsn, "ssn");
        rule(Masker::maskEin, "ein");
        rule(digits(5, 4), "npi", "imsi");
        rule(Masker::maskNin, "nin");
        rule(Masker::maskUtr, "utr");
        rule(Masker::maskNhs, "nhs_number", "nhsnumber");
        rule(replace(TWO_DIGITS, "**"), "sort_code");
        rule(digits(4, 4), "de_idnr", "jp_in", "jp_cn", "th_pin", "th_tin", "tracking_number");
        rule(digits(3, 2), "br_cpf", "nl_bsn", "au_tfn", "ca_bn", "nz_ird", "il_idnr", "eg_tn");
        rule(digits(6, 4), "cn_ric", "iccid");
        rule(digits(6, 2), "pl_pesel", "no_fodselsnummer", "bg_egn");
        rule(digits(6, 3), "za_idnr");
        rule(digits(4, 3), "ro_cnp", "hr_oib");
        rule(digits(5, 2), "lt_asmens", "ee_ik");
        rule(alphanum(4, 4), "mersis", "rvn", "br_cnpj", "es_ccc");
        rule(alphanum(4, 3), "paye", "ro_cui", "pt_cc");
        rule(alphanum(3, 2), "de_stnr", "snils", "cl_rut");
        rule(alphanum(4, 2), "mx_curp", "mx_rfc", "sg_uen", "ar_cuit");
        rule(alphanum(5, 2), "pk_cnic");
        rule(alphanum(3, 3), "kr_brn", "co_nit");
        rule(alphanum(6, 4), "my_nric");
        rule(v -> first(v, 5) + "****" + last(v, 1), "in_pan");
        rule(v -> "XXXX XXXX " + last(digitsOnly(v), 4), "in_aadhaar");
        rule(v -> first(v, 7) + "****" + last(v, 2), "in_gstin");
        rule(v -> first(v, 3) + "****" + last(v, 2), "in_epic");
        rule(v -> first(v, 4) + "**" + last(first(v, 8), Math.max(0, Math.min(v.length(), 8) - 6)) + "****" + last(v, 1),
            "it_codicefiscale");
        rule(Masker::maskKrRrn, "kr_rrn");
        rule(v -> maskAfterDash(DATE8_DASH, 8, v), "se_personnummer");
        rule(v -> maskAfterDash(DATE6_DASH, 6, v), "dk_cpr");
        rule(v -> first(v, 6) + "-****", "fi_hetu");
        rule(Masker::maskPassport, "passport", "license");
        rule(v -> MRZ_RUN.matcher(v).replaceAll(m -> stars(m.group().length())), "mrz_td1", "mrz_td3");
        // person, contact, address
        rule(Masker::maskName, "cardowner", "firstname", "lastname", "fullname", "patronymic",
            "address_full", "address_street");
        rule(Masker::maskBirthdate, "birthdate");
        rule(Masker::maskEmail, "email");
        rule(Masker::maskPhone, "phone", "msisdn");
        rule(v -> "***" + last(v, 2), "phone_local");
        rule(v -> first(v, 2) + "***", "postalcode");
        rule(Masker::maskPlate, "plate");
        // health
        rule(replace(DIGIT, "*"), "icd10", "bmi", "height", "weight");
        rule(replace(HL7_FIELD, "****"), "hl7_message");
        rule(Masker::maskFhirPatient, "fhir_patient");
        rule(Masker::maskDicomUid, "dicom_uid");
        // devices, accounts, network
        rule(Masker::maskImei, "imei", "imei2");
        rule(Masker::maskVin, "vin");
        rule(Masker::maskVehicle, "vehicle");
        rule(Masker::maskSessionId, "sessionid", "deviceid");
        rule(Masker::maskIpv4, "ipv4", "public_ip");
        rule(Masker::maskMac, "mac_address");
        rule(v -> v.length() > 4 ? first(v, 2) + "***" + last(v, 2) : v.charAt(0) + "***", "username");
        rule(Masker::maskHandle, "handle");
        rule(replace(COORDINATE, "$1*****"), "latitude", "longitude", "coordinates");
        rule(v -> v.length() > 10 ? first(v, 6) + "****" + last(v, 4) : v, "order_id");
        rule(v -> v.length() > 2 ? first(v, 2) + stars(v.length() - 2) : v, "pnr_code");
        rule(replace(WALLET_SECRET, "$1***"), "btc_wallet", "eth_wallet", "sol_wallet");
        rule(replace(POLICY_CLAIM, "$1-****-$2"), "policy_number", "claim_number");
        rule(replace(OIDC_TOKEN, "\"token\":\"eyJ***"), "oidc_token_set");
        rule(v -> v.length() > 14 ? first(v, 10) + "***." + last(v, 4) : "eyJ***", "oidc_token");
        rule(v -> v.strip().split("\\s+")[0] + " *** *** ... ***", "mnemonic");
        // regulated, no format of their own: first 2 + last 2 characters stay
        rule(alphanum(2, 2), "crn", "es_dni", "es_nie", "ar_dni", "nationalid", "routing_number", "dhl_tracking",
            "rfid_uid", "nfc_uid", "ipv6", "nmea_gpgga", "jwt", "bearertoken", "apppassword", "api_key",
            "totp_code", "webhook_signature");
        // may be shown
        rule(KEEP, "gender", "nationality", "phone_area", "phone_country", "address_city", "bloodtype", "blood_type",
            "atm_session", "pos_receipt",   // already contain masked card numbers
            "tckn_masked", "ssn_masked", "account_number_masked", "micr_line_masked", "transaction_description_masked",
            "check_number_masked", "payment_reference_masked", "credit_limit_masked", "mortgage_rate_masked",
            "premium_amount_masked", "portfolio_id_masked", "sar_number_masked", "policy_number_masked",
            "claim_number_masked", "ubo_ownership_percentage_masked", "consent_id_masked", "liquidity_pool_id_masked");
    }

    /** Types whose value is changed by {@link #mask}. */
    public static Set<String> maskedTypes() {
        Set<String> types = new java.util.TreeSet<>(RULES.keySet());
        types.removeIf(t -> RULES.get(t) == KEEP);
        return types;
    }

    // ── Main dispatcher ───────────────────────────────────────────────────────

    /**
     * Returns a regulation-compliant masked version of {@code value} for the given data type.
     *
     * <p>Masking rules are chosen per type to satisfy relevant regulations:
     * <ul>
     *   <li>{@code cardnum} — PCI DSS v4.0 §3.4.1: first 6 + last 4 visible
     *   <li>{@code cardnum_bin8} — ISO/IEC 7812:2017: first 8 + last 4 visible
     *   <li>{@code cvv3} / {@code cvv4} / {@code pin} — fully masked (PCI SAD)
     *   <li>{@code iban} — SEPA/PSD2: first 4 + last 4 characters visible
     *   <li>{@code pain001}, {@code camt053}, {@code mt940}, … — every IBAN inside the document
     *   <li>{@code tckn} / {@code ykn} — KVKK: first 2 + last 2 visible
     *   <li>{@code ssn} — US GLBA: last 4 visible
     *   <li>{@code email} — GDPR Art.5: local part partially masked
     *   <li>{@code phone} — E.164 / country-prefix preserved, last 2 visible
     *   <li>{@code nhs_number} — UK NHS: first 3 + last digit visible
     *   <li>{@code ipv4} — GDPR pseudonymisation: last two octets masked
     * </ul>
     *
     * <p>A type without a masking rule (e.g. {@code product_name}) is returned unchanged.
     * A value the rule cannot parse is masked generically, never returned as it is.
     *
     * @param type  the data type key (case-insensitive), e.g. {@code "cardnum"}, {@code "iban"}
     * @param value the raw value to mask; if {@code null} the method returns {@code null}
     * @return the masked string
     * @throws UnknownDataTypeException if {@code type} is not a mock-jutsu type
     * @since 1.0.0
     */
    public static String mask(String type, String value) {
        if (value == null) return null;
        String t = type == null ? "" : type.strip().toLowerCase(Locale.ROOT);
        UnaryOperator<String> masker = RULES.get(t);
        if (masker == null) {
            if (!Registry.isKnownType(t)) throw new UnknownDataTypeException("Unknown data type '" + type + "'");
            return value;
        }
        try {
            String masked = masker.apply(value);
            if (masker == KEEP || value.contains("*")) return masked;
            // the whole value still readable = the rule did not recognise this format (or it is too short for it)
            boolean open = masked.equals(value) || value.length() >= 4 && masked.contains(value);
            return open ? maskAlphanum(value, 2, 2) : masked;
        } catch (RuntimeException e) {
            return WORD_CHAR.matcher(value).replaceAll("*");   // fail closed
        }
    }
}
