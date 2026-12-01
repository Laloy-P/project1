package io.github.laloyp.redaction.detection;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Finds one Personal Data Type: the shapes it may take, the check a match must pass to be Validated, and how its
 * Partially Masked Value is built.
 *
 * @param shapes patterns tried at every token start; each must match a whole token on its own
 * @param check  run on the value with its separators removed
 * @param mask   builds the Partially Masked Value from the raw value
 */
record Recogniser(PersonalDataType type, List<Pattern> shapes, Predicate<String> check, UnaryOperator<String> mask) {
}
