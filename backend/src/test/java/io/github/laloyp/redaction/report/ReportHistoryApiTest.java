package io.github.laloyp.redaction.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.laloyp.redaction.support.Api;
import io.github.laloyp.redaction.support.MutableClock;
import io.github.laloyp.redaction.support.ApiTest;
import io.github.laloyp.redaction.support.SyntheticPdf;

/** History of Redaction Reports (user stories 37-39). The database is shared: never assume the list is empty. */
@ApiTest
class ReportHistoryApiTest {

    /** Synthetic IBANs passing mod-97, belonging to no one. */
    private static final String FRENCH_IBAN = "FR7630001007941234567890185";
    private static final String GERMAN_IBAN = "DE89370400440532013000";

    @Autowired
    MutableClock clock;

    @Autowired
    Api api;

    @Autowired
    TestRestTemplate http;

    @Test
    void afterARedactionTheReportIsListedWithItsCountsByTypeAndDismissedCount() {
        String reportId = redactTwoIbansDismissingTheGermanOne("contrat.pdf");

        JsonNode item = listedReport(reportId);

        assertThat(item.get("originalFileName").asText()).isEqualTo("contrat.pdf");
        assertThat(item.get("pageCount").asInt()).isEqualTo(2);
        assertThat(item.get("createdAt").asText()).isNotBlank();
        assertThat(item.get("countsByType").toString()).isEqualTo("{\"IBAN\":2}");
        assertThat(item.get("dismissedCount").asInt()).isEqualTo(1);
    }

    @Test
    void theNewestReportIsListedFirst() {
        String older = redactTwoIbansDismissingTheGermanOne("ancien.pdf");
        clock.advance(Duration.ofMinutes(1));
        String newer = redactTwoIbansDismissingTheGermanOne("recent.pdf");

        List<String> ids = new ArrayList<>();
        reportList().forEach(item -> ids.add(item.get("id").asText()));

        assertThat(ids).containsSubsequence(newer, older);
    }

    @Test
    void oneReportListsEveryDetectionWithItsStatusAndOnlyItsPartiallyMaskedValue() {
        String reportId = redactTwoIbansDismissingTheGermanOne("releve_identite_bancaire.pdf");

        ResponseEntity<String> response = http.getForEntity("/api/reports/" + reportId, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).doesNotContain(FRENCH_IBAN, GERMAN_IBAN);
        JsonNode report = http.getForObject("/api/reports/" + reportId, JsonNode.class);
        assertThat(report.get("id").asText()).isEqualTo(reportId);
        assertThat(report.get("originalFileName").asText()).isEqualTo("releve_identite_bancaire.pdf");
        assertThat(report.get("pageCount").asInt()).isEqualTo(2);
        assertThat(report.get("createdAt").asText()).isNotBlank();
        List<String> detections = new ArrayList<>();
        report.get("detections").forEach(detection -> detections.add(String.join(" ",
                detection.get("type").asText(), detection.get("pageNumber").asText(),
                detection.get("validated").asText(), detection.get("partiallyMaskedValue").asText(),
                detection.get("status").asText())));
        assertThat(detections).containsExactly(
                "IBAN 1 true FR76•••••••••••••••••••0185 REDACTED",
                "IBAN 2 true DE89••••••••••••••3000 DISMISSED");
    }

    @Test
    void anUnknownReportIsNotFound() {
        ResponseEntity<String> response = http.getForEntity(
                "/api/reports/00000000-0000-0000-0000-000000000000", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    /** User story 39: the history is read-only. */
    @Test
    void aReportCannotBeModifiedOrDeleted() {
        String reportId = redactTwoIbansDismissingTheGermanOne("lecture_seule.pdf");
        String url = "/api/reports/" + reportId;
        HttpEntity<Map<String, String>> change = new HttpEntity<>(Map.of("originalFileName", "autre.pdf"));

        for (HttpMethod method : List.of(HttpMethod.DELETE, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.POST)) {
            assertThat(http.exchange(url, method, change, String.class).getStatusCode())
                    .as(method.name()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        }
        assertThat(http.exchange("/api/reports", HttpMethod.POST, change, String.class).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);

        JsonNode report = http.getForObject(url, JsonNode.class);
        assertThat(report.get("originalFileName").asText()).isEqualTo("lecture_seule.pdf");
        assertThat(report.get("detections")).hasSize(2);
    }

    private JsonNode reportList() {
        ResponseEntity<JsonNode> response = http.getForEntity("/api/reports", JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private JsonNode listedReport(String reportId) {
        for (JsonNode item : reportList()) {
            if (item.get("id").asText().equals(reportId)) {
                return item;
            }
        }
        throw new AssertionError("Report " + reportId + " not listed");
    }

    /** Full flow: upload, Review dismissing the German IBAN, Redaction. Returns the report id. */
    private String redactTwoIbansDismissingTheGermanOne(String fileName) {
        ResponseEntity<JsonNode> upload = api.upload(fileName, SyntheticPdf.builder()
                .page("Coordonnees bancaires du salarie", FRENCH_IBAN)
                .page("Coordonnees bancaires de l'employeur", GERMAN_IBAN)
                .build());
        assertThat(upload.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode document = upload.getBody();
        String dismissed = null;
        for (JsonNode detection : document.get("detections")) {
            if (detection.get("partiallyMaskedValue").asText().startsWith("DE89")) {
                dismissed = detection.get("id").asText();
            }
        }
        assertThat(dismissed).isNotNull();
        ResponseEntity<JsonNode> redaction = api.redact(document.get("id").asText(), dismissed);
        assertThat(redaction.getStatusCode()).isEqualTo(HttpStatus.OK);
        return redaction.getBody().get("reportId").asText();
    }
}
