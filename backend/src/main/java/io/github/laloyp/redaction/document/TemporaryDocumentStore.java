package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/**
 * Holds every file derived from an uploaded document on the local disk, one directory per document,
 * and the document's analysis (pages and Detections, raw values included) in memory.
 * Never PostgreSQL (ADR 0001). Everything held for a document is deleted once its Redacted Document is
 * downloaded, or after the inactivity timeout by a scheduled sweep; afterwards calls get DOCUMENT_EXPIRED.
 */
@Component
public class TemporaryDocumentStore {

    private static final String ORIGINAL = "original.pdf";
    private static final String REDACTED = "redacted.pdf";

    private final Path root;
    private final Duration inactivityTimeout;
    private final Clock clock;
    private final Map<UUID, Instant> lastActivity = new ConcurrentHashMap<>();
    private final Map<UUID, PdfDocuments.UploadedDocument> analyses = new ConcurrentHashMap<>();
    private final Set<UUID> redactionsClaimed = ConcurrentHashMap.newKeySet();
    /** Ids only, no content: tells a deleted document (410) from one never seen (404). */
    private final Set<UUID> deleted = ConcurrentHashMap.newKeySet();

    public TemporaryDocumentStore(StorageProperties properties, Clock clock) {
        this.root = properties.directory();
        this.inactivityTimeout = properties.inactivityTimeout();
        this.clock = clock;
    }

    public UUID create(byte[] original) {
        UUID id = UUID.randomUUID();
        lastActivity.put(id, clock.instant());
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
        recordActivity(id);
        return Optional.ofNullable(analyses.get(id));
    }

    /** Claims the document's one Redaction: true the first time only, even under concurrent calls. */
    public boolean claimRedaction(UUID id) {
        recordActivity(id);
        return redactionsClaimed.add(id);
    }

    public void savePageRender(UUID id, int pageNumber, byte[] png) {
        write(pageRenderPath(id, pageNumber), png);
    }

    public Optional<byte[]> pageRender(UUID id, int pageNumber) {
        recordActivity(id);
        return read(pageRenderPath(id, pageNumber));
    }

    public void saveRedactedPageRender(UUID id, int pageNumber, byte[] png) {
        write(directoryOf(id).resolve("redacted-page-" + pageNumber + ".png"), png);
    }

    public Optional<byte[]> redactedPageRender(UUID id, int pageNumber) {
        recordActivity(id);
        return read(directoryOf(id).resolve("redacted-page-" + pageNumber + ".png"));
    }

    public void saveRedactedDocument(UUID id, byte[] pdf) {
        write(directoryOf(id).resolve(REDACTED), pdf);
    }

    public Optional<byte[]> redactedDocument(UUID id) {
        recordActivity(id);
        return read(directoryOf(id).resolve(REDACTED));
    }

    /**
     * Deletes everything held for the document: its directory (original, renders, Redacted Document)
     * and its in-memory analysis (raw values). Only its id is remembered, so later calls get DOCUMENT_EXPIRED.
     */
    public void delete(UUID id) {
        deleted.add(id);
        lastActivity.remove(id);
        analyses.remove(id);
        redactionsClaimed.remove(id);
        FileSystemUtils.deleteRecursively(directoryOf(id).toFile());
    }

    /** Deletes every document without activity for the inactivity timeout (30 minutes by default). */
    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void expireInactive() {
        Instant oldestAllowed = clock.instant().minus(inactivityTimeout);
        lastActivity.forEach((id, last) -> {
            if (!last.isAfter(oldestAllowed)) {
                delete(id);
            }
        });
    }

    /** Every call about a document counts as activity; a deleted document is refused. */
    private void recordActivity(UUID id) {
        if (deleted.contains(id)) {
            throw new DocumentExpired();
        }
        lastActivity.computeIfPresent(id, (key, last) -> clock.instant());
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
