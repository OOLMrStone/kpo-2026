package studying.vyshbuild.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import studying.vyshbuild.contract.AtomicFiles;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class SubmissionRepository {
    private final Path directory;
    private final JsonMapper json;

    SubmissionRepository(@Value("${vyshbuild.data}") Path directory, JsonMapper json) throws IOException {
        this.directory = Files.createDirectories(directory);
        this.json = json;
    }

    void save(Submission submission) throws IOException {
        AtomicFiles.write(path(submission.id()), json.writeValueAsBytes(submission));
    }

    Optional<Submission> find(UUID id) throws IOException {
        try {
            return Optional.of(read(path(id)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }

    List<Submission> byAssignment(String assignmentId) throws IOException {
        List<Submission> submissions = new ArrayList<>();
        try (var files = Files.newDirectoryStream(directory, "*.json")) {
            for (Path file : files) {
                Submission submission = read(file);
                if (submission.assignmentId().equals(assignmentId)) {
                    submissions.add(submission);
                }
            }
        }
        submissions.sort(Comparator.comparing(Submission::submittedAt).reversed().thenComparing(Submission::id));
        return List.copyOf(submissions);
    }

    private Submission read(Path path) throws IOException {
        return json.readValue(Files.readAllBytes(path), Submission.class);
    }

    private Path path(UUID id) {
        return directory.resolve(id + ".json");
    }
}
