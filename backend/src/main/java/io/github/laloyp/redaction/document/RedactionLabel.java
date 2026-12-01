package io.github.laloyp.redaction.document;

import io.github.laloyp.redaction.detection.PersonalDataType;

/** The label written in white on the black box that replaces a Redacted Detection. */
final class RedactionLabel {

    private RedactionLabel() {
    }

    /** Exhaustive on purpose: a new Personal Data Type without a label does not compile. */
    static String of(PersonalDataType type) {
        return switch (type) {
            case IBAN -> "[IBAN]";
            case NIR -> "[NIR]";
            case CARD -> "[CARTE]";
            case SIRET -> "[SIRET]";
            case EMAIL -> "[EMAIL]";
            case PHONE ->"[TÉLÉPHONE]";
        };
    }
}
