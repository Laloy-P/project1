package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    public DocumentController(PdfDocuments documents, TemporaryDocumentStore store) {
        this.documents = documents;
        this.store = store;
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
