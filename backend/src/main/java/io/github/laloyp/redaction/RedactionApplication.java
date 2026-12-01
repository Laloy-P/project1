package io.github.laloyp.redaction;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import io.github.laloyp.redaction.detection.DetectionEngine;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class RedactionApplication {

    public static void main(String[] args) {
        SpringApplication.run(RedactionApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    DetectionEngine detectionEngine() {
        return new DetectionEngine();
    }
}
