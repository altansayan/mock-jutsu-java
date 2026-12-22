package io.github.altansayan.mockjutsu;

import io.github.altansayan.mockjutsu.enums.*;
import io.github.altansayan.mockjutsu.masker.Masker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** JVM locale, fail-closed masking and strict typed parameters. */
class RobustnessTest {

    /** Every type, generated and masked while the JVM runs in Arabic, Persian or Turkish. */
    @ParameterizedTest
    @ValueSource(strings = {"ar-EG", "fa-IR", "tr-TR", "th-TH-u-nu-thai"})
    void outputDoesNotDependOnTheJvmLocale(String tag) {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag(tag));
        try {
            for (String type : java.util.Arrays.stream(DataType.values()).map(DataType::key).toList()) {
                for (int i = 0; i < 5; i++) {
                    String v = Registry.generate(type.toUpperCase(Locale.ROOT), "DE");
                    assertTrue(v.chars().noneMatch(c -> Character.isDigit(c) && c > '9'), type + ": " + v);
                    Masker.mask(type.toUpperCase(Locale.ROOT), v);
                }
            }
            assertEquals("****", Masker.mask("PIN", "4321"));
            assertEquals("DE89 **** **** **** **30 00", Masker.mask("IBAN", "DE89370400440532013000"));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void maskingFailsClosed() {
        for (String[] c : new String[][]{{"nin", "QQ123456"}, {"sgk", "12345678901234567890123456"}, {"mac_address", "a4c3.f03d.8e21"},
                {"plate", "34ABC123"}, {"ipv4", "not-an-ip"}, {"birthdate", "14.05.1990"}, {"order_id", "ORD-12"}, {"utr", "12345"},
                {"in_pan", "ABCDE"}, {"username", ""}, {"in_gstin", "29ABC"}}) {
            String masked = Masker.mask(c[0], c[1]);
            assertTrue(c[1].isEmpty() || masked.contains("*") && !masked.contains(c[1]), c[0] + " -> " + masked);
        }
        assertNull(Masker.mask("iban", null));
        assertThrows(UnknownDataTypeException.class, () -> Masker.mask("foo", "123"));
    }

    @Test
    void noIbanSurvivesInBankDocuments() {
        Pattern iban = Pattern.compile("(?<![A-Z0-9])[A-Z]{2}\\d{2}[A-Z0-9]{11,30}(?![A-Z0-9])");
        for (String type : new String[]{"camt053", "mt940", "pain001", "sepa_mandate", "sepa_qr", "transaction"}) {
            for (int i = 0; i < 50; i++) {
                String raw = Registry.generate(type, "DE");
                String masked = Masker.mask(type, raw);
                Matcher m = iban.matcher(raw);
                assertTrue(m.find(), type);
                do assertFalse(masked.contains(m.group()), type); while (m.find());
            }
        }
    }

    @Test
    void everyTypeIsKnownToTheRegistryAndTheEnum() {
        for (DataType t : DataType.values()) assertFalse(Registry.generate(t.key(), "TR").isBlank(), t.key());
        assertTrue(DataType.values().length >= 390);
    }

    @Test
    void enumsRefuseUnknownText() {
        assertEquals(Network.MC, Network.of("mastercard"));
        assertEquals(Network.AMEX, Network.of("American Express"));
        for (Network n : Network.values()) { assertEquals(n, Network.of(n.key())); assertEquals(n, Network.of(n.name())); }
        assertEquals(MockJutsuLocale.GB, MockJutsuLocale.of("uk"));
        assertEquals(Carrier.DHL, Carrier.of("dhl"));
        for (Runnable r : new Runnable[]{() -> Network.of("xyz"), () -> Gender.of("q"), () -> MockJutsuLocale.of("ZZ"),
                () -> Carrier.of("tnt"), () -> CryptoCurrency.of("ltc"), () -> ColorFormat.of("cmyk"),
                () -> HashAlgorithm.of("sha9"), () -> AccountType.of("piggy bank")})
            assertThrows(InvalidParameterException.class, r::run);
    }

    @Test
    void typedParameterOnAForeignTypeIsRefused() {
        for (DataType t : new DataType[]{DataType.SIGNATURE, DataType.REVERSE_REGEX, DataType.TCKN, DataType.IBAN})
            assertThrows(InvalidParameterException.class, () -> MockJutsu.generate(t, MockJutsuLocale.TR, Network.AMEX), t.key());
        assertThrows(InvalidParameterException.class, () -> MockJutsu.generate(DataType.HASH, null, Gender.MALE));
        assertEquals("Savings", MockJutsu.generate(DataType.ACCOUNT_TYPE, null, AccountType.SAVINGS));
        assertThrows(InvalidParameterException.class, () -> MockJutsu.generate("account_type", "TR", "Piggy bank"));
    }

    @Test
    void oneSidedBuildersKeepTheGivenSide() {
        for (int i = 0; i < 200; i++) {
            assertTrue(Integer.parseInt(MockJutsu.age().min(90).generate()) >= 90);
            assertTrue(Integer.parseInt(MockJutsu.age().max(10).generate()) <= 10);
            assertEquals("0", MockJutsu.age().min(0).max(0).generate());
            assertTrue(Double.parseDouble(MockJutsu.balance().min(99999).generate()) >= 99999);
            assertTrue(Double.parseDouble(MockJutsu.balance().max(0).generate()) <= 0);
            assertTrue(MockJutsu.dateRange().from("2045-01-01").generate().compareTo("2045-01-01") >= 0);
            assertTrue(MockJutsu.dateRange().to("1950-01-01").generate().compareTo("1950-01-01") <= 0);
        }
    }
}
