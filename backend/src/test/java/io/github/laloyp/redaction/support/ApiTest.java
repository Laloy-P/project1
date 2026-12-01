package io.github.laloyp.redaction.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Seam 1: drives the running application over HTTP, against a real PostgreSQL (Testcontainers).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgresContainerConfiguration.class, Api.class, MutableClock.Configuration.class,
        TemporaryStorageConfiguration.class})
public @interface ApiTest {
}
