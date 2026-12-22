package io.github.altansayan.mockjutsu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The README once showed DataType.CARDNUM_BIN8, which does not exist, and outdated masked values. */
class ReadmeExamplesTest {

    private static final Pattern JAVA_BLOCK = Pattern.compile("```java\\R(.*?)```", Pattern.DOTALL);
    private static final Pattern MASKER_LINE = Pattern.compile(
            "MockJutsu\\.masker\\((?:DataType\\.(\\w+)|\"(\\w+)\"),\\s*\"([^\"]*)\"\\);\\s*// → \"([^\"]*)\"");

    private static String readme() throws Exception {
        return Files.readString(Path.of("README.md"));
    }

    @Test
    void everyJavaExampleCompiles(@TempDir Path out) throws Exception {
        List<String> blocks = new ArrayList<>();
        for (Matcher m = JAVA_BLOCK.matcher(readme()); m.find(); ) blocks.add(m.group(1));
        assertTrue(blocks.size() >= 6, "README Java examples not found");

        // The "Imports" section tells readers to add these to every file.
        String imports = "import io.github.altansayan.mockjutsu.*;\nimport io.github.altansayan.mockjutsu.enums.*;\n"
                + "import java.util.*;\n" + blocks.stream().filter(b -> b.contains("import static")).findFirst()
                        .orElseThrow().lines().filter(l -> l.startsWith("import")).collect(Collectors.joining("\n"));

        List<JavaFileObject> sources = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            String own = blocks.get(i).lines().filter(l -> l.startsWith("import")).collect(Collectors.joining("\n"));
            String body = blocks.get(i).lines().filter(l -> !l.startsWith("import")).collect(Collectors.joining("\n"));
            String name = "ReadmeBlock" + (i + 1);
            String code = imports + "\n" + own + "\nclass " + name + " { static void run() throws Exception {\n" + body + "\n} }\n";
            sources.add(new SimpleJavaFileObject(URI.create("string:///" + name + ".java"), JavaFileObject.Kind.SOURCE) {
                @Override public CharSequence getCharContent(boolean ignore) { return code; }
            });
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        StringWriter errors = new StringWriter();
        boolean ok = compiler.getTask(errors, null, null,
                List.of("-d", out.toString(), "-cp", Path.of("target", "classes").toString(), "-proc:none"),
                null, sources).call();
        assertTrue(ok, () -> "README example does not compile:\n" + errors);
    }

    @Test
    void maskerExamplesShowTheRealOutput() throws Exception {
        int seen = 0;
        for (Matcher m = MASKER_LINE.matcher(readme()); m.find(); seen++) {
            String type = m.group(1) != null ? m.group(1).toLowerCase(Locale.ROOT) : m.group(2);
            assertEquals(m.group(4), MockJutsu.masker(type, m.group(3)), "README output of " + type);
        }
        assertTrue(seen >= 7, "masker examples not found");
    }
}
