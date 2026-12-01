package io.github.laloyp.redaction.support;

import java.util.List;
import java.util.Map;

import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.fasterxml.jackson.databind.JsonNode;

/** Test client for the HTTP API, so tests read as user actions rather than HTTP plumbing. */
@Component
public class Api {

    private final TestRestTemplate http;

    public Api(TestRestTemplate http) {
        this.http = http;
    }

    public ResponseEntity<JsonNode> upload(String fileName, byte[] content) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity("/api/documents", new HttpEntity<>(form, headers), JsonNode.class);
    }

    /** Runs the Redaction of an uploaded document, leaving the given Detections untouched. */
    public ResponseEntity<JsonNode> redact(String documentId, String... dismissedDetectionIds) {
        return http.postForEntity("/api/documents/" + documentId + "/redaction",
                Map.of("dismissedDetectionIds", List.of(dismissedDetectionIds)), JsonNode.class);
    }

    public ResponseEntity<byte[]> get(String url) {
        return http.getForEntity(url, byte[].class);
    }
}
