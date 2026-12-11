import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;

/**
 * Dumps N samples per (type, locale) as JSON Lines so the spec-rule catalogue in mock-jutsu-api
 * (tests/spec, run via tests/spec/port_check.py) can check this implementation against the
 * standards — never against the Python output.
 *
 * Usage: java -cp target/mockjutsu-*.jar scripts/spec/SpecDump.java <RegistryClass> <types.txt> <out.jsonl> <N>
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
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }

    public static void main(String[] a) throws Exception {
        Class<?> reg = Class.forName(a[0]);
        Method g = reg.getMethod("generate", String.class, String.class);
        int n = Integer.parseInt(a[3]);
        List<String> types = Files.readAllLines(Path.of(a[1]));
        StringBuilder out = new StringBuilder();
        for (String t : types) {
            if (t.isBlank()) continue;
            for (String loc : new String[]{"TR", "US", "UK", "DE", "FR", "RU"}) {
                for (int i = 0; i < n; i++) {
                    String v;
                    try {
                        v = String.valueOf(g.invoke(null, t, loc));
                    } catch (Exception e) {
                        Throwable c = e.getCause() == null ? e : e.getCause();
                        out.append("{\"t\":").append(esc(t)).append(",\"l\":\"").append(loc)
                           .append("\",\"err\":").append(esc(c.getClass().getSimpleName() + ": " + c.getMessage())).append("}\n");
                        break;
                    }
                    out.append("{\"t\":").append(esc(t)).append(",\"l\":\"").append(loc).append("\",\"v\":").append(esc(v)).append("}\n");
                }
            }
        }
        Files.writeString(Path.of(a[2]), out.toString());
    }
}
