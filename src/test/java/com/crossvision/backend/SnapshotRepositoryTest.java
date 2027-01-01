package com.crossvision.backend;

import java.io.IOException;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.*;

class SnapshotRepositoryTest {
    @TempDir Path root;

    private void save(String name, String json) throws IOException {
        new SnapshotRepository(root.resolve("data").toString())
                .save(name, json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void createsMissingDirectory() throws IOException {
        save("metrics", "{}");
        assertThat(root.resolve("data/metrics.json")).hasContent("{}");
    }

    @Test void latestSnapshotReplacesPreviousOne() throws IOException {
        save("metrics", "[1]");
        save("metrics", "[2]");
        assertThat(root.resolve("data/metrics.json")).hasContent("[2]");
    }

    @Test void otherSnapshotsArePreserved() throws IOException {
        save("metrics", "[1]");
        save("zones", "[]");
        assertThat(root.resolve("data/metrics.json")).hasContent("[1]");
    }

    @Test void removesTemporaryFiles() throws IOException {
        save("zones", "[]");
        try (var files = Files.list(root.resolve("data"))) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("zones.json");
        }
    }

    @Test void reportsInvalidStorageDirectory() throws IOException {
        Files.createFile(root.resolve("data"));
        assertThatIOException().isThrownBy(() -> save("metrics", "{}"));
    }
}
