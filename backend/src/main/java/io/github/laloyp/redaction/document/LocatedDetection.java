package io.github.laloyp.redaction.document;

import java.util.UUID;

import io.github.laloyp.redaction.detection.Detection;

/** A Detection placed in a document: its id, page and box. */
public record LocatedDetection(UUID id, int pageNumber, Box box, Detection detection) {
}
