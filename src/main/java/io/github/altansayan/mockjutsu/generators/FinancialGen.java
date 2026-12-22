package io.github.altansayan.mockjutsu.generators;



import io.github.altansayan.mockjutsu.InvalidParameterException;
import io.github.altansayan.mockjutsu.UnknownDataTypeException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;

/** Financial generator — mirrors financial.py algorithms (Luhn, MOD-97, IBAN). */
public final class FinancialGen {

    private FinancialGen() {}

    private static final SecureRandom SEC = new SecureRandom();

    // ── Card networks & BINs ──────────────────────────────────────────────────

    // IIN ranges per ISO/IEC 7812 registry (https://en.wikipedia.org/wiki/Payment_card_number).
    // Each range is {low, high, prefixLength}; a range is picked uniformly, then a prefix inside it.
    private static final String[] NETWORK_KEYS = {
        "visa","mastercard","amex","diners","discover","jcb","unionpay","maestro","mir","troy","rupay"};
    private static final int[][][] NETWORK_RANGES = {
        {{4,4,1}},
        {{51,55,2},{2221,2720,4}},
        {{34,34,2},{37,37,2}},
        {{30,30,2},{36,36,2},{38,39,2}},
        {{6011,6011,4},{644,649,3},{65,65,2}},
        {{3528,3589,4}},
        {{62,62,2}},
        {{5018,5018,4},{5020,5020,4},{5038,5038,4},{5893,5893,4},{6304,6304,4},{6759,6759,4},{6761,6763,4}},
        {{2200,2204,4}},
        {{9792,9792,4}},
        {{60,60,2},{65,65,2},{81,82,2},{508,508,3}},
    };
    private static final int[] NETWORK_LENGTHS = {16,16,15,14,16,16,16,16,16,16,16};
    private static final java.util.Map<String,String> NETWORK_ALIASES = java.util.Map.ofEntries(
        java.util.Map.entry("mc","mastercard"), java.util.Map.entry("mastercard","mastercard"),
        java.util.Map.entry("amex","amex"), java.util.Map.entry("americanexpress","amex"),
        java.util.Map.entry("diners","diners"), java.util.Map.entry("dinersclub","diners"),
        java.util.Map.entry("dinersclubinternational","diners"),
        java.util.Map.entry("unionpay","unionpay"), java.util.Map.entry("chinaunionpay","unionpay"),
        java.util.Map.entry("cup","unionpay"),
        java.util.Map.entry("visa","visa"), java.util.Map.entry("discover","discover"),
        java.util.Map.entry("jcb","jcb"), java.util.Map.entry("maestro","maestro"),
        java.util.Map.entry("mir","mir"), java.util.Map.entry("troy","troy"), java.util.Map.entry("rupay","rupay"));

    /**
     * Maps any accepted spelling ("MasterCard", "american express", "mc") to a canonical key.
     * Empty means the default (visa). Unknown networks throw — never a silent Visa fallback.
     */
    public static String normaliseNetwork(String network) {
        if (network == null || network.isBlank()) return "visa";
        String key = network.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
        String canonical = NETWORK_ALIASES.get(key);
        if (canonical == null)
            throw new InvalidParameterException("Unknown card network '" + network + "'. Allowed: "
                + String.join(", ", NETWORK_KEYS) + " (aliases: mc, american express, diners club, union pay, cup)");
        return canonical;
    }

    private static final String[] CARD_TYPES   = {"Credit","Debit"};
    private static final String[] CARD_STATUS  = {"Active","Blocked","Expired"};
    private static final String[] CARD_CATS    = {"Classic","Gold","Platinum","Business"};

    // ── Issuers ────────────────────────────────────────────────────────────────

    private static final String[] ISSUERS_TR = {"Türkbank A.Ş.", "AnadoluFinans", "BosphorusBank", "GüvenFinans", "KırmızıBanka", "Boğaz Finans"};
    private static final String[] ISSUERS_US = {"First National Bank", "Pacific Trust", "American Commerce", "Liberty Bank", "Freedom Financial"};
    private static final String[] ISSUERS_UK = {"Royal Borough Bank", "Crown Finance Trust", "London Clearing Bank", "Imperial Trust", "Commonwealth Bank"};
    private static final String[] ISSUERS_DE = {"Volksbank Nord", "Hamburger Sparkasse", "Berliner Bank", "Rhine Finance", "Saxon Trust"};
    private static final String[] ISSUERS_FR = {"Crédit Parisien", "Banque Nationale", "Société de Crédit", "Paris Finance", "Loire Bank"};
    private static final String[] ISSUERS_RU = {"Народный Банк", "Столичный Банк", "Восточный Кредит", "Русфинанс", "МоскваБанк"};

    // ── Public API ────────────────────────────────────────────────────────────

    public static String generate(String type, String locale) {
        return generate(type, locale, "");
    }

    public static String generate(String type, String locale, String qualifier) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case "cardnum"      -> cardnum(rng, locale, qualifier);
            case "cardnetwork"  -> cardnetwork(rng, locale);
            case "cardtype"     -> pick(rng, CARD_TYPES);
            case "cardstatus"   -> pick(rng, CARD_STATUS);
            case "cardcategory" -> pick(rng, CARD_CATS);
            case "cvv3"         -> String.valueOf(rng.nextInt(100, 1000));
            case "cvv4"         -> String.valueOf(rng.nextInt(1000, 10000));
            case "issuer"       -> issuer(rng, locale);
            case "expiry"       -> expiry(rng);
            case "expirymonth"  -> String.format(java.util.Locale.ROOT, "%02d", rng.nextInt(1, 13));
            case "expiryyear"   -> String.valueOf(rng.nextInt(0, 6) + (java.time.LocalDate.now().getYear() % 100));
            case "pin"          -> String.valueOf(rng.nextInt(1000, 10000));
            case "balance"      -> balance(rng, locale, qualifier);
            case "iban"         -> iban(rng, locale);
            case "credit_score" -> creditScore(rng, locale);
            case "sepa_qr"      -> sepaQr(rng, locale);
            case "emv_qr_p2p"   -> emvQrP2p(rng, locale);
            case "emv_qr_atm"   -> emvQrAtm(rng, locale);
            case "emv_qr_pos"   -> emvQrPos(rng, locale);
            case "3ds_cavv"     -> cavv();
            case "3ds_eci"      -> eci(rng, qualifier);
            default             -> throw new UnknownDataTypeException("Unknown financial type '" + type + "'");
        };
    }

    // ── Card number (Luhn-valid) ──────────────────────────────────────────────

    static String cardnum(ThreadLocalRandom rng, String locale) {
        return cardnum(rng, locale, "");
    }

    static String cardnum(ThreadLocalRandom rng, String locale, String network) {
        String key = normaliseNetwork(network);
        int idx = java.util.Arrays.asList(NETWORK_KEYS).indexOf(key);
        int[] range = NETWORK_RANGES[idx][rng.nextInt(NETWORK_RANGES[idx].length)];
        String prefix = String.format(java.util.Locale.ROOT, "%0" + range[2] + "d", rng.nextInt(range[0], range[1] + 1));
        int length = NETWORK_LENGTHS[idx];
        StringBuilder sb = new StringBuilder(prefix);
        while (sb.length() < length - 1) sb.append(rng.nextInt(0, 10));
        sb.append(IdentityGen.luhnCheckDigit(sb.toString()));
        return sb.toString();
    }

    private static String cardnetwork(ThreadLocalRandom rng, String locale) {
        return NETWORK_KEYS[rng.nextInt(NETWORK_KEYS.length)].toUpperCase(java.util.Locale.ROOT);
    }

    // ── IBAN — ISO 13616 with MOD-97 check digits ────────────────────────────

    private static final String IBAN_ALNUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    static String iban(ThreadLocalRandom rng, String locale) {
        String l = locale.toUpperCase(java.util.Locale.ROOT);
        return switch (l) {
            // Canonical generator: registry BBAN layout + national check digits (Iban.java)
            case "TR" -> Iban.random(rng, "TR");
            case "UK" -> Iban.random(rng, "GB");
            case "DE" -> Iban.random(rng, "DE");
            case "FR" -> Iban.random(rng, "FR");
            case "US" -> "RT:" + BankingGen.routingNumber(rng) + " ACC:" + randomDigits(rng, 12);
            case "RU" -> "BIK:04" + randomDigits(rng, 7) + " ACC:40817" + randomDigits(rng, 15);
            default   -> Iban.random(rng, "TR");
        };
    }

    private static String ibanGeneric(ThreadLocalRandom rng, String prefix, int digitLen) {
        String bban = randomDigits(rng, digitLen);
        String check = ibanCheckDigits(prefix, bban);
        return prefix + check + bban;
    }

    private static String ibanGeneric(ThreadLocalRandom rng, String prefix, String shape) {
        String bban;
        if ("alpha4digit14".equals(shape)) {
            bban = randomAlpha(rng, 4) + randomDigits(rng, 14);
        } else { // digit10alnum11digit2 (FR)
            bban = randomDigits(rng, 10) + randomAlnum(rng, 11) + randomDigits(rng, 2);
        }
        String check = ibanCheckDigits(prefix, bban);
        return prefix + check + bban;
    }

    private static String randomAlpha(ThreadLocalRandom rng, int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append((char) ('A' + rng.nextInt(26)));
        return sb.toString();
    }

    private static String randomAlnum(ThreadLocalRandom rng, int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(IBAN_ALNUM.charAt(rng.nextInt(IBAN_ALNUM.length())));
        return sb.toString();
    }

    static String ibanCheckDigits(String country, String bban) {
        // Rearrange: BBAN + country + "00", then convert to numeric, compute 98 - mod97
        String rearranged = bban + country + "00";
        StringBuilder numeric = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            if (Character.isLetter(c)) numeric.append(c - 'A' + 10);
            else numeric.append(c);
        }
        // Big number MOD 97 via chunked computation
        String numStr = numeric.toString();
        int mod = 0;
        for (int i = 0; i < numStr.length(); i++) {
            mod = (mod * 10 + (numStr.charAt(i) - '0')) % 97;
        }
        int check = 98 - mod;
        return String.format(java.util.Locale.ROOT, "%02d", check);
    }

    // ── Expiry ────────────────────────────────────────────────────────────────

    private static String expiry(ThreadLocalRandom rng) {
        // A live card: expiry strictly after the current month, at most 5 years out.
        java.time.LocalDate now = java.time.LocalDate.now();
        int m = now.getYear() * 12 + (now.getMonthValue() - 1) + rng.nextInt(1, 61);
        return String.format(java.util.Locale.ROOT, "%02d/%02d", m % 12 + 1, (m / 12) % 100);
    }

    // ── Issuer ────────────────────────────────────────────────────────────────

    static String issuer(ThreadLocalRandom rng, String locale) {
        return switch (locale) {
            case "TR" -> pick(rng, ISSUERS_TR);
            case "US" -> pick(rng, ISSUERS_US);
            case "DE" -> pick(rng, ISSUERS_DE);
            case "FR" -> pick(rng, ISSUERS_FR);
            case "UK" -> pick(rng, ISSUERS_UK);
            case "RU" -> pick(rng, ISSUERS_RU);
            default   -> pick(rng, ISSUERS_TR);
        };
    }

    // ── Balance ───────────────────────────────────────────────────────────────

    private static String balance(ThreadLocalRandom rng, String locale, String qualifier) {
        double min = 10.0, max = 50000.0;
        if (!qualifier.isEmpty()) {
            String[] parts = qualifier.split("\\|", 2);
            if (parts.length != 2)
                throw new InvalidParameterException("balance qualifier must be 'min|max', got '" + qualifier + "'");
            try {
                // one side may be empty: "40000|" or "|5"; the other then follows it
                boolean noMin = parts[0].isBlank(), noMax = parts[1].isBlank();
                if (noMin && noMax) throw new NumberFormatException();
                if (!noMin) min = Double.parseDouble(parts[0].trim());
                if (!noMax) max = Double.parseDouble(parts[1].trim());
                if (!(Math.abs(min) <= 1e15 && Math.abs(max) <= 1e15)) throw new NumberFormatException();
                if (noMax && min >= max) max = min + Math.max(Math.abs(min), 1000);
                if (noMin && max <= min) min = max > 0 ? 0 : max - Math.max(Math.abs(max), 1000);
            } catch (NumberFormatException e) {
                throw new InvalidParameterException("balance qualifier must be numeric 'min|max', got '" + qualifier + "'");
            }
            if (min > max) throw new InvalidParameterException("balance: min " + min + " exceeds max " + max);
        }
        // whole cents inside [min, max]: rounding a random double could step outside it
        java.math.BigDecimal cents = java.math.BigDecimal.valueOf(100);
        long lo = java.math.BigDecimal.valueOf(min).multiply(cents).setScale(0, java.math.RoundingMode.CEILING).longValueExact();
        long hi = java.math.BigDecimal.valueOf(max).multiply(cents).setScale(0, java.math.RoundingMode.FLOOR).longValueExact();
        if (lo > hi) throw new InvalidParameterException("balance: no amount with 2 decimals between " + min + " and " + max);
        return java.math.BigDecimal.valueOf(rng.nextLong(lo, hi + 1), 2).toPlainString();
    }

    // ── Credit score ──────────────────────────────────────────────────────────

    private static String creditScore(ThreadLocalRandom rng, String locale) {
        return String.valueOf(rng.nextInt(300, 851));
    }

    // ── SEPA QR ───────────────────────────────────────────────────────────────

    private static String sepaFallbackLocale(String locale) {
        return switch (locale) { case "DE","FR","UK" -> locale; default -> "DE"; };
    }

    private static String[] namePool(String locale, String key) {
        return switch (locale + "_" + key) {
            case "TR_male" -> NameData.TR_MALE; case "TR_female" -> NameData.TR_FEMALE; case "TR_last" -> NameData.TR_LAST;
            case "US_male" -> NameData.US_MALE; case "US_female" -> NameData.US_FEMALE; case "US_last" -> NameData.US_LAST;
            case "UK_male" -> NameData.UK_MALE; case "UK_female" -> NameData.UK_FEMALE; case "UK_last" -> NameData.UK_LAST;
            case "DE_male" -> NameData.DE_MALE; case "DE_female" -> NameData.DE_FEMALE; case "DE_last" -> NameData.DE_LAST;
            case "FR_male" -> NameData.FR_MALE; case "FR_female" -> NameData.FR_FEMALE; case "FR_last" -> NameData.FR_LAST;
            case "RU_male" -> NameData.RU_MALE; case "RU_female" -> NameData.RU_FEMALE; case "RU_last" -> NameData.RU_LAST;
            default -> NameData.DE_MALE;
        };
    }

    private static String randomFullName(ThreadLocalRandom rng, String locale) {
        String first = pick(rng, namePool(locale, rng.nextBoolean() ? "male" : "female"));
        String last = pick(rng, namePool(locale, "last"));
        return first + " " + last;
    }

    private static String sepaQr(ThreadLocalRandom rng, String locale) {
        String sepaLoc = sepaFallbackLocale(locale);
        String name = randomFullName(rng, sepaLoc);
        String ibanStr = iban(rng, sepaLoc);
        String bicCc = switch (sepaLoc) { case "DE" -> "DE"; case "FR" -> "FR"; case "UK" -> "GB"; default -> "DE"; };
        String bic = randomAlpha(rng, 4) + bicCc + "2X";
        String amount = rng.nextInt(10, 1000) + "." + (rng.nextBoolean() ? "00" : "50");
        // EPC069-12 §3.2: line 10 = structured creditor reference (ISO 11649 RF only),
        // line 11 = unstructured text. Exactly one of the two is filled.
        String structured = "", text = "";
        if (rng.nextBoolean()) structured = BankingGen.creditorRef(rng);
        else text = "INV-" + java.time.LocalDate.now().getYear() + "-" + rng.nextInt(1000, 10000);
        return String.format(java.util.Locale.ROOT, "BCD\n002\n1\nSCT\n%s\n%s\n%s\nEUR%s\n\n%s\n%s\n", bic, name, ibanStr, amount, structured, text);
    }

    // ── EMV QR ────────────────────────────────────────────────────────────────

    private static final java.util.Map<String,String> EMV_CURRENCY = java.util.Map.of(
        "TR","949", "DE","978", "FR","978", "US","840", "UK","826", "RU","643");
    private static final java.util.Map<String,String> EMV_COUNTRY = java.util.Map.of(
        "TR","TR", "DE","DE", "FR","FR", "US","US", "UK","GB", "RU","RU");
    private static final java.util.Map<String,String> EMV_CITY = java.util.Map.of(
        "TR","ISTANBUL", "DE","BERLIN", "FR","PARIS", "US","NEW YORK", "UK","LONDON", "RU","MOSCOW");

    private static String[] emvLocaleData(String locale) {
        String loc = EMV_CURRENCY.containsKey(locale) ? locale : "TR";
        return new String[]{loc, EMV_CURRENCY.get(loc), EMV_COUNTRY.get(loc)};
    }

    private static String crc16Emvco(String data) {
        int crc = 0xFFFF;
        for (int i = 0; i < data.length(); i++) {
            crc ^= (data.charAt(i) & 0xFF) << 8;
            for (int b = 0; b < 8; b++) {
                crc = ((crc & 0x8000) != 0) ? ((crc << 1) ^ 0x1021) : (crc << 1);
                crc &= 0xFFFF;
            }
        }
        return String.format(java.util.Locale.ROOT, "%04X", crc);
    }

    private static String tlv(String tag, String value) {
        return tag + String.format(java.util.Locale.ROOT, "%02d", value.length()) + value;
    }

    // EMVCo MPM v1.1: templates 26–51 must contain sub-ID 00 (Globally Unique Identifier);
    // 52 MCC, 58 country, 59 name and 60 city are mandatory.
    private static final String EMV_GUI = "com.example.mockjutsu";   // reverse domain (RFC 2606 example.com)

    private static String emvMai(String account) {
        return tlv("26", tlv("00", EMV_GUI) + tlv("01", account));
    }

    private static String emvCity(String loc) {
        return tlv("60", truncate(EMV_CITY.getOrDefault(loc, "ISTANBUL"), 15));
    }

    private static String emvQrP2p(ThreadLocalRandom rng, String locale) {
        String[] ld = emvLocaleData(locale);
        String loc = ld[0], currency = ld[1], countryCode = ld[2];
        // EMVCo MPM: Merchant Name (59) is "ans" (ASCII) and at most 25 characters.
        String name = truncate(TextUtil.toAscii(randomFullName(rng, loc)), 25);
        String ibanStr = iban(rng, loc);
        String amount = rng.nextInt(10, 5000) + "." + (rng.nextBoolean() ? "00" : "50");

        String p00 = "000201";
        String p01 = "010211";
        String p53 = "5303" + currency;
        String p54 = tlv("54", amount);
        String p58 = "5802" + countryCode;
        String p59 = tlv("59", name);
        String p26 = emvMai(ibanStr);
        String p52 = "52044829";   // MCC 4829 — money transfer
        String payload = p00 + p01 + p26 + p52 + p53 + p54 + p58 + p59 + emvCity(loc) + "6304";
        return payload + crc16Emvco(payload);
    }

    private static String emvQrAtm(ThreadLocalRandom rng, String locale) {
        String[] ld = emvLocaleData(locale);
        String loc = ld[0], currency = ld[1], countryCode = ld[2];
        String p00 = "000201";
        String p01 = "010212";
        String p53 = "5303" + currency;
        String p58 = "5802" + countryCode;
        String atmName = "ATM " + loc + "-" + rng.nextInt(1000, 10000);
        String p59 = tlv("59", atmName);
        String tid = "T" + rng.nextInt(1000000, 10000000);
        String token = "TOK" + rng.nextInt(10000000, 100000000);
        String tag6207 = tlv("07", tid);
        String tag6208 = tlv("08", token);
        String tag62Val = tag6207 + tag6208;
        String p62 = tlv("62", tag62Val);
        String p26 = emvMai(tid);
        String p52 = "52046011";   // MCC 6011 — automated cash disbursement
        String payload = p00 + p01 + p26 + p52 + p53 + p58 + p59 + emvCity(loc) + p62 + "6304";
        return payload + crc16Emvco(payload);
    }

    private static String emvQrPos(ThreadLocalRandom rng, String locale) {
        String[] ld = emvLocaleData(locale);
        String loc = ld[0], currency = ld[1], countryCode = ld[2];
        String p00 = "000201";
        String p01 = "010211";
        String mcc = String.valueOf(rng.nextInt(5000, 6000));
        String p52 = "5204" + mcc;
        String p53 = "5303" + currency;
        String[] centOpts = {"00","25","50","75"};
        String amount = rng.nextInt(10, 1000) + "." + centOpts[rng.nextInt(4)];
        String p54 = tlv("54", amount);
        String p58 = "5802" + countryCode;
        String lastName = pick(rng, namePool(loc, "last"));
        String suffix = "TR".equals(loc) ? "A.S." : "DE".equals(loc) ? "GmbH" : "US".equals(loc) ? "LLC" : "LTD";
        String merchName = truncate(TextUtil.toAscii(lastName.toUpperCase(java.util.Locale.ROOT) + " " + suffix), 25);
        String p59 = tlv("59", merchName);
        String city = truncate(EMV_CITY.getOrDefault(loc, "CAPITAL"), 15);   // EMVCo MPM: Merchant City ≤ 15
        String p60 = tlv("60", city);
        String merchId = String.valueOf(rng.nextLong(1000000000L, 10000000000L));
        String p26 = emvMai(merchId);
        String payload = p00 + p01 + p26 + p52 + p53 + p54 + p58 + p59 + p60 + "6304";
        return payload + crc16Emvco(payload);
    }

    // ── 3DS ───────────────────────────────────────────────────────────────────

    private static String cavv() {
        byte[] bytes = new byte[20];
        SEC.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes).substring(0, 28);
    }

    private static String eci(ThreadLocalRandom rng, String network) {
        // EMV 3-DS: Mastercard family uses 00/01/02; the other schemes use 05/06/07.
        return switch (normaliseNetwork(network)) {
            case "mastercard", "maestro" -> pick(rng, new String[]{"00","01","02"});
            default -> pick(rng, new String[]{"05","06","07"});
        };
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    static String randomDigits(ThreadLocalRandom rng, int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(rng.nextInt(0, 10));
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        return (s.length() <= max ? s : s.substring(0, max)).strip();
    }

    private static <T> T pick(ThreadLocalRandom rng, T[] arr) {
        return arr[rng.nextInt(arr.length)];
    }
}
