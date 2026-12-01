package io.github.laloyp.redaction.document;

/** Thrown when the Redaction of a document is asked for a second time: it can run only once. */
public class AlreadyRedacted extends RuntimeException {

    AlreadyRedacted() {
        super("ALREADY_REDACTED");
    }
}
