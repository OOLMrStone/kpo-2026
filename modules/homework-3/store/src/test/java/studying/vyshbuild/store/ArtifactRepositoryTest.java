package studying.vyshbuild.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArtifactRepositoryTest {
    @TempDir
    Path directory;

    @Test
    void repeatedPutPreservesOriginalBytesAndSurvivesReopening() throws IOException {
        var repository = new ArtifactRepository(directory);
        var id = UUID.randomUUID();
        byte[] content = {1, 2, 3};
        assertTrue(repository.find(id).isEmpty());
        assertTrue(repository.save(id, content));
        assertTrue(repository.save(id, content));
        assertFalse(repository.save(id, new byte[]{4}));
        assertArrayEquals(content, new ArtifactRepository(directory).find(id).orElseThrow());
    }
}
