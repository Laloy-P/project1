package io.github.laloyp.redaction.detection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Seam 2: a page of text in, Detections out. All values are synthetic.
 */
class DetectionEngineTest {

    private final DetectionEngine engine = new DetectionEngine();

    @Test
    void findsAValidIban() {
        String text = "IBAN : FR7630001007941234567890185 pour le salaire";

        List<Detection> detections = engine.detect(text);

        assertThat(detections).singleElement().satisfies(detection -> {
            assertThat(detection.type()).isEqualTo(PersonalDataType.IBAN);
            assertThat(detection.start()).isEqualTo(7);
            assertThat(detection.end()).isEqualTo(34);
            assertThat(detection.value()).isEqualTo("FR7630001007941234567890185");
            assertThat(detection.validated()).isTrue();
            assertThat(detection.partiallyMaskedValue()).isEqualTo("FR76•••••••••••••••••••0185");
        });
    }

    @Test
    void findsAnIbanPrintedInGroupsOfFour() {
        String text = "RIB FR76 3000 1007 9412 3456 7890 185 fin";

        List<Detection> detections = engine.detect(text);

        assertThat(detections).singleElement().satisfies(detection -> {
            assertThat(detection.type()).isEqualTo(PersonalDataType.IBAN);
            assertThat(detection.start()).isEqualTo(4);
            assertThat(detection.end()).isEqualTo(37);
            assertThat(detection.value()).isEqualTo("FR76 3000 1007 9412 3456 7890 185");
            assertThat(detection.validated()).isTrue();
            assertThat(detection.partiallyMaskedValue()).isEqualTo("FR76 •••• •••• •••• •••• •••0 185");
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            # reason                  | text                                  | type  | start | end | Partially Masked Value
            NIR                       | NIR 185057800608491 fin               | NIR   | 4     | 19  | 1••••••••••••••
            NIR spaced                | n° 1 85 05 78 006 084 91.             | NIR   | 3     | 24  | 1 •• •• •• ••• ••• ••
            NIR born in Corse-du-Sud  | NIR 1 85 05 2A 006 084 35 fin         | NIR   | 4     | 25  | 1 •• •• •• ••• ••• ••
            NIR born in Haute-Corse   | (290112B12345655)                     | NIR   | 1     | 16  | 2••••••••••••••
            Visa, 16 digits           | CB 4111111111111111 fin               | CARD  | 3     | 19  | ••••••••••••1111
            Visa, 13 digits           | CB 4222222222222 fin                  | CARD  | 3     | 16  | •••••••••2222
            Visa, 19 digits           | CB 4123456789012345677 fin            | CARD  | 3     | 22  | •••••••••••••••5677
            Mastercard 51             | CB 5100000000000008 fin               | CARD  | 3     | 19  | ••••••••••••0008
            Mastercard 55             | CB 5555555555554444 fin               | CARD  | 3     | 19  | ••••••••••••4444
            Mastercard 2221           | CB 2221000000000009 fin               | CARD  | 3     | 19  | ••••••••••••0009
            Mastercard 2720           | CB 2720000000000005 fin               | CARD  | 3     | 19  | ••••••••••••0005
            Amex 34                   | CB 340000000000009 fin                | CARD  | 3     | 18  | •••••••••••0009
            Amex 37                   | CB 378282246310005 fin                | CARD  | 3     | 18  | •••••••••••0005
            card in groups of four    | CB 4111 1111 1111 1111 fin            | CARD  | 3     | 22  | •••• •••• •••• 1111
            card with dashes          | CB 5555-5555-5555-4444.               | CARD  | 3     | 22  | ••••-••••-••••-4444
            Amex grouped 4-6-5        | CB 3782 822463 10005 fin              | CARD  | 3     | 20  | •••• •••••• •0005
            card then other digits    | CB 4111 1111 1111 1111 22 fin         | CARD  | 3     | 22  | •••• •••• •••• 1111
            SIRET                     | SIRET 73200004200018 fin              | SIRET | 6     | 20  | 732•••••••••18
            SIRET spaced              | SIRET : 123 456 789 00015.            | SIRET | 8     | 25  | 123 ••• ••• •••15
            IBAN Germany grouped      | Virement DE89 3704 0044 0532 0130 00 fin | IBAN | 9  | 36  | DE89 •••• •••• •••• ••30 00
            IBAN Belgium              | IBAN BE68539007547034 fin             | IBAN  | 5     | 21  | BE68••••••••7034
            """)
    void findsOneValidatedDetection(String reason, String text, PersonalDataType type, int start, int end,
                                    String partiallyMaskedValue) {
        List<Detection> detections = engine.detect(text);

        assertThat(detections).singleElement().satisfies(detection -> {
            assertThat(detection.type()).isEqualTo(type);
            assertThat(detection.start()).isEqualTo(start);
            assertThat(detection.end()).isEqualTo(end);
            assertThat(detection.value()).isEqualTo(text.substring(start, end));
            assertThat(detection.validated()).isTrue();
            assertThat(detection.partiallyMaskedValue()).isEqualTo(partiallyMaskedValue);
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            # reason                  | text                                  | type  | start | end | Partially Masked Value
            phone with spaces         | Tél. 06 12 34 56 78 fin               | PHONE | 5     | 19  | •• •• •• •• 78
            phone with dots           | Tél. 06.12.34.56.78 fin               | PHONE | 5     | 19  | ••.••.••.••.78
            phone without separators  | Tél:0612345678.                       | PHONE | 4     | 14  | ••••••••78
            phone with dashes         | Tél. 01-23-45-67-89 fin               | PHONE | 5     | 19  | ••-••-••-••-89
            phone +33 with spaces     | (+33 6 12 34 56 78)                   | PHONE | 1     | 18  | +•• • •• •• •• 78
            phone +33 no separators   | Tél +33612345678 fin                  | PHONE | 4     | 16  | +•••••••••78
            phone +33 with dots       | +33.1.23.45.67.89                     | PHONE | 0     | 17  | +••.•.••.••.••.89
            phone +33 with dashes     | Tél. +33-6-12-34-56-78.               | PHONE | 5     | 22  | +••-•-••-••-••-78
            email                     | Écrire à jean@exemple.fr demain       | EMAIL | 9     | 24  | j•••@exemple.fr
            email dotted local part   | Contact : jean.dupont@exemple.fr.     | EMAIL | 10    | 32  | j•••.••••••@exemple.fr
            email with plus tag       | <jean+rh@exemple.fr>                  | EMAIL | 1     | 19  | j•••+••@exemple.fr
            email with subdomain      | mailto:contact@mail.exemple.fr fin    | EMAIL | 7     | 30  | c••••••@mail.exemple.fr
            email with hyphen domain  | (j_dupont@mon-exemple.fr)             | EMAIL | 1     | 24  | j_••••••@mon-exemple.fr
            email mixed case, digits  | Mail Jean.Dupont42@Exemple.FR, merci  | EMAIL | 5     | 29  | J•••.••••••••@Exemple.FR
            IBAN failing mod-97       | IBAN FR7730001007941234567890185 fin  | IBAN  | 5     | 32  | FR77•••••••••••••••••••0185
            reference, IBAN country   | Facture FR2024000123456 fin           | IBAN  | 8     | 23  | FR20•••••••3456
            """)
    void findsOnePatternOnlyDetection(String reason, String text, PersonalDataType type, int start, int end,
                                      String partiallyMaskedValue) {
        List<Detection> detections = engine.detect(text);

        assertThat(detections).singleElement().satisfies(detection -> {
            assertThat(detection.type()).isEqualTo(type);
            assertThat(detection.start()).isEqualTo(start);
            assertThat(detection.end()).isEqualTo(end);
            assertThat(detection.value()).isEqualTo(text.substring(start, end));
            assertThat(detection.validated()).isFalse();
            assertThat(detection.partiallyMaskedValue()).isEqualTo(partiallyMaskedValue);
        });
    }

    /**
     * Each text holds overlapping candidates (Validated ones passing their check); only the expected one is kept. In
     * the rule 1 rows, the Pattern-Only candidate is the longer one; a failing IBAN is Pattern-Only (ADR 0003).
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # reason                              | text                                   | type  | start | end | Partially Masked Value
            Validated wins: card over longer phone| Tél. +33 6 12 34 56 41 11111111119 fin | CARD  | 20    | 34  | •• •••••••1119
            Validated wins: card over longer email| Écrire à 4111111111111111@exemple.fr   | CARD  | 9     | 25  | ••••••••••••1111
            Validated wins: NIR over longer email | Écrire à 185057800608491@exemple.fr    | NIR   | 9     | 24  | 1••••••••••••••
            Validated wins: IBAN over longer failing IBAN | RIB BE68 5390 0754 7034 2024 fin | IBAN | 4 | 23 | BE68 •••• •••• 7034
            Validated wins: card over failing IBAN  | Réf FR12 4111 1111 1111 1111 fin  | CARD  | 9     | 28  | •••• •••• •••• 1111
            Validated wins: SIRET over failing IBAN | Réf FR12 7320 0004 2000 18 fin    | SIRET | 9     | 26  | 732• •••• •••• 18
            Validated wins: NIR over failing IBAN   | Réf FR12 1850 5780 0608 491 fin   | NIR   | 9     | 27  | 1••• •••• •••• •••
            longer wins: card over SIRET          | CB 42 123 456 789 00015 fin       | CARD  | 3     | 23  | •• ••• ••• ••• •0015
            longer wins: SIRET over card          | SIRET 0 4222222222222 fin         | SIRET | 6     | 21  | 0 42•••••••••22
            same length: SIRET beats card         | N° 90006 422222222 22 22 fin      | SIRET | 3     | 18  | 900•• •••••••22
            same length: NIR beats SIRET          | NIR 1850578 00608491 000 014 fin  | NIR   | 4     | 20  | 1•••••• ••••••••
            """)
    void keepsOneOfOverlappingCandidates(String reason, String text, PersonalDataType type, int start, int end,
                                         String partiallyMaskedValue) {
        findsOneValidatedDetection(reason, text, type, start, end, partiallyMaskedValue);
    }

    @Test
    void findsSeveralDetectionsInTextOrder() {
        String text = "Carte 4111111111111111, NIR 1 85 05 78 006 084 91, SIRET 73200004200018.";

        List<Detection> detections = engine.detect(text);

        assertThat(detections)
                .extracting(Detection::type, Detection::start, Detection::end)
                .containsExactly(
                        tuple(PersonalDataType.CARD, 6, 22),
                        tuple(PersonalDataType.NIR, 28, 49),
                        tuple(PersonalDataType.SIRET, 57, 71));
    }

    @Test
    void keepsTheFailingIbanBeforeTheValidatedCardItRunsInto() {
        String text = "BE69 5390 0754 7034 4111 1111 1111 1111 fin";

        List<Detection> detections = engine.detect(text);

        assertThat(detections)
                .extracting(Detection::type, Detection::start, Detection::end, Detection::validated)
                .containsExactly(
                        tuple(PersonalDataType.IBAN, 0, 19, false),
                        tuple(PersonalDataType.CARD, 20, 39, true));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            too short, passes mod-97      | IBAN FR221234567890 fin
            too long, passes mod-97       | IBAN FR741234567890123456789012345678901 fin
            too short, fails mod-97       | IBAN FR121234567890 fin
            too short grouped, fails mod-97 | IBAN FR12 3456 7890 12 fin
            too long, fails mod-97        | IBAN FR121234567890123456789012345678901 fin
            IBAN in lowercase             | iban fr7730001007941234567890185 fin
            invoice number, no IBAN country | Facture FA2024000123456 fin
            ticket number, no IBAN country  | Ticket IN20240001234567 fin
            product code, no IBAN country   | Article AB12CDEFGHIJKLM fin
            grouped text, no IBAN country   | Code AB12 TEST CODE DEMO fin
            preceded by a letter          | refABFR7630001007941234567890185 fin
            followed by a letter          | FR7630001007941234567890185abc fin
            preceded by a digit           | 9FR7630001007941234567890185 fin
            NIR with a wrong key          | NIR 185057800608492 fin
            NIR starting with 3           | NIR 385057800608488 fin
            NIR in department 2C          | NIR 1 85 05 2C 006 084 35 fin
            NIR one digit short           | NIR 18505780060849 fin
            NIR one digit too many        | NIR 1850578006084910 fin
            NIR preceded by a letter      | NIR X185057800608491 fin
            NIR followed by a digit       | NIR 1 85 05 78 006 084 917 fin
            NIR with two spaces in a row  | NIR 1 85 05 78  006 084 91 fin
            card failing Luhn             | CB 4111111111111112 fin
            card with prefix 6011         | CB 6011000000000004 fin
            card with prefix 56           | CB 5600000000000003 fin
            card with prefix 2220         | CB 2220000000000000 fin
            card with prefix 2721         | CB 2721000000000004 fin
            Visa with 15 digits           | CB 411111111111116 fin
            Amex with 16 digits           | CB 3400000000000000 fin
            Mastercard with 15 digits     | CB 500000000000005 fin
            card preceded by a letter     | CB n4111111111111111 fin
            card followed by a letter     | CB 4111111111111111x fin
            card with two dashes in a row | CB 4111--1111-1111-1111 fin
            SIRET failing Luhn            | SIRET 73200004200019 fin
            SIRET with 13 digits          | SIRET 1234567890003 fin
            SIRET with 15 digits          | SIRET 123456789000102 fin
            SIRET with dashes             | SIRET 123-456-789-00015 fin
            SIRET preceded by a letter    | SIRET A73200004200018 fin
            SIRET followed by a digit     | SIRET 123 456 789 000150 fin
            phone starting with 00        | Tél. 00 12 34 56 78 fin
            phone with 9 digits           | Tél. 06 12 34 56 7 fin
            phone with 11 digits          | Tél. 06 12 34 56 789 fin
            phone with mixed separators   | Tél. 06 12.34.56.78 fin
            phone with two spaces in a row| Tél. 06  12 34 56 78 fin
            phone grouped 3 by 3          | Tél. 061 234 567 8 fin
            phone +33 then 0              | Tél +330612345678 fin
            phone +32                     | Tél +32 6 12 34 56 78 fin
            phone preceded by a letter    | Tél.x0612345678 fin
            phone followed by a letter    | Tél. 0612345678h fin
            phone +33 preceded by a letter| Tél a+33612345678 fin
            email without a domain dot    | Mail jean@exemple fin
            email with a 1-letter TLD     | Mail jean@exemple.f fin
            email without a local part    | Mail @exemple.fr fin
            email with an empty label     | Mail jean@.fr fin
            email with two @              | Mail jean@@exemple.fr fin
            email preceded by a letter    | Mail éjean@exemple.fr fin
            email followed by a digit     | Mail jean@exemple.fr2 fin
            email followed by a letter    | Mail jean@exemple.fré fin
            """)
    void reportsNothingFor(String reason, String text) {
        assertThat(engine.detect(text)).isEmpty();
    }
}
