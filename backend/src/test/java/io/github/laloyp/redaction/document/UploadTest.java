package io.github.laloyp.redaction.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.apache.pdfbox.pdmodel.common.PDRectangle;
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
class UploadTest {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    @Autowired
    Api api;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void uploadedDocumentReturnsItsPagesWithTheirSizes() {
        byte[] pdf = SyntheticPdf.builder()
                .page(PDRectangle.A4, "Contrat de travail", "Page une du document de test.")
                .page(PDRectangle.LETTER, "Page deux du document de test.")
                .build();

        ResponseEntity<JsonNode> response = api.upload("contrat.pdf", pdf);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = response.getBody();
        assertThat(body.get("id").asText()).isNotBlank();
        assertThat(body.get("originalFileName").asText()).isEqualTo("contrat.pdf");
        assertThat(body.get("expiresAt").asText()).isNotBlank();
        assertThat(body.get("detections")).isEmpty();

        JsonNode pages = body.get("pages");
        assertThat(pages).hasSize(2);
        assertPage(pages.get(0), 1, PDRectangle.A4);
        assertPage(pages.get(1), 2, PDRectangle.LETTER);
    }

    @Test
    void eachPageCanBeFetchedAsAPngImage() {
        byte[] pdf = SyntheticPdf.builder()
                .page("Une page du document de test.")
                .page("Une autre page du document de test.")
                .build();
        JsonNode pages = api.upload("doc.pdf", pdf).getBody().get("pages");

        for (JsonNode page : pages) {
            ResponseEntity<byte[]> image = api.get(page.get("imageUrl").asText());

            assertThat(image.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(image.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
            assertThat(Arrays.copyOf(image.getBody(), PNG_SIGNATURE.length)).isEqualTo(PNG_SIGNATURE);
        }
    }

    @Test
    void aPageThatDoesNotExistIsNotFound() {
        JsonNode body = api.upload("doc.pdf", SyntheticPdf.builder().page("Une page du document de test.").build()).getBody();

        ResponseEntity<byte[]> image = api.get("/api/documents/" + body.get("id").asText() + "/pages/2");

        assertThat(image.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void uploadingStoresNothingInTheDatabase() {
        // The database is shared with other test classes, which may already have stored reports.
        int reports = jdbc.queryForObject("SELECT count(*) FROM redaction_report", Integer.class);
        int detections = jdbc.queryForObject("SELECT count(*) FROM report_detection", Integer.class);

        api.upload("doc.pdf", SyntheticPdf.builder().page("Une page du document de test.").build());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM redaction_report", Integer.class)).isEqualTo(reports);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM report_detection", Integer.class)).isEqualTo(detections);
    }

    private static void assertPage(JsonNode page, int number, PDRectangle size) {
        assertThat(page.get("number").asInt()).isEqualTo(number);
        assertThat(page.get("width").floatValue()).isEqualTo(size.getWidth());
        assertThat(page.get("height").floatValue()).isEqualTo(size.getHeight());
        assertThat(page.get("imageUrl").asText()).matches("/api/documents/[0-9a-f-]{36}/pages/" + number);
    }
}
