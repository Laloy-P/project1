package io.github.laloyp.redaction.report;

import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.laloyp.redaction.detection.PersonalDataType;

/** Read-only history of Redaction Reports: nothing here modifies or deletes a report (user story 39). */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final RedactionReports reports;

    public ReportController(RedactionReports reports) {
        this.reports = reports;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ReportSummary> list() {
        return reports.findAllByOrderByCreatedAtDesc().stream().map(ReportSummary::from).toList();
    }

    /** Unknown id: 404. Unparseable ids are refused by Spring with 400. */
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ReportDetail> report(@PathVariable UUID id) {
        return ResponseEntity.of(reports.findById(id).map(ReportDetail::from));
    }

    /** One line of the history. Counts include Dismissed Detections; {@code dismissedCount} tells them apart. */
    public record ReportSummary(UUID id, Instant createdAt, String originalFileName, int pageCount,
                                Map<PersonalDataType, Integer> countsByType, int dismissedCount) {

        static ReportSummary from(RedactionReport report) {
            Map<PersonalDataType, Integer> counts = new EnumMap<>(PersonalDataType.class);
            int dismissed = 0;
            for (ReportDetection detection : report.detections()) {
                counts.merge(detection.personalDataType(), 1, Integer::sum);
                if (detection.status() == ReportDetection.Status.DISMISSED) {
                    dismissed++;
                }
            }
            return new ReportSummary(report.id(), report.createdAt(), report.originalFileName(),
                    report.pageCount(), counts, dismissed);
        }
    }

    /** Detections are ordered by page; the report stores no position within a page. */
    public record ReportDetail(UUID id, Instant createdAt, String originalFileName, int pageCount,
                               List<DetectionLine> detections) {

        static ReportDetail from(RedactionReport report) {
            List<DetectionLine> detections = report.detections().stream()
                    .sorted(Comparator.comparingInt(ReportDetection::pageNumber))
                    .map(DetectionLine::from)
                    .toList();
            return new ReportDetail(report.id(), report.createdAt(), report.originalFileName(),
                    report.pageCount(), detections);
        }
    }

    /** Never carries a full value: only the Partially Masked Value is stored (ADR 0001). */
    public record DetectionLine(PersonalDataType type, int pageNumber, boolean validated,
                                String partiallyMaskedValue, ReportDetection.Status status) {

        static DetectionLine from(ReportDetection detection) {
            return new DetectionLine(detection.personalDataType(), detection.pageNumber(), detection.validated(),
                    detection.partiallyMaskedValue(), detection.status());
        }
    }
}
