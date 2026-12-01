package io.github.laloyp.redaction.detection;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds Detections in the text of one page. Knows nothing about PDFs, HTTP or storage.
 */
public class DetectionEngine {

    /** A match must not be glued to a letter or digit on either side. */
    private static final String NOT_AFTER_TOKEN = "(?<![\\p{L}\\p{N}])";
    private static final String NOT_BEFORE_TOKEN = "(?![\\p{L}\\p{N}])";

    /** Country code, check digits, then the BBAN either in one block or in groups of four separated by a space. */
    private static final Pattern IBAN = Pattern.compile(NOT_AFTER_TOKEN
            + "[A-Z]{2}\\d{2}(?:[A-Z0-9]{11,30}|(?: [A-Z0-9]{4}){2,7}(?: [A-Z0-9]{1,4})?)"
            + NOT_BEFORE_TOKEN);

    public List<Detection> detect(String text) {
        List<Detection> detections = new ArrayList<>();
        Matcher matcher = IBAN.matcher(text);
        while (matcher.find()) {
            String value = matcher.group();
            String compact = value.replace(" ", "");
            if (compact.length() >= 15 && compact.length() <= 34 && passesMod97(compact)) {
                detections.add(new Detection(PersonalDataType.IBAN, matcher.start(), matcher.end(), value, true,
                        PartiallyMaskedValue.keeping(value, 4, 4)));
            }
        }
        return detections;
    }

    /** ISO 13616: move the first four characters to the end, letters become 10..35, result mod 97 must be 1. */
    private static boolean passesMod97(String iban) {
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.getNumericValue(c));
        }
        return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }
}
