package io.github.laloyp.redaction.detection;

import static org.assertj.core.api.Assertions.assertThat;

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
    @CsvSource(delimiter = '|', textBlock = """
            wrong mod-97 check digits     | IBAN FR7730001007941234567890185 fin
            too short, passes mod-97      | IBAN FR221234567890 fin
            too long, passes mod-97       | IBAN FR741234567890123456789012345678901 fin
            preceded by a letter          | refABFR7630001007941234567890185 fin
            followed by a letter          | FR7630001007941234567890185abc fin
            preceded by a digit           | 9FR7630001007941234567890185 fin
            """)
    void reportsNothingFor(String reason, String text) {
        assertThat(engine.detect(text)).isEmpty();
    }
}
