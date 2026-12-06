package studying.vyshbuild.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class SubmissionServiceTest {
    @TempDir
    Path directory;

    private HttpServer server;
    private SubmissionService service;
    private SubmissionRepository repository;
    private final List<Submission.Status> checkpoints = Collections.synchronizedList(new ArrayList<>());

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        repository = new SubmissionRepository(directory, JsonMapper.builder().build());
        service = new SubmissionService(repository, new BackendClients(url, url));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void unexpectedStoreSuccessCodeDoesNotStartAnalysis() throws IOException {
        stub("/internal/artifacts/", 200, "ok");
        stub("/internal/reports/", 200, report());

        var attempt = submit();

        assertEquals(Submission.Status.STORE_ERROR, attempt.status());
        assertNull(attempt.report());
        assertEquals(List.of(Submission.Status.RECEIVED), checkpoints);
        assertEquals(attempt, repository.find(attempt.id()).orElseThrow());
    }

    @Test
    void persistsStoredBeforeAnalysisAndKeepsTechnicalFailure() throws IOException {
        stub("/internal/artifacts/", 204, "");
        stub("/internal/reports/", 503, "");

        var attempt = submit();

        assertEquals(Submission.Status.ANALYSIS_ERROR, attempt.status());
        assertNull(attempt.report());
        assertEquals(List.of(Submission.Status.RECEIVED, Submission.Status.STORED), checkpoints);
        assertEquals(attempt, repository.find(attempt.id()).orElseThrow());
    }

    @Test
    void negativeReportIsACompletedAttempt() throws IOException {
        stub("/internal/artifacts/", 204, "");
        stub("/internal/reports/", 200, report());

        var attempt = submit();

        assertEquals(Submission.Status.FAILED, attempt.status());
        assertFalse(attempt.report().passed());
        assertEquals(List.of(Submission.Status.RECEIVED, Submission.Status.STORED), checkpoints);
        assertEquals(attempt, repository.find(attempt.id()).orElseThrow());
    }

    private Submission submit() throws IOException {
        return service.submit("ДЗ-3", "Анна", "Main.java", new byte[]{1, 2, 3});
    }

    private void stub(String prefix, int code, String body) {
        server.createContext(prefix, exchange -> {
            try (exchange) {
                UUID id = UUID.fromString(exchange.getRequestURI().getPath().substring(prefix.length()));
                checkpoints.add(repository.find(id).orElseThrow().status());
                exchange.getRequestBody().readAllBytes();
                respond(exchange, code, body);
            }
        });
    }

    private static void respond(HttpExchange exchange, int code, String body) throws IOException {
        if (body.isEmpty()) {
            exchange.sendResponseHeaders(code, -1);
            return;
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String report() {
        return """
                {"passed":false,"checks":[{"code":"java_syntax","passed":false,"message":"Ошибка синтаксиса"}]}
                """;
    }
}
