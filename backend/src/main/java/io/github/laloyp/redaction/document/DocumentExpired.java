package io.github.laloyp.redaction.document;

/** Thrown on any call about a document whose temporary files were deleted, after download or expiry (ADR 0001). */
public class DocumentExpired extends RuntimeException {

    DocumentExpired() {
        super("DOCUMENT_EXPIRED");
    }
}
