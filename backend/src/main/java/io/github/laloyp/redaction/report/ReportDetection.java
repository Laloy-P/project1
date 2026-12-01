package io.github.laloyp.redaction.report;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import io.github.laloyp.redaction.detection.PersonalDataType;

/** One Detection as recorded in a Redaction Report: never its full value (ADR 0001). */
@Entity
@Table(name = "report_detection")
public class ReportDetection {

    public enum Status {
        REDACTED,
        DISMISSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    private PersonalDataType personalDataType;

    private int pageNumber;

    private boolean validated;

    private String partiallyMaskedValue;

    @Enumerated(EnumType.STRING)
    private Status status;

    protected ReportDetection() {
    }

    public ReportDetection(PersonalDataType personalDataType, int pageNumber, boolean validated,
                           String partiallyMaskedValue, Status status) {
        this.personalDataType = personalDataType;
        this.pageNumber = pageNumber;
        this.validated = validated;
        this.partiallyMaskedValue = partiallyMaskedValue;
        this.status = status;
    }

    public PersonalDataType personalDataType() {
        return personalDataType;
    }

    public int pageNumber() {
        return pageNumber;
    }

    public boolean validated() {
        return validated;
    }

    public String partiallyMaskedValue() {
        return partiallyMaskedValue;
    }

    public Status status() {
        return status;
    }
}
