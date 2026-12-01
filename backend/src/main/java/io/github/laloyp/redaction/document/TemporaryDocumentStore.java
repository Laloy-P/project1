package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Holds every file derived from an uploaded document on the local disk, one directory per document,
 * and the document's analysis (pages and Detections, raw values included) in memory.
 * Never PostgreSQL (ADR 0001). Deletion after download and expiry come in issue #9.
 */
@Component
public class TemporaryDocumentStore {

    private static final String ORIGINAL = "original.pdf";
    private static final String REDACTED = "redacted.pdf";

    private final Path root;
    private final Map<UUID, PdfDocuments.UploadedDocument> analyses = new ConcurrentHashMap<>();
    private final Set<UUID> redactionsClaimed = ConcurrentHashMap.newKeySet();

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

    /** Keeps what the Redaction needs: the pages and the Detections with their boxes. */
    public void saveAnalysis(PdfDocuments.UploadedDocument document) {
        analyses.put(document.id(), document);
    }

    public Optional<PdfDocuments.UploadedDocument> analysis(UUID id) {
        return Optional.ofNullable(analyses.get(id));
    }

    /** Claims the document's one Redaction: true the first time only, even under concurrent calls. */
    public boolean claimRedaction(UUID id) {
        return redactionsClaimed.add(id);
    }

    public void savePageRender(UUID id, int pageNumber, byte[] png) {
        write(pageRenderPath(id, pageNumber), png);
    }

    public Optional<byte[]> pageRender(UUID id, int pageNumber) {
        return read(pageRenderPath(id, pageNumber));
    }

    public void saveRedactedPageRender(UUID id, int pageNumber, byte[] png) {
        write(directoryOf(id).resolve("redacted-page-" + pageNumber + ".png"), png);
    }

    public Optional<byte[]> redactedPageRender(UUID id, int pageNumber) {
        return read(directoryOf(id).resolve("redacted-page-" + pageNumber + ".png"));
    }

    public void saveRedactedDocument(UUID id, byte[] pdf) {
        write(directoryOf(id).resolve(REDACTED), pdf);
    }

    public Optional<byte[]> redactedDocument(UUID id) {
        return read(directoryOf(id).resolve(REDACTED));
    }

    private Path pageRenderPath(UUID id, int pageNumber) {
        return directoryOf(id).resolve("page-" + pageNumber + ".png");
    }

    private Path directoryOf(UUID id) {
        return root.resolve(id.toString());
    }

    private static void write(Path path, byte[] content) {
        try {
            Files.write(path, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Optional<byte[]> read(Path path) {
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(path));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
