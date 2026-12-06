package studying.vyshbuild.store;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@RestController
@RequestMapping("/internal/artifacts")
class ArtifactController {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private final ArtifactRepository repository;

    ArtifactController(ArtifactRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/health")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void health() { }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable UUID id, InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Файл больше 5 МиБ");
        }
        if (!repository.save(id, bytes)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Артефакт уже сохранён");
        }
    }

    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    byte[] read(@PathVariable UUID id) throws IOException {
        return repository.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
