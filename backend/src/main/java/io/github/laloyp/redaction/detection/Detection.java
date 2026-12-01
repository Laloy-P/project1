package io.github.laloyp.redaction.detection;

/**
 * One occurrence of a Personal Data Type in a page's text.
 *
 * @param start                offset of the first character in the page text
 * @param end                  offset just after the last character
 * @param value                the raw value; must never leave the temporary store (ADR 0001)
 * @param partiallyMaskedValue the only form of the value allowed to leave the temporary store
 */
public record Detection(PersonalDataType type, int start, int end, String value, boolean validated,
                        String partiallyMaskedValue) {
}
