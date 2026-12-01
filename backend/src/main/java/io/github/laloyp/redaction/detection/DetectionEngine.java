package io.github.laloyp.redaction.detection;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Finds Detections in the text of one page. Knows nothing about PDFs, HTTP or storage.
 */
public class DetectionEngine {

    /** A match must not be followed by a letter or digit; the start is checked by {@link #isTokenStart}. */
    private static final String NOT_BEFORE_TOKEN = "(?![\\p{L}\\p{N}])";

    /** Country codes that issue IBANs, from the SWIFT IBAN Registry. */
    private static final Set<String> IBAN_COUNTRIES = Set.of(
            "AD", "AE", "AL", "AT", "AZ", "BA", "BE", "BG", "BH", "BI", "BR", "BY", "CH", "CR", "CY", "CZ", "DE", "DJ",
            "DK", "DO", "EE", "EG", "ES", "FI", "FK", "FO", "FR", "GB", "GE", "GI", "GL", "GR", "GT", "HN", "HR", "HU",
            "IE", "IL", "IQ", "IS", "IT", "JO", "KW", "KZ", "LB", "LC", "LI", "LT", "LU", "LV", "LY", "MC", "MD", "ME",
            "MK", "MN", "MR", "MT", "MU", "NI", "NL", "NO", "OM", "PK", "PL", "PS", "PT", "QA", "RO", "RS", "RU", "SA",
            "SC", "SD", "SE", "SI", "SK", "SM", "SO", "ST", "SV", "TL", "TN", "TR", "UA", "VA", "VG", "XK", "YE");

    /** An IBAN-issuing country code, then the two check digits. */
    private static final String IBAN_START = "(?:" + String.join("|", new TreeSet<>(IBAN_COUNTRIES)) + ")\\d{2}";

    /**
     * IBAN-issuing country code, check digits, then the BBAN either in one block or in groups of four separated by a
     * space; 15 to 34 characters without the spaces. One grouped shape per length, so that an IBAN followed by another
     * short group is still found when the longer run fails mod-97. Failing mod-97 gives a Pattern-Only Detection
     * (ADR 0003).
     */
    private static final Recogniser IBAN = Recogniser.validatedElsePatternOnly(PersonalDataType.IBAN,
            Stream.concat(
                    Stream.of(Pattern.compile(IBAN_START + "[A-Z0-9]{11,30}" + NOT_BEFORE_TOKEN)),
                    IntStream.rangeClosed(15, 34).mapToObj(length -> Pattern.compile(
                            IBAN_START + "(?: [A-Z0-9]{4}){" + (length - 4) / 4 + "}"
                                    + ((length - 4) % 4 == 0 ? "" : " [A-Z0-9]{" + (length - 4) % 4 + "}")
                                    + NOT_BEFORE_TOKEN)))
                    .toList(),
            DetectionEngine::passesMod97,
            value -> PartiallyMaskedValue.keeping(value, 4, 4));

    /** Sex, year, month, department (may be 2A or 2B), commune, order number, key; a space may follow any character. */
    private static final Recogniser NIR = Recogniser.validated(PersonalDataType.NIR,
            List.of(Pattern.compile("[12](?: ?\\d){4} ?(?:\\d ?\\d|2 ?[AB])(?: ?\\d){8}" + NOT_BEFORE_TOKEN)),
            DetectionEngine::hasNirKey,
            value -> PartiallyMaskedValue.keeping(value, 1, 0));

    /**
     * 13 to 19 digits, a space or dash allowed between any two. One shape per length, so that a card followed by
     * another group of digits is still found when the longer run fails its check.
     */
    private static final Recogniser CARD = Recogniser.validated(PersonalDataType.CARD,
            IntStream.rangeClosed(13, 19)
                    .mapToObj(digits -> Pattern.compile("\\d(?:[ -]?\\d){" + (digits - 1) + "}" + NOT_BEFORE_TOKEN))
                    .toList(),
            card -> matchesACardScheme(card) && passesLuhn(card),
            value -> PartiallyMaskedValue.keeping(value, 0, 4));

    /** 14 digits, a space allowed between any two. */
    private static final Recogniser SIRET = Recogniser.validated(PersonalDataType.SIRET,
            List.of(Pattern.compile("\\d(?: ?\\d){13}" + NOT_BEFORE_TOKEN)),
            DetectionEngine::passesLuhn,
            value -> PartiallyMaskedValue.keeping(value, 3, 2));

    /**
     * A practical email address: a local part starting with a letter or digit, then a domain of dot-separated labels
     * ending in a top-level domain of at least two letters. ASCII only.
     */
    private static final Recogniser EMAIL = Recogniser.patternOnly(PersonalDataType.EMAIL,
            List.of(Pattern.compile("[A-Za-z0-9][A-Za-z0-9._%+-]*@(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}"
                    + NOT_BEFORE_TOKEN)),
            DetectionEngine::maskEmail);

    /**
     * A French phone number: 0 or +33, a digit from 1 to 9, then four pairs of digits. The groups are separated by
     * nothing, spaces, dots or dashes, the same separator throughout.
     */
    private static final Recogniser PHONE = Recogniser.patternOnly(PersonalDataType.PHONE,
            List.of(Pattern.compile("0[1-9]([ .-]?)\\d{2}(?:\\1\\d{2}){3}" + NOT_BEFORE_TOKEN),
                    Pattern.compile("\\+33([ .-]?)[1-9](?:\\1\\d{2}){4}" + NOT_BEFORE_TOKEN)),
            value -> PartiallyMaskedValue.keeping(value, 0, 2));

    /** In priority order, which breaks ties between overlapping candidates of the same length. */
    private static final List<Recogniser> RECOGNISERS = List.of(NIR, IBAN, SIRET, CARD, EMAIL, PHONE);

    /** Overlap resolution, best first: Validated beats Pattern-Only, then longer wins, then {@link #RECOGNISERS} order. */
    private static final Comparator<Detection> BEST_FIRST = Comparator
            .comparing(Detection::validated).reversed()
            .thenComparing(Comparator.comparingInt((Detection detection) -> detection.end() - detection.start())
                    .reversed())
            .thenComparingInt(DetectionEngine::priority)
            .thenComparingInt(Detection::start);

    public List<Detection> detect(String text) {
        List<Detection> kept = new ArrayList<>();
        for (Detection candidate : candidates(text).stream().sorted(BEST_FIRST).toList()) {
            if (kept.stream().noneMatch(detection -> overlap(detection, candidate))) {
                kept.add(candidate);
            }
        }
        kept.sort(Comparator.comparingInt(Detection::start));
        return kept;
    }

    private static List<Detection> candidates(String text) {
        List<Detection> detections = new ArrayList<>();
        for (Recogniser recogniser : RECOGNISERS) {
            for (Pattern shape : recogniser.shapes()) {
                Matcher matcher = shape.matcher(text).useTransparentBounds(true).useAnchoringBounds(false);
                for (int start = 0; start < text.length(); start++) {
                    if (!isTokenStart(text, start)) {
                        continue;
                    }
                    matcher.region(start, text.length());
                    if (!matcher.lookingAt()) {
                        continue;
                    }
                    String value = matcher.group();
                    boolean validated = recogniser.check().map(check -> check.test(compact(value))).orElse(false);
                    if (recogniser.check().isPresent() && !validated && !recogniser.keepsFailedCheck()) {
                        continue;
                    }
                    detections.add(new Detection(recogniser.type(), start, matcher.end(), value, validated,
                            recogniser.mask().apply(value)));
                }
            }
        }
        return detections;
    }

    private static boolean overlap(Detection a, Detection b) {
        return a.start() < b.end() && b.start() < a.end();
    }

    private static int priority(Detection detection) {
        for (int i = 0; i < RECOGNISERS.size(); i++) {
            if (RECOGNISERS.get(i).type() == detection.type()) {
                return i;
            }
        }
        throw new IllegalStateException("No recogniser for " + detection.type());
    }

    /** A match must not be preceded by a letter or digit. */
    private static boolean isTokenStart(String text, int index) {
        return index == 0 || !Character.isLetterOrDigit(text.charAt(index - 1));
    }

    private static String compact(String value) {
        StringBuilder compact = new StringBuilder(value.length());
        value.chars().filter(Character::isLetterOrDigit).forEach(c -> compact.append((char) c));
        return compact.toString();
    }

    /** The first character of the local part and the whole domain stay visible. */
    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        return PartiallyMaskedValue.keeping(email.substring(0, at), 1, 0) + email.substring(at);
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

    /** The last two digits equal 97 minus the first 13 mod 97, with Corsica's 2A read as 19 and 2B as 18. */
    private static boolean hasNirKey(String nir) {
        String first13 = nir.substring(0, 13).replace("2A", "19").replace("2B", "18");
        long key = 97 - Long.parseLong(first13) % 97;
        return key == Long.parseLong(nir.substring(13));
    }

    /** Visa: 4, length 13, 16 or 19. Mastercard: 51–55 or 2221–2720, length 16. Amex: 34 or 37, length 15. */
    private static boolean matchesACardScheme(String card) {
        int length = card.length();
        int two = Integer.parseInt(card.substring(0, 2));
        int four = Integer.parseInt(card.substring(0, 4));
        boolean visa = card.charAt(0) == '4' && (length == 13 || length == 16 || length == 19);
        boolean mastercard = ((two >= 51 && two <= 55) || (four >= 2221 && four <= 2720)) && length == 16;
        boolean amex = (two == 34 || two == 37) && length == 15;
        return visa || mastercard || amex;
    }

    /** From the rightmost digit, double every second digit (minus 9 if above 9); the sum must end in 0. */
    private static boolean passesLuhn(String digits) {
        int sum = 0;
        for (int i = 0; i < digits.length(); i++) {
            int digit = digits.charAt(digits.length() - 1 - i) - '0';
            if (i % 2 == 1) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
        }
        return sum % 10 == 0;
    }
}
