package io.github.laloyp.redaction.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.laloyp.redaction.support.Api;
import io.github.laloyp.redaction.support.ApiTest;
import io.github.laloyp.redaction.support.SyntheticPdf;

@ApiTest
class RedactionApiTest {

    /** Synthetic IBANs passing mod-97, belonging to no one. */
    private static final String FRENCH_IBAN = "FR7630001007941234567890185";
    private static final String GERMAN_IBAN = "DE89370400440532013000";

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    @Autowired
    Api api;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void redactionReturnsTheReportAndTheRedactedPageRenders() {
        JsonNode document = upload("contrat.pdf", SyntheticPdf.builder()
                .page("Coordonnees bancaires du salarie", FRENCH_IBAN)
                .page("Coordonnees bancaires de l'employeur", GERMAN_IBAN)
                .build());

        ResponseEntity<JsonNode> response = api.redact(document.get("id").asText());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body.get("reportId").asText()).isNotBlank();
        JsonNode pages = body.get("pages");
        assertThat(pages).hasSize(2);
        for (int i = 0; i < 2; i++) {
            assertThat(pages.get(i).get("number").asInt()).isEqualTo(i + 1);
            ResponseEntity<byte[]> render = api.get(pages.get(i).get("imageUrl").asText());
            assertThat(render.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(render.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
            assertThat(Arrays.copyOf(render.getBody(), PNG_SIGNATURE.length)).isEqualTo(PNG_SIGNATURE);
        }
    }

    /** ADR 0002: the Redacted Document is rebuilt from images, so no text and no metadata survive. */
    @Test
    void downloadedRedactedDocumentHoldsNoTextAndNoMetadata() throws IOException {
        JsonNode document = upload("bulletin_paie.pdf", SyntheticPdf.builder()
                .page(PDRectangle.A4, "Coordonnees bancaires du salarie", FRENCH_IBAN)
                .page(PDRectangle.LETTER, "Coordonnees bancaires de l'employeur", GERMAN_IBAN)
                .title("Bulletin de paie")
                .author("Service paie")
                .build());
        String id = document.get("id").asText();
        String dismissed = detectionWithPartialValue(document, "DE89").get("id").asText();
        api.redact(id, dismissed);

        ResponseEntity<byte[]> download = api.get("/api/documents/" + id + "/redacted");

        assertThat(download.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(download.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(download.getHeaders().getContentDisposition().getFilename())
                .isEqualTo("bulletin_paie_caviarde.pdf");
        try (PDDocument redacted = Loader.loadPDF(download.getBody())) {
            String text = new PDFTextStripper().getText(redacted);
            assertThat(text).doesNotContain(FRENCH_IBAN).isBlank();
            PDDocumentInformation info = redacted.getDocumentInformation();
            assertThat(info.getTitle()).isNull();
            assertThat(info.getAuthor()).isNull();
            assertThat(info.getMetadataKeys()).isEmpty();
            assertThat(redacted.getDocumentCatalog().getMetadata()).isNull();
            assertThat(redacted.getNumberOfPages()).isEqualTo(2);
            assertSameSize(redacted.getPage(0).getMediaBox(), PDRectangle.A4);
            assertSameSize(redacted.getPage(1).getMediaBox(), PDRectangle.LETTER);
        }
    }

    @Test
    void retainedDetectionIsBlackedOutAndDismissedDetectionsPageIsUntouched() throws IOException {
        JsonNode document = upload("rib.pdf", SyntheticPdf.builder()
                .page("Coordonnees bancaires du salarie", FRENCH_IBAN)
                .page("Coordonnees bancaires de l'employeur", GERMAN_IBAN)
                .build());
        String id = document.get("id").asText();
        JsonNode retained = detectionWithPartialValue(document, "FR76");
        JsonNode dismissed = detectionWithPartialValue(document, "DE89");

        JsonNode pages = api.redact(id, dismissed.get("id").asText()).getBody().get("pages");

        BufferedImage redactedPage1 = image(pages.get(0).get("imageUrl").asText());
        assertThat(darkShare(redactedPage1, retained.get("box"))).isGreaterThan(0.7);
        assertThat(darkShare(image("/api/documents/" + id + "/pages/1"), retained.get("box"))).isLessThan(0.5);

        BufferedImage originalPage2 = image("/api/documents/" + id + "/pages/2");
        BufferedImage redactedPage2 = image(pages.get(1).get("imageUrl").asText());
        assertThat(pixels(redactedPage2)).isEqualTo(pixels(originalPage2));
    }

    /** Read straight from the tables: the history API that will expose reports is issue #10. */
    @Test
    void redactionReportRecordsEveryDetectionWithItsStatusAndOnlyPartiallyMaskedValues() {
        JsonNode document = upload("contrat.pdf", SyntheticPdf.builder()
                .page("Coordonnees bancaires du salarie", FRENCH_IBAN)
                .page("Coordonnees bancaires de l'employeur", GERMAN_IBAN)
                .build());
        String dismissed = detectionWithPartialValue(document, "DE89").get("id").asText();

        String reportId = api.redact(document.get("id").asText(), dismissed).getBody().get("reportId").asText();

        Map<String, Object> report = jdbc.queryForMap(
                "SELECT original_file_name, page_count, created_at FROM redaction_report WHERE id = ?::uuid", reportId);
        assertThat(report.get("original_file_name")).isEqualTo("contrat.pdf");
        assertThat(report.get("page_count")).isEqualTo(2);
        assertThat(report.get("created_at")).isNotNull();

        List<Map<String, Object>> detections = jdbc.queryForList("""
                SELECT personal_data_type, page_number, validated, partially_masked_value, status
                FROM report_detection WHERE report_id = ?::uuid ORDER BY page_number""", reportId);
        assertThat(detections).containsExactly(
                Map.of("personal_data_type", "IBAN", "page_number", 1, "validated", true,
                        "partially_masked_value", "FR76•••••••••••••••••••0185", "status", "REDACTED"),
                Map.of("personal_data_type", "IBAN", "page_number", 2, "validated", true,
                        "partially_masked_value", "DE89••••••••••••••3000", "status", "DISMISSED"));

        // ADR 0001: no full value anywhere in the database.
        String everything = jdbc.queryForList("SELECT * FROM redaction_report").toString()
                + jdbc.queryForList("SELECT * FROM report_detection");
        assertThat(everything).doesNotContain(FRENCH_IBAN, GERMAN_IBAN);
    }

    @Test
    void aDocumentCanBeRedactedOnlyOnce() {
        JsonNode document = upload("rib.pdf", SyntheticPdf.builder().page("IBAN du salarie : " + FRENCH_IBAN).build());
        String id = document.get("id").asText();
        assertThat(api.redact(id).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<JsonNode> second = api.redact(id);

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(second.getBody().get("code").asText()).isEqualTo("ALREADY_REDACTED");
        assertThat(second.getBody().get("message").asText()).isNotBlank();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM redaction_report WHERE original_file_name = 'rib.pdf'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void redactingAnUnknownDocumentIsNotFound() {
        ResponseEntity<JsonNode> response = api.redact("00000000-0000-0000-0000-000000000000");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private BufferedImage image(String url) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(api.get(url).getBody()));
    }

    /** Share of near-black pixels inside a Detection's box. */
    private static double darkShare(BufferedImage image, JsonNode box) {
        int left = (int) Math.ceil(box.get("x").asDouble() * image.getWidth());
        int top = (int) Math.ceil(box.get("y").asDouble() * image.getHeight());
        int right = (int) Math.floor((box.get("x").asDouble() + box.get("width").asDouble()) * image.getWidth());
        int bottom = (int) Math.floor((box.get("y").asDouble() + box.get("height").asDouble()) * image.getHeight());
        int dark = 0;
        for (int x = left; x < right; x++) {
            for (int y = top; y < bottom; y++) {
                int rgb = image.getRGB(x, y);
                if (((rgb >> 16) & 0xff) < 40 && ((rgb >> 8) & 0xff) < 40 && (rgb & 0xff) < 40) {
                    dark++;
                }
            }
        }
        return (double) dark / ((right - left) * (bottom - top));
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static void assertSameSize(PDRectangle actual, PDRectangle expected) {
        assertThat(actual.getWidth()).isCloseTo(expected.getWidth(), within(0.5f));
        assertThat(actual.getHeight()).isCloseTo(expected.getHeight(), within(0.5f));
    }

    private static JsonNode detectionWithPartialValue(JsonNode document, String prefix) {
        for (JsonNode detection : document.get("detections")) {
            if (detection.get("partiallyMaskedValue").asText().startsWith(prefix)) {
                return detection;
            }
        }
        throw new AssertionError("No Detection starting with " + prefix);
    }

    private JsonNode upload(String fileName, byte[] pdf) {
        ResponseEntity<JsonNode> response = api.upload(fileName, pdf);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }
}
