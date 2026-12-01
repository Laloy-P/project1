package io.github.laloyp.redaction.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.laloyp.redaction.support.Api;
import io.github.laloyp.redaction.support.ApiTest;
import io.github.laloyp.redaction.support.SyntheticPdf;

@ApiTest
class DetectionApiTest {

    /** Synthetic IBAN passing mod-97, belonging to no one. */
    private static final String IBAN = "FR7630001007941234567890185";

    @Autowired
    Api api;

    @Test
    void uploadReturnsTheIbanFoundInTheDocument() {
        byte[] pdf = SyntheticPdf.builder()
                .page("Bulletin de paie", "Aucune donnee ici.")
                .page("Coordonnees bancaires", IBAN)
                .build();

        JsonNode body = api.upload("paie.pdf", pdf).getBody();

        assertThat(body.get("detections")).singleElement().satisfies(detection -> {
            assertThat(detection.get("id").asText()).isNotBlank();
            assertThat(detection.get("type").asText()).isEqualTo("IBAN");
            assertThat(detection.get("pageNumber").asInt()).isEqualTo(2);
            assertThat(detection.get("validated").asBoolean()).isTrue();
            assertThat(detection.get("partiallyMaskedValue").asText()).isEqualTo("FR76•••••••••••••••••••0185");

            // SyntheticPdf writes 12pt Helvetica from x = 50pt; the second line's baseline is 76pt
            // below the top of an A4 page (595 x 842pt). Box fractions are from the top-left corner.
            JsonNode box = detection.get("box");
            assertThat(box.get("x").asDouble()).isCloseTo(50 / 595.0, within(0.01));
            assertThat(box.get("y").asDouble()).isBetween(60 / 842.0, 76 / 842.0);
            assertThat(box.get("y").asDouble() + box.get("height").asDouble()).isBetween(72 / 842.0, 82 / 842.0);
            assertThat(box.get("width").asDouble()).isBetween(0.2, 0.5);
        });
    }

    @Test
    void uploadReturnsAnIbanFailingModulo97AsNotValidated() {
        // Synthetic IBAN with wrong check digits (fails mod-97): a Pattern-Only Detection (ADR 0003).
        byte[] pdf = SyntheticPdf.builder().page("IBAN : FR7730001007941234567890185").build();

        JsonNode body = api.upload("rib.pdf", pdf).getBody();

        assertThat(body.get("detections")).singleElement().satisfies(detection -> {
            assertThat(detection.get("type").asText()).isEqualTo("IBAN");
            assertThat(detection.get("validated").asBoolean()).isFalse();
            assertThat(detection.get("partiallyMaskedValue").asText()).isEqualTo("FR77•••••••••••••••••••0185");
        });
    }

    @Test
    void theFullValueNeverAppearsInTheResponse() {
        byte[] pdf = SyntheticPdf.builder().page("IBAN : " + IBAN).build();

        JsonNode body = api.upload("rib.pdf", pdf).getBody();

        assertThat(body.get("detections")).hasSize(1);
        assertThat(body.toString()).doesNotContain(IBAN);
    }
}
