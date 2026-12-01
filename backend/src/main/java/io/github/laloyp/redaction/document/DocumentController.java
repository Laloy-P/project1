package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.github.laloyp.redaction.detection.PersonalDataType;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final PdfDocuments documents;
    private final TemporaryDocumentStore store;
    private final Redactions redactions;

    public DocumentController(PdfDocuments documents, TemporaryDocumentStore store, Redactions redactions) {
        this.documents = documents;
        this.store = store;
        this.redactions = redactions;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(@RequestParam("file") MultipartFile file) throws IOException {
        PdfDocuments.UploadedDocument document = documents.upload(file.getOriginalFilename(), file.getBytes());
        DocumentResponse body = DocumentResponse.from(document);
        return ResponseEntity.created(URI.create("/api/documents/" + document.id())).body(body);
    }

    @GetMapping(value = "/{id}/pages/{number}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> page(@PathVariable UUID id, @PathVariable int number) {
        return ResponseEntity.of(store.pageRender(id, number));
    }

    @PostMapping("/{id}/redaction")
    public ResponseEntity<RedactionResponse> redact(@PathVariable UUID id, @RequestBody RedactionRequest request) {
        return store.analysis(id)
                .map(document -> {
                    UUID reportId = redactions.redact(document, request.dismissedIds());
                    return ResponseEntity.ok(RedactionResponse.from(reportId, document));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(value = "/{id}/redacted/pages/{number}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> redactedPage(@PathVariable UUID id, @PathVariable int number) {
        return ResponseEntity.of(store.redactedPageRender(id, number));
    }

    /**
     * Downloads the Redacted Document, then deletes everything held for the document (ADR 0001).
     * The PDF is read fully into memory first, so the response does not depend on the deleted files.
     */
    @GetMapping(value = "/{id}/redacted", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> redactedDocument(@PathVariable UUID id) {
        ResponseEntity<byte[]> response = store.analysis(id)
                .flatMap(document -> store.redactedDocument(id).map(pdf -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                                .filename(redactedFileName(document.originalFileName()), StandardCharsets.UTF_8)
                                .build().toString())
                        .body(pdf)))
                .orElse(ResponseEntity.notFound().build());
        if (response.getStatusCode().is2xxSuccessful()) {
            store.delete(id);
        }
        return response;
    }

    /** {@code contrat.pdf} becomes {@code contrat_caviarde.pdf}. */
    private static String redactedFileName(String originalFileName) {
        String name = originalFileName == null || originalFileName.isBlank() ? "document" : originalFileName;
        if (name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            name = name.substring(0, name.length() - ".pdf".length());
        }
        return name + "_caviarde.pdf";
    }

    public record RedactionRequest(List<UUID> dismissedDetectionIds) {

        Set<UUID> dismissedIds() {
            return dismissedDetectionIds == null ? Set.of() : Set.copyOf(dismissedDetectionIds);
        }
    }

    public record RedactionResponse(UUID reportId, List<PageResponse> pages) {

        static RedactionResponse from(UUID reportId, PdfDocuments.UploadedDocument document) {
            List<PageResponse> pages = document.pages().stream()
                    .map(page -> new PageResponse(page.number(), page.width(), page.height(),
                            "/api/documents/" + document.id() + "/redacted/pages/" + page.number()))
                    .toList();
            return new RedactionResponse(reportId, pages);
        }
    }

    public record DocumentResponse(UUID id, String originalFileName, Instant expiresAt,
                                   List<PageResponse> pages, List<DetectionResponse> detections) {

        static DocumentResponse from(PdfDocuments.UploadedDocument document) {
            List<PageResponse> pages = document.pages().stream()
                    .map(page -> new PageResponse(page.number(), page.width(), page.height(),
                            "/api/documents/" + document.id() + "/pages/" + page.number()))
                    .toList();
            List<DetectionResponse> detections = document.detections().stream()
                    .map(DetectionResponse::from)
                    .toList();
            return new DocumentResponse(document.id(), document.originalFileName(), document.expiresAt(),
                    pages, detections);
        }
    }

    public record PageResponse(int number, float width, float height, String imageUrl) {
    }

    /** Never carries the raw value: only the Partially Masked Value leaves the server (ADR 0001). */
    public record DetectionResponse(UUID id, PersonalDataType type, int pageNumber, Box box,
                                    String partiallyMaskedValue, boolean validated) {

        static DetectionResponse from(LocatedDetection located) {
            return new DetectionResponse(located.id(), located.detection().type(), located.pageNumber(),
                    located.box(), located.detection().partiallyMaskedValue(), located.detection().validated());
        }
    }
}
