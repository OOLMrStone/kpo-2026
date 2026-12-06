package studying.vyshbuild.analyze;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArtifactInspectorTest {
    private final ArtifactInspector inspector = new ArtifactInspector();

    @Test
    void parsesSyntaxWithoutResolvingTypesOrRunningCode() throws IOException {
        var source = "public class Example { MissingDependency value; }";
        assertTrue(inspector.inspect("Example.java", utf8(source)).passed());
        var invalid = inspector.inspect("Example.java", utf8("class Example {\n int x = ; }"));
        assertFalse(invalid.passed());
        assertTrue(invalid.checks().getFirst().message().contains("Строка 2"));
    }

    @Test
    void rejectsEmptyUnsupportedAndInvalidUtf8() throws IOException {
        assertEquals("non_empty", inspector.inspect("Foo.java", new byte[0]).checks().getFirst().code());
        assertFalse(inspector.inspect("Foo.exe", utf8("class Foo {}")).passed());
        assertEquals("utf8", inspector.inspect("Foo.java", new byte[]{(byte) 0xff}).checks().getFirst().code());
        assertFalse(inspector.inspect("Foo.java", utf8(";")).passed());
    }

    @Test
    void checksZipIntegrityAndLayoutSeparately() throws IOException {
        var passing = zip(Map.of("my-project/build.gradle.kts", utf8("plugins {}"),
                "my-project/src/main/java/Main.java", utf8("class Main {}")));
        assertTrue(inspector.inspect("project.ZIP", passing).passed());

        var noSources = inspector.inspect("project.zip", zip(Map.of("pom.xml", utf8("<project/>"))));
        assertTrue(noSources.checks().getFirst().passed());
        assertFalse(noSources.checks().getLast().passed());

        var splitRoots = zip(Map.of("build.gradle", utf8("plugins {}"),
                "nested/src/main/java/Main.java", utf8("class Main {}")));
        assertFalse(inspector.inspect("project.zip", splitRoots).passed());
        assertFalse(inspector.inspect("project.zip", utf8("invalid ZIP")).passed());
    }

    @Test
    void enforcesArchiveSizeLimitDuringReading() throws IOException {
        int limit = 20 * 1024 * 1024;
        var atLimit = inspector.inspect("project.zip", zip(Map.of("large.txt", new byte[limit])));
        assertTrue(atLimit.checks().getFirst().passed());
        var report = inspector.inspect("project.zip", zip(Map.of("large.txt", new byte[limit + 1])));
        assertFalse(report.passed());
        assertTrue(report.checks().getFirst().message().contains("20 МиБ"));
    }

    @Test
    void acceptsExactly512EntriesAndRejectsOneMore() throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        files.put("build.gradle", utf8("plugins {}"));
        files.put("src/main/java/Main.java", utf8("class Main {}"));
        for (int i = 0; i < 510; i++) {
            files.put("assets/file-" + i + ".txt", new byte[0]);
        }
        assertTrue(inspector.inspect("project.zip", zip(files)).passed());

        files.put("another.txt", new byte[0]);
        var report = inspector.inspect("project.zip", zip(files));
        assertFalse(report.passed());
        assertTrue(report.checks().getFirst().message().contains("512"));
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] zip(Map<String, byte[]> files) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            for (var file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
