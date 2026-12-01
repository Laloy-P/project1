package io.github.laloyp.redaction.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.laloyp.redaction.support.Api;
import io.github.laloyp.redaction.support.ApiTest;
import io.github.laloyp.redaction.support.MutableClock;
import io.github.laloyp.redaction.support.SyntheticPdf;

/** Lifecycle of the temporary document store (ADR 0001): deletion after download and expiry. */
@ApiTest
class DocumentLifecycleApiTest {

    /** Synthetic IBAN passing mod-97, belonging to no one. */
    private static final String FRENCH_IBAN = "FR7630001007941234567890185";

    @Autowired
    Api api;

    @Autowired
    StorageProperties storage;

    @Autowired
    MutableClock clock;

    @Autowired
    JdbcTemplate jdbc;

    /** Its scheduled expiry sweep is run directly, so the test does not wait for the scheduler. */
    @Autowired
    TemporaryDocumentStore store;

    @Test
    void downloadingTheRedactedDocumentDeletesEverythingHeldForIt() {
        String id = upload();
        api.redact(id);

        assertThat(api.get("/api/documents/" + id + "/redacted").getStatusCode()).isEqualTo(HttpStatus.OK);

        assertExpired(id);
        assertThat(Files.exists(directoryOf(id))).isFalse();
    }

    @Test
    void aDocumentInactiveForThirtyMinutesIsDeleted() {
        String id = upload();

        clock.advance(Duration.ofMinutes(30));
        store.expireInactive();

        assertExpired(id);
        assertThat(Files.exists(directoryOf(id))).isFalse();
    }

    @Test
    void activityOnADocumentResetsItsExpiry() {
        String id = upload();
        clock.advance(Duration.ofMinutes(20));
        assertThat(api.get("/api/documents/" + id + "/pages/1").getStatusCode()).isEqualTo(HttpStatus.OK);

        clock.advance(Duration.ofMinutes(20));
        store.expireInactive();

        assertThat(api.redact(id).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(Files.exists(directoryOf(id))).isTrue();
    }

    /** ADR 0001: after a full flow, no table holds a full personal data value, whatever its schema. */
    @Test
    void noTableHoldsAFullValueAfterAFullFlow() {
        String id = upload();
        api.redact(id);
        api.get("/api/documents/" + id + "/redacted");

        List<String> tables = jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE'""", String.class);
        assertThat(tables).contains("redaction_report", "report_detection");
        for (String table : tables) {
            List<String> rows = jdbc.queryForList("SELECT t::text FROM public.\"" + table + "\" t", String.class);
            assertThat(rows).as(table).noneMatch(row -> row.contains(FRENCH_IBAN));
        }
    }

    private void assertExpired(String id) {
        for (String url : new String[] {"/pages/1", "/redacted/pages/1", "/redacted"}) {
            ResponseEntity<byte[]> response = api.get("/api/documents/" + id + url);
            assertThat(response.getStatusCode()).as(url).isEqualTo(HttpStatus.GONE);
        }
        ResponseEntity<JsonNode> redaction = api.redact(id);
        assertThat(redaction.getStatusCode()).isEqualTo(HttpStatus.GONE);
        assertThat(redaction.getBody().get("code").asText()).isEqualTo("DOCUMENT_EXPIRED");
        assertThat(redaction.getBody().get("message").asText()).isNotBlank();
    }

    private String upload() {
        ResponseEntity<JsonNode> response = api.upload("rib.pdf",
                SyntheticPdf.builder().page("IBAN du salarie : " + FRENCH_IBAN).build());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asText();
    }

    private Path directoryOf(String id) {
        return storage.directory().resolve(id);
    }
}
