package studying.vyshbuild.store;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import studying.vyshbuild.contract.AtomicFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@Repository
class ArtifactRepository {
    private final Path directory;

    ArtifactRepository(@Value("${vyshbuild.data}") Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
    }

    synchronized boolean save(UUID id, byte[] bytes) throws IOException {
        var existing = find(id);
        if (existing.isPresent()) {
            return Arrays.equals(existing.get(), bytes);
        }
        AtomicFiles.write(path(id), bytes);
        return true;
    }

    Optional<byte[]> find(UUID id) throws IOException {
        try {
            return Optional.of(Files.readAllBytes(path(id)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }

    private Path path(UUID id) {
        return directory.resolve(id + ".artifact");
    }
}
