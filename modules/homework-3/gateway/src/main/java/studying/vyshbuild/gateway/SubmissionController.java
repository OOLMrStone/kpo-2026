package studying.vyshbuild.gateway;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static studying.vyshbuild.gateway.Submission.Status.ANALYSIS_ERROR;
import static studying.vyshbuild.gateway.Submission.Status.STORE_ERROR;

@RestController
class SubmissionController {
    private static final Pattern ASSIGNMENT_ID = Pattern.compile("[\\p{L}0-9_-]{1,48}");
    private final SubmissionService service;

    SubmissionController(SubmissionService service) {
        this.service = service;
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @PostMapping(path = "/api/submissions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<?> submit(@RequestParam String assignmentId, @RequestParam String student,
                             @RequestParam("file") MultipartFile file) throws IOException {
        validateAssignment(assignmentId);
        String studentName = validateText(student, "Имя студента", 120);
        String filename = validateText(file.getOriginalFilename(), "Имя файла", 180);
        var submission = service.submit(assignmentId, studentName, filename, file.getBytes());
        var location = URI.create("/api/submissions/" + submission.id());
        if (submission.status() == STORE_ERROR) {
            return unavailable(submission, location, "Хранилище не подтвердило приём файла. Повторите сдачу позже.");
        }
        if (submission.status() == ANALYSIS_ERROR) {
            return unavailable(submission, location, "Файл сохранён. Анализатор сейчас недоступен.");
        }
        return ResponseEntity.created(location).body(submission);
    }

    private static ResponseEntity<ProblemDetail> unavailable(Submission submission, URI location, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, detail);
        problem.setTitle("Ошибка обработки сдачи");
        problem.setProperty("submission", submission);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).location(location).body(problem);
    }

    @GetMapping("/api/submissions/{id}")
    Submission find(@PathVariable UUID id) throws IOException {
        return service.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Сдача не найдена"));
    }

    @GetMapping("/api/assignments/{assignmentId}/reports")
    List<Submission> reports(@PathVariable String assignmentId) throws IOException {
        validateAssignment(assignmentId);
        return service.byAssignment(assignmentId);
    }

    private static void validateAssignment(String value) {
        if (!ASSIGNMENT_ID.matcher(value).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Код задания должен содержать от 1 до 48 букв, цифр 0-9, дефисов или подчёркиваний");
        }
    }

    private static String validateText(String raw, String label, int limit) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.length() > limit || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + ": недопустимое значение");
        }
        return value;
    }
}
