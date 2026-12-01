package io.github.laloyp.redaction.document;

/** Thrown by PDF intake when an uploaded file cannot be processed. The web layer turns it into an error response. */
public class UploadRefused extends RuntimeException {

    public enum Reason {
        NOT_A_PDF,
        FILE_TOO_LARGE,
        PASSWORD_PROTECTED,
        UNREADABLE_PDF,
        SCANNED_PAGE
    }

    private final Reason reason;
    private final Integer pageNumber;

    UploadRefused(Reason reason) {
        this(reason, null);
    }

    private UploadRefused(Reason reason, Integer pageNumber) {
        super(pageNumber == null ? reason.name() : reason.name() + " (page " + pageNumber + ")");
        this.reason = reason;
        this.pageNumber = pageNumber;
    }

    static UploadRefused scannedPage(int pageNumber) {
        return new UploadRefused(Reason.SCANNED_PAGE, pageNumber);
    }

    public Reason reason() {
        return reason;
    }

    /** The page that caused the refusal, or null when the refusal is about the whole file. */
    public Integer pageNumber() {
        return pageNumber;
    }
}
