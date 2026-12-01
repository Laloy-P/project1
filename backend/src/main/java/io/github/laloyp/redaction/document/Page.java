package io.github.laloyp.redaction.document;

/** One page of an uploaded document: its number (from 1) and its size in PDF points. */
public record Page(int number, float width, float height) {
}
