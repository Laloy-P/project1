package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * Holds every file derived from an uploaded document on the local disk, one directory per document.
 * Never PostgreSQL (ADR 0001). Deletion after download and expiry come in issue #9.
 */
@Component
public class TemporaryDocumentStore {

    private static final String ORIGINAL = "original.pdf";

    private final Path root;

    public TemporaryDocumentStore(StorageProperties properties) {
        this.root = properties.directory();
    }

    public UUID create(byte[] original) {
        UUID id = UUID.randomUUID();
        Path dir = directoryOf(id);
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(ORIGINAL), original);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return id;
    }

    public void savePageRender(UUID id, int pageNumber, byte[] png) {
        try {
            Files.write(pageRenderPath(id, pageNumber), png);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Optional<byte[]> pageRender(UUID id, int pageNumber) {
        Path path = pageRenderPath(id, pageNumber);
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path pageRenderPath(UUID id, int pageNumber) {
        return directoryOf(id).resolve("page-" + pageNumber + ".png");
    }

    private Path directoryOf(UUID id) {
        return root.resolve(id.toString());
    }
}
