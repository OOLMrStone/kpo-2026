package studying.vyshbuild.analyze;

import studying.vyshbuild.contract.AnalysisReport;
import studying.vyshbuild.contract.AnalysisReport.Check;

import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

class ProjectArchiveInspector {
    private static final int MAX_ENTRIES = 512;
    private static final int MAX_EXPANDED_BYTES = 20 * 1024 * 1024;
    private static final Set<String> BUILD_FILES = Set.of("pom.xml", "build.gradle", "build.gradle.kts");

    AnalysisReport inspect(byte[] bytes) throws IOException {
        var temporary = Files.createTempFile("vyshbuild-", ".zip");
        try {
            Files.write(temporary, bytes);
            try (var zip = new ZipFile(temporary.toFile())) {
                return scan(zip);
            } catch (ZipException | EOFException | IllegalArgumentException e) {
                return invalid("Архив ZIP повреждён или не читается.");
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private AnalysisReport scan(ZipFile zip) throws IOException {
        if (zip.size() > MAX_ENTRIES) {
            return invalid("В ZIP больше 512 записей.");
        }
        Set<String> paths = new HashSet<>();
        Set<String> nonEmptyFiles = new HashSet<>();
        byte[] buffer = new byte[8192];
        long expandedSize = 0;
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            String name = entry.getName();
            String path = entry.isDirectory() ? name.substring(0, name.length() - 1) : name;
            if (!safePath(path) || !paths.add(path)) {
                return invalid("В ZIP есть повторяющийся или недопустимый путь.");
            }
            var checksum = new CRC32();
            long size = 0;
            try (var input = zip.getInputStream(entry)) {
                for (int count; (count = input.read(buffer)) != -1;) {
                    size += count;
                    expandedSize += count;
                    if (expandedSize > MAX_EXPANDED_BYTES) {
                        return invalid("Распакованный объём ZIP больше 20 МиБ.");
                    }
                    checksum.update(buffer, 0, count);
                }
            }
            if (size != entry.getSize() || checksum.getValue() != entry.getCrc()) {
                return invalid("Размер или контрольная сумма записи ZIP не совпадает.");
            }
            if (!entry.isDirectory() && size > 0) {
                nonEmptyFiles.add(path);
            }
        }

        boolean project = nonEmptyFiles.stream().anyMatch(path -> hasProject(path, nonEmptyFiles));
        return new AnalysisReport(List.of(
                new Check("zip_integrity", true, "Записи ZIP читаются, размеры и контрольные суммы совпадают."),
                new Check("project_layout", project, project
                        ? "Найдены файл сборки и исходники Java."
                        : "Нужны файл сборки и исходник в src/main/java на одном уровне проекта.")));
    }

    private static boolean safePath(String path) {
        if (path.indexOf('\\') >= 0 || path.indexOf(':') >= 0
                || path.codePoints().anyMatch(Character::isISOControl)) {
            return false;
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasProject(String path, Set<String> files) {
        int slash = path.lastIndexOf('/');
        if (slash != path.indexOf('/') || !BUILD_FILES.contains(path.substring(slash + 1))) {
            return false;
        }
        String sourceRoot = path.substring(0, slash + 1) + "src/main/java/";
        return files.stream().anyMatch(file -> file.startsWith(sourceRoot) && file.endsWith(".java"));
    }

    private static AnalysisReport invalid(String message) {
        return new AnalysisReport(List.of(new Check("zip_integrity", false, message)));
    }
}
