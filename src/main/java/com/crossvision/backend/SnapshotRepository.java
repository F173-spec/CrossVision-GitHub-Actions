package com.crossvision.backend;

import java.io.IOException;
import java.nio.file.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

/** Durable copies of successful AI responses. No database was configured in this project. */
@Repository
public class SnapshotRepository {
    private final Path directory;

    public SnapshotRepository(@Value("${crossvision.data-dir:data}") String directory) {
        this.directory = Path.of(directory);
    }

    public synchronized void save(String name, byte[] data) throws IOException {
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, name, ".tmp");
        try {
            Files.write(temporary, data);
            try {
                Files.move(temporary, directory.resolve(name + ".json"),
                           StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, directory.resolve(name + ".json"), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
