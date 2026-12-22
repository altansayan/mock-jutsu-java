package io.github.altansayan.mockjutsu.generators;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Expected values come from an independent calculation or from published numbers. */
class DerivedValuesTest {

    @Test
    void fastSecp256k1EqualsPlainDoubleAndAdd() {
        assertEquals(EcCrypto.secpMultiplyBaseSlow(BigInteger.ONE), EcCrypto.secpMultiplyBase(BigInteger.ONE));
        BigInteger last = EcCrypto.SECP_N.subtract(BigInteger.ONE);
        assertEquals(EcCrypto.secpMultiplyBaseSlow(last), EcCrypto.secpMultiplyBase(last));
        Random rng = new Random(1);
        for (int i = 0; i < 200; i++) {
            BigInteger k = new BigInteger(1 + rng.nextInt(256), rng).mod(EcCrypto.SECP_N).max(BigInteger.ONE);
            assertEquals(EcCrypto.secpMultiplyBaseSlow(k), EcCrypto.secpMultiplyBase(k), k.toString(16));
        }
    }

    @Test
    void walletsAreDerivedFromTheirPrivateKey() throws Exception {
        for (int i = 0; i < 20; i++) {
            String eth = WalletGen.generate("eth_wallet", "TR");
            EcCrypto.Point p = EcCrypto.secpMultiplyBaseSlow(new BigInteger(field(eth, "private_key"), 16));
            assertEquals(String.format(Locale.ROOT, "04%064x%064x", p.x(), p.y()), field(eth, "public_key"));

            String btc = WalletGen.generate("btc_wallet", "TR");
            p = EcCrypto.secpMultiplyBaseSlow(new BigInteger(field(btc, "private_key"), 16));
            assertEquals(String.format(Locale.ROOT, "0%d%064x", p.y().testBit(0) ? 3 : 2, p.x()), field(btc, "public_key"));

            String sol = WalletGen.generate("sol_wallet", "TR");
            byte[] seed = HexFormat.of().parseHex(field(sol, "private_key"));
            assertEquals(HexFormat.of().formatHex(EcCrypto.ed25519PublicKey(seed)), field(sol, "public_key"));
        }
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\\s*\"([^\"]+)\"").matcher(json);
        assertTrue(m.find(), json);
        return m.group(1);
    }

    @Test
    void carrierCheckDigitsMatchPublishedNumbers() {   // samples of jkeen/tracking_number_data
        for (String s : new String[]{"1Z5R89390357567127", "1Z879E930346834440", "1Z410E7W0392751591", "1Z8V92A70367203024", "1ZXX3150YW44070023"})
            assertEquals(s.charAt(17) - '0', EcommerceGen.upsCheck(s.substring(2, 17)), s);
        for (String s : new String[]{"986578788855", "477179081230", "799531274483", "790535312317", "974367662710"})
            assertEquals(s.charAt(11) - '0', EcommerceGen.fedexCheck(s), s);
        for (int i = 0; i < 200; i++) {
            assertTrue(EcommerceGen.generate("tracking_number", "TR", "ups").matches("1Z[A-Z0-9]{6}\\d{10}"));
            assertTrue(EcommerceGen.generate("tracking_number", "TR", "fedex").matches("\\d{12}"));
        }
    }
}
