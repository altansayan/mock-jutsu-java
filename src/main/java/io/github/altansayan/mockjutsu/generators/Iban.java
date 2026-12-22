package io.github.altansayan.mockjutsu.generators;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Canonical IBAN generator — every generator that embeds an IBAN must call {@link #random}.
 *
 * <p>BBAN structures are copied from the SWIFT IBAN Registry; national check digits are computed
 * where the national standard defines them (FR clé RIB, BE, ES dígitos de control, IT CIN), so the
 * result passes bank-side BBAN validation and not only the ISO 13616 MOD-97 check.
 * Audit 2026-12-11: four separate IBAN routines existed; GB/NL/IT layouts were wrong and FR RIB
 * keys were ~99 % invalid.</p>
 */
public final class Iban {
    private Iban() {}

    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String ALNUM = UPPER + "0123456789";

    /** country → BBAN layout: n = digits, a = letters, c = alphanumeric, 0 = reserved zero,
     *  rib / be / es / cin = national check digits filled in afterwards. */
    private static final Map<String, String[][]> STRUCTURE = Map.of(
        "TR", new String[][]{{"n", "5"}, {"0", "1"}, {"n", "16"}},
        "DE", new String[][]{{"n", "8"}, {"n", "10"}},
        "GB", new String[][]{{"a", "4"}, {"n", "6"}, {"n", "8"}},
        "FR", new String[][]{{"n", "5"}, {"n", "5"}, {"c", "11"}, {"rib", "2"}},
        "NL", new String[][]{{"a", "4"}, {"n", "10"}},
        "BE", new String[][]{{"n", "3"}, {"n", "7"}, {"be", "2"}},
        "AT", new String[][]{{"n", "5"}, {"n", "11"}},
        "ES", new String[][]{{"n", "4"}, {"n", "4"}, {"es", "2"}, {"n", "10"}},
        "IT", new String[][]{{"cin", "1"}, {"n", "5"}, {"n", "5"}, {"c", "12"}},
        "RU", new String[][]{{"n", "9"}, {"n", "5"}, {"n", "15"}}
    );

    public static boolean supports(String country) { return STRUCTURE.containsKey(country); }

    public static String random(ThreadLocalRandom rng, String country) {
        String bban = randomBban(rng, country);
        return country + FinancialGen.ibanCheckDigits(country, bban) + bban;
    }

    static String randomBban(ThreadLocalRandom rng, String country) {
        String[][] spec = STRUCTURE.get(country);
        if (spec == null) throw new IllegalArgumentException("No IBAN structure for " + country);
        String[] parts = new String[spec.length];
        for (int i = 0; i < spec.length; i++) {
            int n = Integer.parseInt(spec[i][1]);
            parts[i] = switch (spec[i][0]) {
                case "n" -> pick(rng, "0123456789", n);
                case "a" -> pick(rng, UPPER, n);
                case "c" -> pick(rng, ALNUM, n);
                case "0" -> "0".repeat(n);
                default -> "";
            };
        }
        switch (country) {
            case "FR" -> parts[3] = ribKey(parts[0], parts[1], parts[2]);
            case "BE" -> {
                long k = Long.parseLong(parts[0] + parts[1]) % 97;
                parts[2] = String.format(java.util.Locale.ROOT, "%02d", k == 0 ? 97 : k);
            }
            case "ES" -> parts[2] = esDc("00" + parts[0] + parts[1]) + esDc(parts[3]);
            case "IT" -> parts[0] = itCin(parts[1] + parts[2] + parts[3]);
            default -> { }
        }
        return String.join("", parts);
    }

    private static String pick(ThreadLocalRandom rng, String alphabet, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(alphabet.charAt(rng.nextInt(alphabet.length())));
        return sb.toString();
    }

    /** Banque de France letter → digit table: A,J→1 B,K,S→2 C,L,T→3 D,M,U→4 E,N,V→5 F,O,W→6 G,P,X→7 H,Q,Y→8 I,R,Z→9 */
    private static final String[] RIB_GROUPS = {"AJ", "BKS", "CLT", "DMU", "ENV", "FOW", "GPX", "HQY", "IRZ"};

    static String ribKey(String bank, String branch, String account) {
        StringBuilder acc = new StringBuilder();
        for (char ch : account.toCharArray()) {
            if (Character.isDigit(ch)) { acc.append(ch); continue; }
            for (int g = 0; g < RIB_GROUPS.length; g++) if (RIB_GROUPS[g].indexOf(ch) >= 0) acc.append(g + 1);
        }
        java.math.BigInteger total = java.math.BigInteger.valueOf(89).multiply(new java.math.BigInteger(bank))
            .add(java.math.BigInteger.valueOf(15).multiply(new java.math.BigInteger(branch)))
            .add(java.math.BigInteger.valueOf(3).multiply(new java.math.BigInteger(acc.toString())));
        return String.format(java.util.Locale.ROOT, "%02d", 97 - total.mod(java.math.BigInteger.valueOf(97)).intValue());
    }

    private static String esDc(String digits) {
        int[] w = {1, 2, 4, 8, 5, 10, 9, 7, 3, 6};
        int s = 0;
        for (int i = 0; i < 10; i++) s += (digits.charAt(i) - '0') * w[i];
        int r = 11 - s % 11;
        return r == 11 ? "0" : r == 10 ? "1" : Integer.toString(r);
    }

    private static final int[] CIN_ODD_DIGIT = {1, 0, 5, 7, 9, 13, 15, 17, 19, 21};
    private static final int[] CIN_ODD_ALPHA = {1, 0, 5, 7, 9, 13, 15, 17, 19, 21, 2, 4, 18, 20, 11, 3, 6, 8, 12, 14, 16, 10, 22, 25, 24, 23};

    /** Italian CIN over ABI(5)+CAB(5)+account(12): odd positions via table, even A=0…/0=0…, mod 26. */
    static String itCin(String body22) {
        int s = 0;
        for (int i = 0; i < body22.length(); i++) {
            char ch = body22.charAt(i);
            if (i % 2 == 0) s += Character.isDigit(ch) ? CIN_ODD_DIGIT[ch - '0'] : CIN_ODD_ALPHA[ch - 'A'];
            else s += Character.isDigit(ch) ? ch - '0' : ch - 'A';
        }
        return String.valueOf((char) ('A' + s % 26));
    }
}
