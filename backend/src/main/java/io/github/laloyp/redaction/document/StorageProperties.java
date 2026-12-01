package io.github.laloyp.redaction.document;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("redaction.storage")
public record StorageProperties(Path directory, Duration inactivityTimeout) {
}
