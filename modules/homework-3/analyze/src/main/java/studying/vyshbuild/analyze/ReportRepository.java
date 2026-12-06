package studying.vyshbuild.analyze;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import studying.vyshbuild.contract.AnalysisReport;
import studying.vyshbuild.contract.AtomicFiles;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

@Repository
class ReportRepository {
    private final Path directory;
    private final JsonMapper json;

    ReportRepository(@Value("${vyshbuild.data}") Path directory, JsonMapper json) throws IOException {
        this.directory = Files.createDirectories(directory);
        this.json = json;
    }

    Optional<AnalysisReport> find(UUID id) throws IOException {
        try {
            return Optional.of(json.readValue(Files.readAllBytes(path(id)), AnalysisReport.class));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }

    synchronized AnalysisReport saveOnce(UUID id, AnalysisReport report) throws IOException {
        var previous = find(id);
        if (previous.isPresent()) {
            return previous.get();
        }
        AtomicFiles.write(path(id), json.writeValueAsBytes(report));
        return report;
    }

    private Path path(UUID id) {
        return directory.resolve(id + ".json");
    }
}
