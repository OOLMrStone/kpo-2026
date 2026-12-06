package studying.vyshbuild.gateway;

import studying.vyshbuild.contract.AnalysisReport;

import java.time.Instant;
import java.util.UUID;

record Submission(UUID id, String assignmentId, String student, String filename, Instant submittedAt,
                  Status status, AnalysisReport report) {
    enum Status {
        RECEIVED, STORED, PASSED, FAILED, STORE_ERROR, ANALYSIS_ERROR
    }

    Submission withStatus(Status next) {
        return new Submission(id, assignmentId, student, filename, submittedAt, next, null);
    }

    Submission withReport(AnalysisReport result) {
        Status outcome = result.passed() ? Status.PASSED : Status.FAILED;
        return new Submission(id, assignmentId, student, filename, submittedAt, outcome, result);
    }
}
