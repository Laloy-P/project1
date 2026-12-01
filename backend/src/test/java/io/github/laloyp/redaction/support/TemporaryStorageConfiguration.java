package io.github.laloyp.redaction.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/**
 * Gives the test JVM its own temporary document store directory, created at startup, so that tests
 * listing it never see documents written by another run (another worktree, the app itself).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TemporaryStorageConfiguration {

    private static final Path DIRECTORY = createDirectory();

    @Bean
    DynamicPropertyRegistrar temporaryStorageDirectory() {
        return registry -> registry.add("redaction.storage.directory", DIRECTORY::toString);
    }

    private static Path createDirectory() {
        try {
            return Files.createTempDirectory("redaction-test-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
