package studying.vyshbuild.gateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import studying.vyshbuild.contract.AnalysisReport;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubmissionRepositoryTest {
    @TempDir
    Path directory;

    @Test
    void preservesReportsAcrossRestartsAndFiltersByAssignment() throws IOException {
        var mapper = JsonMapper.builder().build();
        var repository = new SubmissionRepository(directory, mapper);
        var first = submission("hw-3", "2026-12-06T16:00:00Z");
        var second = submission("hw-3", "2026-12-06T17:00:00Z")
                .withReport(new AnalysisReport(List.of(new AnalysisReport.Check("syntax", false, "Ошибка"))));
        repository.save(first);
        repository.save(second);
        repository.save(submission("other", "2026-12-06T18:00:00Z"));

        var reopened = new SubmissionRepository(directory, mapper);
        assertEquals(List.of(second, first), reopened.byAssignment("hw-3"));
        assertEquals(Submission.Status.FAILED, reopened.find(second.id()).orElseThrow().status());
        assertTrue(reopened.find(UUID.randomUUID()).isEmpty());
    }

    private static Submission submission(String assignment, String when) {
        return new Submission(UUID.randomUUID(), assignment, "Анна", "Main.java",
                Instant.parse(when), Submission.Status.RECEIVED, null);
    }
}
