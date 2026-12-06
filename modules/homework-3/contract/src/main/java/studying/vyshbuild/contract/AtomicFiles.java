package studying.vyshbuild.contract;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AtomicFiles {
    private AtomicFiles() { }

    public static void write(Path destination, byte[] contents) throws IOException {
        Path staging = Files.createTempFile(destination.getParent(), ".staging-", ".tmp");
        try {
            Files.write(staging, contents);
            Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staging);
        }
    }
}
