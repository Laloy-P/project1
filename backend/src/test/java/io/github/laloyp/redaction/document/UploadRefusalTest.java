package io.github.laloyp.redaction.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;

import io.github.laloyp.redaction.support.Api;
import io.github.laloyp.redaction.support.ApiTest;
import io.github.laloyp.redaction.support.SyntheticPdf;

@ApiTest
class UploadRefusalTest {

    @Autowired
    Api api;

    @Value("${redaction.storage.directory}")
    Path storageDirectory;

    @Test
    void aFileThatIsNotReallyAPdfIsRefusedWhateverItsName() {
        byte[] notAPdf = "Ceci est un simple fichier texte, pas un PDF.".getBytes(StandardCharsets.UTF_8);

        ResponseEntity<JsonNode> response = api.upload("faux.pdf", notAPdf);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody().get("code").asText()).isEqualTo("NOT_A_PDF");
        assertThat(response.getBody().get("message").asText()).isNotBlank();
    }

    @Test
    void aFileOverTenMegabytesIsRefusedWithAMessageStatingTheLimit() {
        ResponseEntity<JsonNode> response = api.upload("gros.pdf", tooLargePdf());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().get("code").asText()).isEqualTo("FILE_TOO_LARGE");
        assertThat(response.getBody().get("message").asText()).contains("10 Mo");
    }

    @Test
    void aPasswordProtectedPdfIsRefused() {
        byte[] pdf = SyntheticPdf.builder()
                .page("Document confidentiel protégé par un mot de passe.")
                .passwordProtected("secret")
                .build();

        ResponseEntity<JsonNode> response = api.upload("protege.pdf", pdf);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("PASSWORD_PROTECTED");
        assertThat(response.getBody().get("message").asText()).isNotBlank();
    }

    @Test
    void aCorruptPdfIsRefusedAsUnreadable() {
        ResponseEntity<JsonNode> response = api.upload("abime.pdf", corruptPdf());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("UNREADABLE_PDF");
        assertThat(response.getBody().get("message").asText()).isNotBlank();
    }

    @Test
    void aDocumentWithANearlyEmptyPageIsRefusedNamingThatPage() {
        byte[] pdf = SyntheticPdf.builder()
                .page("Contrat de travail entre les deux parties.")
                .page("Annexe   n° 2", "  signée ")
                .page("Fin du contrat de travail entre les parties.")
                .build();

        ResponseEntity<JsonNode> response = api.upload("scan.pdf", pdf);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().get("code").asText()).isEqualTo("SCANNED_PAGE");
        assertThat(response.getBody().get("pageNumber").asInt()).isEqualTo(2);
        assertThat(response.getBody().get("message").asText()).contains("page 2");
    }

    @Test
    void aRefusedUploadLeavesNothingInTheTemporaryStore() throws IOException {
        List<byte[]> refusedFiles = List.of(
                "pas un PDF".getBytes(StandardCharsets.UTF_8),
                tooLargePdf(),
                corruptPdf(),
                SyntheticPdf.builder().page("Document confidentiel protégé.").passwordProtected("secret").build(),
                SyntheticPdf.builder().page("Contrat de travail entre les parties.").page("Annexe").build());
        List<String> before = storedDocuments();

        for (byte[] file : refusedFiles) {
            assertThat(api.upload("refuse.pdf", file).getStatusCode().is4xxClientError()).isTrue();
        }

        assertThat(storedDocuments()).isEqualTo(before);
    }

    /** Starts like a PDF, but the rest is garbage that PDFBox cannot open. */
    private static byte[] corruptPdf() {
        return "%PDF-1.7\nceci n'est que du charabia, aucun objet PDF ici".getBytes(StandardCharsets.US_ASCII);
    }

    /** Just over 10 MB, and starting with the PDF magic bytes so that only its size is wrong. */
    private static byte[] tooLargePdf() {
        byte[] content = new byte[10 * 1024 * 1024 + 1];
        byte[] header = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(header, 0, content, 0, header.length);
        return content;
    }

    private List<String> storedDocuments() throws IOException {
        if (!Files.isDirectory(storageDirectory)) {
            return List.of();
        }
        try (Stream<Path> entries = Files.list(storageDirectory)) {
            return entries.map(Path::toString).sorted().toList();
        }
    }
}
