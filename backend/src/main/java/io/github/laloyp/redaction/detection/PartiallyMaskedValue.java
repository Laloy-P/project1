package io.github.laloyp.redaction.detection;

/** Builds Partially Masked Values: masked characters become {@code •}, separators are kept. */
final class PartiallyMaskedValue {

    private static final char MASK = '•';

    private PartiallyMaskedValue() {
    }

    /** Keeps the first {@code first} and last {@code last} letters or digits visible. */
    static String keeping(String value, int first, int last) {
        long significant = value.chars().filter(Character::isLetterOrDigit).count();
        StringBuilder masked = new StringBuilder(value.length());
        int seen = 0;
        for (char c : value.toCharArray()) {
            if (!Character.isLetterOrDigit(c)) {
                masked.append(c);
                continue;
            }
            seen++;
            boolean visible = seen <= first || seen > significant - last;
            masked.append(visible ? c : MASK);
        }
        return masked.toString();
    }
}
