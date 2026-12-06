package studying.vyshbuild.analyze;

import com.sun.source.tree.ClassTree;
import com.sun.source.util.JavacTask;
import org.springframework.stereotype.Component;
import studying.vyshbuild.contract.AnalysisReport;
import studying.vyshbuild.contract.AnalysisReport.Check;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Component
class ArtifactInspector {
    private final ProjectArchiveInspector archiveInspector = new ProjectArchiveInspector();

    AnalysisReport inspect(String filename, byte[] artifact) throws IOException {
        if (artifact.length == 0) {
            return report("non_empty", false, "Файл пуст.");
        }
        String name = filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".zip")) {
            return archiveInspector.inspect(artifact);
        }
        if (name.endsWith(".java")) {
            return inspectSource(artifact);
        }
        return report("supported_format", false, "Поддерживаются файлы .java и .zip.");
    }

    private AnalysisReport inspectSource(byte[] bytes) throws IOException {
        String source;
        try {
            source = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return report("utf8", false, "Исходник должен быть в UTF-8.");
        }

        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("-proc:none"), null, List.of(new SourceFile(source)));
            var unit = task.parse().iterator().next();
            var error = diagnostics.getDiagnostics().stream()
                    .filter(item -> item.getKind() == Diagnostic.Kind.ERROR)
                    .findFirst();
            if (error.isPresent()) {
                return report("java_syntax", false, "Строка " + error.get().getLineNumber()
                        + ": " + error.get().getMessage(Locale.ROOT));
            }
            boolean declaresType = unit.getModule() != null
                    || unit.getTypeDecls().stream().anyMatch(ClassTree.class::isInstance);
            return report("java_syntax", declaresType, declaresType
                    ? "Синтаксис Java корректен." : "В файле нет объявления типа или модуля.");
        }
    }

    private static AnalysisReport report(String code, boolean passed, String message) {
        return new AnalysisReport(List.of(new Check(code, passed, message)));
    }

    private static final class SourceFile extends SimpleJavaFileObject {
        private final String source;

        SourceFile(String source) {
            super(URI.create("string:///Submission.java"), Kind.SOURCE);
            this.source = source;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return source;
        }
    }
}
