package studying.vyshbuild.gateway;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static studying.vyshbuild.gateway.Submission.Status.ANALYSIS_ERROR;
import static studying.vyshbuild.gateway.Submission.Status.RECEIVED;
import static studying.vyshbuild.gateway.Submission.Status.STORED;
import static studying.vyshbuild.gateway.Submission.Status.STORE_ERROR;

@Service
class SubmissionService {
    private final SubmissionRepository repository;
    private final BackendClients backends;

    SubmissionService(SubmissionRepository repository, BackendClients backends) {
        this.repository = repository;
        this.backends = backends;
    }

    Submission submit(String assignmentId, String student, String filename, byte[] bytes) throws IOException {
        var submission = persist(new Submission(UUID.randomUUID(), assignmentId, student, filename,
                Instant.now(), RECEIVED, null));
        try {
            backends.store(submission.id(), bytes);
        } catch (RestClientException e) {
            return persist(submission.withStatus(STORE_ERROR));
        }

        submission = persist(submission.withStatus(STORED));
        try {
            return persist(submission.withReport(backends.analyze(submission.id(), filename)));
        } catch (RestClientException e) {
            return persist(submission.withStatus(ANALYSIS_ERROR));
        }
    }

    Optional<Submission> find(UUID id) throws IOException {
        return repository.find(id);
    }

    List<Submission> byAssignment(String assignmentId) throws IOException {
        return repository.byAssignment(assignmentId);
    }

    private Submission persist(Submission submission) throws IOException {
        repository.save(submission);
        return submission;
    }
}
