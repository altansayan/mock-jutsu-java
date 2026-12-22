import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;

/**
 * Dumps N samples per (type, locale) as JSON Lines so the spec-rule catalogue in mock-jutsu-api
 * (tests/spec, run via tests/spec/port_check.py) can check this implementation against the
 * standards — never against the Python output.
 *
 * Samples, with their masked form when a masker class (static mask(type, value)) is given:
 *   java -cp ... scripts/spec/SpecDump.java REGISTRY types.txt out.jsonl N [MASKER]
 * Parameter cases exported by tests/spec/param_cases.py (id, type, locale, qualifier):
 *   java -cp ... scripts/spec/SpecDump.java --params REGISTRY cases.tsv out.jsonl N
 *
 * Kept identical in mock-jutsu-java and mock-jutsu-jmeter.
 */
public class SpecDump {
    static String esc(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format(Locale.ROOT, "\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }

    static String error(InvocationTargetException e) {
        return ",\"err\":" + esc(e.getCause().getClass().getSimpleName() + ": " + e.getCause().getMessage()) + "}\n";
    }

    public static void main(String[] a) throws Exception {
        if (a[0].equals("--params")) params(Arrays.copyOfRange(a, 1, a.length));
        else samples(a);
    }

    static void samples(String[] a) throws Exception {
        Method generate = Class.forName(a[0]).getMethod("generate", String.class, String.class);
        Method mask = a.length > 4 ? Class.forName(a[4]).getMethod("mask", String.class, String.class) : null;
        int n = Integer.parseInt(a[3]);
        StringBuilder out = new StringBuilder();
        for (String t : Files.readAllLines(Path.of(a[1]))) {
            if (t.isBlank()) continue;
            for (String loc : new String[]{"TR", "US", "UK", "DE", "FR", "RU"}) {
                for (int i = 0; i < n; i++) {
                    out.append("{\"t\":").append(esc(t)).append(",\"l\":\"").append(loc).append('"');
                    try {
                        String v = String.valueOf(generate.invoke(null, t, loc));
                        out.append(",\"v\":").append(esc(v));
                        if (mask != null) out.append(",\"m\":").append(esc(String.valueOf(mask.invoke(null, t, v))));
                        out.append("}\n");
                    } catch (InvocationTargetException e) {
                        out.append(error(e));
                        break;
                    }
                }
            }
        }
        Files.writeString(Path.of(a[2]), out.toString());
    }

    static void params(String[] a) throws Exception {
        Method generate = Class.forName(a[0]).getMethod("generate", String.class, String.class, String.class);
        int n = Integer.parseInt(a[3]);
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(Path.of(a[1]))) {
            String[] row = line.split("\t", -1);
            for (int i = 0; i < n; i++) {
                out.append("{\"c\":").append(row[0]);
                try {
                    String v = String.valueOf(generate.invoke(null, row[1], row[2], row[3]));
                    out.append(",\"v\":").append(esc(v)).append("}\n");
                } catch (InvocationTargetException e) {
                    out.append(error(e));
                    break;
                }
            }
        }
        Files.writeString(Path.of(a[2]), out.toString());
    }
}
