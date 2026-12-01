package io.github.laloyp.redaction.detection;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Finds one Personal Data Type: the shapes it may take, the check a match must pass to be Validated, and how its
 * Partially Masked Value is built.
 *
 * @param shapes patterns tried at every token start; each must match a whole token on its own
 * @param check            run on the value with its separators removed; a match passing it is Validated. Absent for
 *                         a Pattern-Only type, whose every match is a Pattern-Only Detection
 * @param keepsFailedCheck whether a match failing the check is still kept, as a Pattern-Only Detection (ADR 0003),
 *                         rather than dropped
 * @param mask             builds the Partially Masked Value from the raw value
 */
record Recogniser(PersonalDataType type, List<Pattern> shapes, Optional<Predicate<String>> check,
                  boolean keepsFailedCheck, UnaryOperator<String> mask) {

    /** A match failing the check is dropped. */
    static Recogniser validated(PersonalDataType type, List<Pattern> shapes, Predicate<String> check,
                                UnaryOperator<String> mask) {
        return new Recogniser(type, shapes, Optional.of(check), false, mask);
    }

    /** A match passing the check is Validated; one failing it is still kept, as Pattern-Only. */
    static Recogniser validatedElsePatternOnly(PersonalDataType type, List<Pattern> shapes, Predicate<String> check,
                                               UnaryOperator<String> mask) {
        return new Recogniser(type, shapes, Optional.of(check), true, mask);
    }

    static Recogniser patternOnly(PersonalDataType type, List<Pattern> shapes, UnaryOperator<String> mask) {
        return new Recogniser(type, shapes, Optional.empty(), false, mask);
    }
}
