package io.github.laloyp.redaction.report;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * The lasting record of a document's processing. Holds Partially Masked Values only, never a full value
 * (ADR 0001).
 */
@Entity
@Table(name = "redaction_report")
public class RedactionReport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private Instant createdAt;

    private String originalFileName;

    private int pageCount;

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "report_id", nullable = false)
    private List<ReportDetection> detections = new ArrayList<>();

    protected RedactionReport() {
    }

    public RedactionReport(Instant createdAt, String originalFileName, int pageCount,
                           List<ReportDetection> detections) {
        this.createdAt = createdAt;
        this.originalFileName = originalFileName;
        this.pageCount = pageCount;
        this.detections = new ArrayList<>(detections);
    }

    public UUID id() {
        return id;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String originalFileName() {
        return originalFileName;
    }

    public int pageCount() {
        return pageCount;
    }

    public List<ReportDetection> detections() {
        return List.copyOf(detections);
    }
}
