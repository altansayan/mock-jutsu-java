package io.github.altansayan.mockjutsu;

import io.github.altansayan.mockjutsu.enums.DataType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spec-oracle and fail-loudly tests added after the 2026-12 audit (mirrors the Python
 * library's tests/test_spec_oracles.py and tests/test_param_validation.py).
 *
 * <p>Rule: every expected range / list here is copied from a published standard
 * (source next to it). Nothing is read from the generators' own tables — a test
 * that does that is circular and cannot catch a wrong table.
 */
class SpecOracleTest {

    // ── Payment card IIN ranges (ISO/IEC 7812 registry, en.wikipedia.org/wiki/Payment_card_number) ──
    // {low, high, prefixLength}
    private static final Map<String, int[][]> CARD_SPEC = Map.ofEntries(
        Map.entry("visa",       new int[][]{{4,4,1}}),
        Map.entry("mastercard", new int[][]{{51,55,2},{2221,2720,4}}),
        Map.entry("amex",       new int[][]{{34,34,2},{37,37,2}}),
        Map.entry("diners",     new int[][]{{30,30,2},{36,36,2},{38,39,2}}),
        Map.entry("discover",   new int[][]{{6011,6011,4},{644,649,3},{65,65,2}}),
        Map.entry("jcb",        new int[][]{{3528,3589,4}}),
        Map.entry("unionpay",   new int[][]{{62,62,2}}),
        Map.entry("maestro",    new int[][]{{5018,5018,4},{5020,5020,4},{5038,5038,4},{5893,5893,4},
                                            {6304,6304,4},{6759,6759,4},{6761,6763,4}}),
        Map.entry("mir",        new int[][]{{2200,2204,4}}),
        Map.entry("troy",       new int[][]{{9792,9792,4}}),
        Map.entry("rupay",      new int[][]{{60,60,2},{65,65,2},{81,82,2},{508,508,3}}));

    private static boolean luhnOk(String s) {
        int sum = 0;
        for (int i = s.length() - 1, pos = 0; i >= 0; i--, pos++) {
            int d = s.charAt(i) - '0';
            if (pos % 2 == 1) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
        }
        return sum % 10 == 0;
    }

    private static int matchedRange(String pan, int[][] ranges) {
        for (int i = 0; i < ranges.length; i++) {
            int v = Integer.parseInt(pan.substring(0, ranges[i][2]));
            if (v >= ranges[i][0] && v <= ranges[i][1]) return i;
        }
        return -1;
    }

    static Stream<String> networks() { return CARD_SPEC.keySet().stream().sorted(); }

    @ParameterizedTest(name = "{0}")
    @MethodSource("networks")
    void cardNumberInPublishedIinRange(String network) {
        int[][] ranges = CARD_SPEC.get(network);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 3000; i++) {
            String pan = MockJutsu.generate("cardnum", "TR", network);
            assertTrue(luhnOk(pan), network + " Luhn: " + pan);
            int hit = matchedRange(pan, ranges);
            assertTrue(hit >= 0, network + ": " + pan + " outside published IIN ranges");
            seen.add(hit);
        }
        assertEquals(ranges.length, seen.size(), network + ": some published ranges are never produced");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mc", "MasterCard", "master card"})
    void mastercardAliases(String alias) {
        for (int i = 0; i < 200; i++)
            assertTrue(matchedRange(MockJutsu.generate("cardnum", "TR", alias), CARD_SPEC.get("mastercard")) >= 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"xyz", "visaa", "master"})
    void unknownNetworkThrows(String bad) {
        assertThrows(InvalidParameterException.class, () -> MockJutsu.generate("cardnum", "TR", bad));
    }

    // ── NPI: CMS — first digit 1 or 2, Luhn over "80840" + NPI ──
    @Test
    void npiSpec() {
        for (int i = 0; i < 3000; i++) {
            String v = MockJutsu.generate("npi", "US");
            assertTrue(v.matches("[12]\\d{9}"), "NPI first digit: " + v);
            assertTrue(luhnOk("80840" + v), "NPI check digit: " + v);
        }
    }

    // ── FIGI: OMG FIGI 1.0 forbids prefixes BS, BM, GG, GB, GH, KY, VG ──
    @Test
    void figiPrefixNotForbidden() {
        Set<String> forbidden = Set.of("BS", "BM", "GG", "GB", "GH", "KY", "VG");
        for (int i = 0; i < 3000; i++) {
            String v = MockJutsu.generate("figi", "US");
            assertFalse(forbidden.contains(v.substring(0, 2)), "forbidden FIGI prefix: " + v);
        }
    }

    // ── ISBN-13: 979-0 is ISMN; groups assigned under 979 are 8, 10, 11, 12 ──
    @Test
    void isbn13NeverIsmnAndValid979Groups() {
        for (int i = 0; i < 3000; i++) {
            String v = MockJutsu.generate("isbn13", "US");
            assertFalse(v.startsWith("9790"), "979-0 is ISMN: " + v);
            if (v.startsWith("979"))
                assertTrue(v.charAt(3) == '8' || Set.of("10", "11", "12").contains(v.substring(3, 5)), "979 group: " + v);
        }
    }

    // ── USPS Publication 199 v29 §4.6 MOD 10 ──
    private static int uspsCheck(String payload) {
        int even = 0, odd = 0;
        for (int i = payload.length() - 1, pos = 0; i >= 0; i--, pos++) {
            int d = payload.charAt(i) - '0';
            if (pos % 2 == 0) even += d; else odd += d;
        }
        return (10 - (even * 3 + odd) % 10) % 10;
    }

    @Test
    void uspsOracleMatchesPub199Example() {
        assertEquals(0, uspsCheck("921239123456781234567"));
    }

    @Test
    void uspsTrackingCheckDigit() {
        for (int i = 0; i < 2000; i++) {
            String v = MockJutsu.generate("tracking_number", "US", "usps");
            assertTrue(v.matches("\\d{22}"), v);
            assertEquals(uspsCheck(v.substring(0, 21)), v.charAt(21) - '0', "USPS Pub 199: " + v);
        }
    }

    // ── EMV QR (EMVCo MPM): ASCII only, Merchant Name ≤ 25, City ≤ 15 ──
    private static Map<String, String> tlv(String s) {
        Map<String, String> out = new HashMap<>();
        int i = 0;
        while (i < s.length()) {
            String tag = s.substring(i, i + 2);
            int len = Integer.parseInt(s.substring(i + 2, i + 4));
            out.put(tag, s.substring(i + 4, i + 4 + len));
            i += 4 + len;
        }
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"emv_qr_p2p", "emv_qr_pos", "emv_qr_atm"})
    void emvQrAsciiAndLengths(String type) {
        for (String loc : List.of("TR", "US", "UK", "DE", "FR", "RU")) {
            for (int i = 0; i < 200; i++) {
                String v = MockJutsu.generate(type, loc);
                for (char c : v.toCharArray()) assertTrue(c >= 0x20 && c <= 0x7E, "non-ASCII: " + v);
                Map<String, String> t = tlv(v);
                assertTrue(t.get("59").length() >= 1 && t.get("59").length() <= 25, "name: " + t.get("59"));
                if (t.containsKey("60")) assertTrue(t.get("60").length() <= 15, "city: " + t.get("60"));
            }
        }
    }

    // ── age bounds ──
    @Test
    void ageEqualBoundsIsExact() {
        for (int i = 0; i < 200; i++) assertEquals("30", MockJutsu.generate("age", "TR", "30-30"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"80-18", "abc", "18"})
    void ageInvalidQualifierThrows(String q) {
        assertThrows(InvalidParameterException.class, () -> MockJutsu.generate("age", "TR", q));
    }

    // ── fail loudly: every type × every locale; invalid locale; stray qualifier ──
    static Stream<String> allTypes() {
        return Arrays.stream(DataType.values()).map(DataType::key).sorted();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("allTypes")
    void everyTypeEveryLocaleAndInvalidLocale(String type) {
        for (String loc : Registry.SUPPORTED_LOCALES) assertNotNull(MockJutsu.generate(type, loc));
        assertThrows(InvalidParameterException.class, () -> MockJutsu.generate(type, "ZZ"));
        if (!Registry.QUALIFIER_TYPES.contains(type))
            assertThrows(InvalidParameterException.class, () -> MockJutsu.generate(type, "TR", "amex"));
    }

    @Test
    void gbIsAcceptedAsUk() {
        assertTrue(MockJutsu.generate("iban", "GB").startsWith("GB"));
    }

    @Test
    void qualifierTypesAreRealTypes() {
        Set<String> all = new HashSet<>();
        for (DataType dt : DataType.values()) all.add(dt.key());
        for (String t : Registry.QUALIFIER_TYPES) assertTrue(all.contains(t), "unknown qualifier type: " + t);
    }

    @Test
    void enumQualifiersRejectUnknownValues() {
        String[][] bad = {
            {"crypto_address", "ltc"}, {"tracking_number", "aras"}, {"hash", "sha3_256"}, {"hash", "blake2b"},
            {"color", "cmyk"}, {"mnemonic", "13"}, {"firstname", "x"}, {"forex_rate", "XXX/YYY"},
            {"date_between", "2025-01-01|2020-01-01"}, {"date_between", "bozuk|tarih"}, {"ai_embedding", "0"},
            {"ai_sparse_vector", "10|11"}, {"balance", "500|10"}, {"icd10", "maybe"}, {"swift_mt103", "lenient"},
            {"psd2_consent", "-5"},
        };
        for (String[] c : bad)
            assertThrows(InvalidParameterException.class, () -> MockJutsu.generate(c[0], "TR", c[1]), c[0] + "/" + c[1]);
    }

    @Test
    void forexAcceptsCompactAndInversePairs() {
        double v = Double.parseDouble(MockJutsu.generate("forex_rate", "US", "EURUSD"));
        assertTrue(v >= 1.0 && v <= 1.2, "EURUSD: " + v);
        double inv = Double.parseDouble(MockJutsu.generate("forex_rate", "US", "USD/EUR"));
        assertTrue(inv >= 0.8 && inv <= 1.0, "USD/EUR: " + inv);
    }

    @Test
    void cryptoCurrencyIsHonoured() {
        assertTrue(MockJutsu.generate("crypto_address", "TR", "eth").startsWith("0x"));
    }

    @Test
    void noErrorStringsReturnedFromSources() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                List<String> lines = Files.readAllLines(f, java.nio.charset.StandardCharsets.ISO_8859_1);
                for (int i = 0; i < lines.size(); i++)
                    if (lines.get(i).matches(".*(return|->)\\s*\"ERROR.*")) offenders.add(f.getFileName() + ":" + (i + 1));
            }
        }
        assertTrue(offenders.isEmpty(), "ERROR strings returned as data: " + offenders);
    }
}
