package io.github.altansayan.mockjutsu.generators;


import io.github.altansayan.mockjutsu.UnknownDataTypeException;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

/** Barcode — EAN-13, EAN-8, UPC-A, ISBN-13, ISBN-10, GS1-128. Mirrors barcode.py. */
public final class BarcodeGen {

    private BarcodeGen() {}

    // GS1 Country/Region Prefixes — public list at gs1.org/standards/id-keys/prefix
    private static final java.util.Map<String, int[]> GS1_PREFIXES = java.util.Map.of(
        "TR", new int[]{868, 869},
        "US", new int[]{0,1,2,3,4,5,6,7,8,9,10,11,12,13},
        "UK", new int[]{500,501,502,503,504,505,509},
        "DE", new int[]{400,401,410,420,430,440},
        "FR", new int[]{300,310,320,330,340,350,360,370},
        "RU", new int[]{460,461,462,463,464,465,469}
    );
    private static final int[] GS1_PREFIXES_DEFAULT = {0, 300, 400, 500, 868, 460};

    private static final java.util.Map<String, int[]> EAN8_PREFIXES = java.util.Map.of(
        "TR", new int[]{868, 869},
        "US", new int[]{100,110,120,139},   // GS1 US GS1-8 prefixes; 000–099/200–299 are RCN-8 (internal)
        "UK", new int[]{500,501,502},
        "DE", new int[]{400,401,402},
        "FR", new int[]{300,301,302},
        "RU", new int[]{460,461,462}
    );

    private static final int[] UPCA_SYSTEMS = {0,0,0,0,1,3,6,7,8};
    private static final int[] ISBN10_GROUPS = {0,1,2,3,4,5,7};

    public static String generate(String type, String locale) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case "ean13"   -> ean13(rng, locale);
            case "ean8"    -> ean8(rng, locale);
            case "upca"    -> upcA(rng);
            case "isbn13"  -> isbn13(rng);
            case "isbn10"  -> isbn10(rng);
            case "gs1_128" -> gs1128(rng);
            default        -> throw new UnknownDataTypeException("Unknown barcode type '" + type + "'");
        };
    }

    // EAN-13: 3-digit GS1 prefix + 9 random digits + MOD-10 check
    static String ean13(ThreadLocalRandom rng, String locale) {
        int[] prefixes = GS1_PREFIXES.getOrDefault(locale.toUpperCase(java.util.Locale.ROOT), GS1_PREFIXES_DEFAULT);
        int prefix = prefixes[rng.nextInt(prefixes.length)];
        String prefixStr = String.format(java.util.Locale.ROOT, "%03d", prefix);
        int[] d = new int[13];
        for (int i = 0; i < 3; i++) d[i] = prefixStr.charAt(i) - '0';
        for (int i = 3; i < 12; i++) d[i] = rng.nextInt(0, 10);
        d[12] = ean13Check(d, 12);
        return digitsToString(d);
    }

    // EAN-8: 3-digit GS1 prefix + 4 random digits + MOD-10 check
    static String ean8(ThreadLocalRandom rng, String locale) {
        int[] prefixes = EAN8_PREFIXES.getOrDefault(locale.toUpperCase(java.util.Locale.ROOT), GS1_PREFIXES_DEFAULT);
        int prefix = prefixes[rng.nextInt(prefixes.length)];
        String prefixStr = String.format(java.util.Locale.ROOT, "%03d", prefix);
        int[] d = new int[8];
        for (int i = 0; i < 3; i++) d[i] = prefixStr.charAt(i) - '0';
        for (int i = 3; i < 7; i++) d[i] = rng.nextInt(0, 10);
        d[7] = ean13Check(d, 7);
        return digitsToString(d);
    }

    // UPC-A — weighted system digit + 10 random digits + MOD-10 check
    static String upcA(ThreadLocalRandom rng) {
        int[] d = new int[12];
        d[0] = UPCA_SYSTEMS[rng.nextInt(UPCA_SYSTEMS.length)];
        for (int i = 1; i < 11; i++) d[i] = rng.nextInt(0, 10);
        d[11] = ean13Check(d, 11);
        return digitsToString(d);
    }

    // ISBN-13 = EAN-13 with prefix 978 or 979
    // International ISBN Agency: registration groups under 978, and under 979 (979-0 is ISMN, not ISBN).
    private static final int[] ISBN_GROUPS_978 = {0, 1, 2, 3, 4, 5, 7, 89, 91, 962, 968};
    private static final int[] ISBN_GROUPS_979 = {8, 10, 11, 12};
    // Registrant ranges assigned by ISBN International (RangeMessage, file date Sun, 4 Jan 2026 16:49:25 GMT).
    private static final java.util.Map<String, String[]> ISBN_RANGES = java.util.Map.ofEntries(
        java.util.Map.entry("978-0", new String[]{"00-19", "200-227", "2280-2289", "229-368", "3690-3699", "370-638", "6390-6397", "6398000-6399999", "640-644", "6450000-6459999", "646-647", "6480000-6489999", "649-654", "6550-6559", "656-699", "7000-8499", "85000-89999", "900000-900370", "9003710-9003719", "900372-949999", "9500000-9999999"}),
        java.util.Map.entry("978-1", new String[]{"000-009", "01-02", "030-034", "0350-0399", "040-047", "0480-0499", "05-05", "0670000-0699999", "0700-0999", "100-397", "3980-5499", "55000-64999", "6500-6799", "68000-68599", "6860-7139", "714-716", "7170-7319", "7320000-7399999", "74000-76199", "7620-7634", "7635000-7649999", "76500-77499", "7750000-7753999", "77540-77639", "7764000-7764999", "77650-77699", "7770000-7782999", "77830-78999", "7900-7999", "80000-80049", "80050-80499", "80500-83799", "8380000-8384999", "83850-86719", "8672-8675", "86760-86979", "869800-915999", "9160000-9165059", "916506-916869", "9168700-9169079", "916908-919163", "9191640-9195649", "919565-919599", "9196000-9196549", "919655-972999", "9730-9877", "987800-991149", "9911500-9911999", "991200-998989", "9989900-9999999"}),
        java.util.Map.entry("978-2", new String[]{"00-19", "200-349", "35000-39999", "400-486", "487000-494999", "495-495", "4960-4966", "49670-49699", "497-527", "5280-5299", "530-699", "7000-8399", "84000-89999", "900000-919799", "91980-91980", "919810-919942", "9199430-9199689", "919969-949999", "9500000-9999999"}),
        java.util.Map.entry("978-3", new String[]{"00-02", "030-033", "0340-0369", "03700-03999", "04-19", "200-389", "39-39", "400-688", "68900-69499", "6950-8499", "85000-89999", "900000-949999", "9500000-9539999", "95400-96999", "9700000-9849999", "98500-99959", "9996-9999"}),
        java.util.Map.entry("978-4", new String[]{"00-19", "200-699", "7000-8499", "85000-89999", "900000-949999", "9500000-9999999"}),
        java.util.Map.entry("978-5", new String[]{"00000-00499", "0050-0099", "01-19", "200-361", "3620-3623", "36240-36299", "363-420", "4210-4299", "430-430", "4310-4399", "440-440", "4410-4499", "450-603", "6040000-6049999", "605-699", "7000-8499", "85000-89999", "900000-909999", "91000-91999", "9200-9299", "93000-94999", "9500000-9500999", "9501-9799", "98000-98999", "9900000-9909999", "9910-9999"}),
        java.util.Map.entry("978-7", new String[]{"00-09", "100-499", "5000-7999", "80000-89999", "900000-999999"}),
        java.util.Map.entry("978-89", new String[]{"00-24", "250-549", "5500-8499", "85000-94999", "950000-969999", "97000-98999", "990-999"}),
        java.util.Map.entry("978-91", new String[]{"0-1", "20-49", "500-649", "7000-8199", "85000-94999", "970000-999999"}),
        java.util.Map.entry("978-962", new String[]{"00-19", "200-699", "7000-8499", "85000-86999", "8700-8999", "900-999"}),
        java.util.Map.entry("978-968", new String[]{"01-39", "400-499", "5000-7999", "800-899", "9000-9999"}),
        java.util.Map.entry("979-10", new String[]{"00-19", "200-699", "7000-8999", "90000-97599", "976000-999999"}),
        java.util.Map.entry("979-11", new String[]{"00-23", "24000-24999", "250-549", "5500-8499", "85000-94999", "950000-999999"}),
        java.util.Map.entry("979-12", new String[]{"200-299", "5450-5999", "80000-84999", "985000-999999"}),
        java.util.Map.entry("979-8", new String[]{"200-229", "230-239", "2400-2599", "2600-2799", "2800-2999", "3000-3199", "3200-3499", "3500-8849", "88500-89999", "90000-90999", "9850000-9899999", "9900000-9929999", "9930000-9959999", "9985000-9999999"})
    );

    /** Registrant + publication digits (9 − len(group)) with the registrant inside an assigned range. */
    private static String isbnBody(ThreadLocalRandom rng, String prefix, String group) {
        int n = 9 - group.length();
        java.util.List<String[]> ok = new java.util.ArrayList<>();
        for (String r : ISBN_RANGES.get(prefix + "-" + group)) {
            String[] lh = r.split("-");
            if (lh[0].length() < n) ok.add(lh);
        }
        String[] lh = ok.get(rng.nextInt(ok.size()));
        long reg = rng.nextLong(Long.parseLong(lh[0]), Long.parseLong(lh[1]) + 1);
        StringBuilder sb = new StringBuilder(String.format(java.util.Locale.ROOT, "%0" + lh[0].length() + "d", reg));
        while (sb.length() < n) sb.append(rng.nextInt(10));
        return sb.toString();
    }


    private static String isbn13(ThreadLocalRandom rng) {
        int[] d = new int[13];
        boolean is978 = rng.nextBoolean();
        int[] groups = is978 ? ISBN_GROUPS_978 : ISBN_GROUPS_979;
        String pfx = is978 ? "978" : "979";
        String grp = String.valueOf(groups[rng.nextInt(groups.length)]);
        String head = pfx + grp + isbnBody(rng, pfx, grp);
        for (int i = 0; i < 12; i++) d[i] = head.charAt(i) - '0';
        d[12] = ean13Check(d, 12);
        return digitsToString(d);
    }

    // ISBN-10: 9 digits + check (mod 11, X=10)
    private static String isbn10(ThreadLocalRandom rng) {
        int[] d = new int[9];
        d[0] = ISBN10_GROUPS[rng.nextInt(ISBN10_GROUPS.length)];
        String body = isbnBody(rng, "978", String.valueOf(d[0]));
        for (int i = 1; i < 9; i++) d[i] = body.charAt(i - 1) - '0';
        int sum = 0;
        for (int i = 0; i < 9; i++) sum += d[i] * (10 - i);
        int check = (11 - (sum % 11)) % 11;
        StringBuilder sb = new StringBuilder();
        for (int v : d) sb.append(v);
        sb.append(check == 10 ? "X" : String.valueOf(check));
        return sb.toString();
    }

    // GS1-128: AI(01) GTIN-14, AI(17) expiry YYMMDD, AI(10) lot — GS1 v24.0 §5.4
    private static final String GS1_LOT_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static String gs1128(ThreadLocalRandom rng) {
        // GTIN-14: indicator(1) + company(7) + item_ref(5) + check(1)
        int indicator = rng.nextInt(9);
        int[] payload = new int[13];
        payload[0] = indicator;
        for (int i = 1; i < 13; i++) payload[i] = rng.nextInt(0, 10);
        StringBuilder gtin14 = new StringBuilder(14);
        for (int v : payload) gtin14.append(v);
        gtin14.append(ean13Check(payload, 13));

        // AI(17): expiry YYMMDD — future date within 730 days
        LocalDate expiry = LocalDate.now().plusDays(rng.nextInt(730));
        String expiryStr = String.format(java.util.Locale.ROOT, "%02d%02d%02d",
            expiry.getYear() % 100, expiry.getMonthValue(), expiry.getDayOfMonth());

        // AI(10): 6-char alphanumeric lot
        StringBuilder lot = new StringBuilder(6);
        for (int i = 0; i < 6; i++) lot.append(GS1_LOT_CHARS.charAt(rng.nextInt(GS1_LOT_CHARS.length())));

        return "(01)" + gtin14 + "(17)" + expiryStr + "(10)" + lot;
    }

    // ── EAN check digit algorithm ─────────────────────────────────────────────

    private static int ean13Check(int[] d, int len) {
        // GS1 MOD-10: weight alternates 3,1 starting from the digit closest to the
        // check digit (rightmost), regardless of payload length parity.
        int total = 0;
        for (int i = 0; i < len; i++) {
            int posFromRight = len - 1 - i;
            int weight = (posFromRight % 2 == 0) ? 3 : 1;
            total += d[i] * weight;
        }
        return (10 - (total % 10)) % 10;
    }

    private static String digitsToString(int[] d) {
        StringBuilder sb = new StringBuilder(d.length);
        for (int v : d) sb.append(v);
        return sb.toString();
    }
}
