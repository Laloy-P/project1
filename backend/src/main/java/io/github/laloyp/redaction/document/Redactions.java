package io.github.laloyp.redaction.document;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import io.github.laloyp.redaction.report.RedactionReport;
import io.github.laloyp.redaction.report.RedactionReports;
import io.github.laloyp.redaction.report.ReportDetection;

/** Runs the Redaction of an uploaded document once its Review is done, and records its Redaction Report. */
@Service
public class Redactions {

    private final TemporaryDocumentStore store;
    private final Redactor redactor;
    private final RedactionReports reports;
    private final Clock clock;

    public Redactions(TemporaryDocumentStore store, Redactor redactor, RedactionReports reports, Clock clock) {
        this.store = store;
        this.redactor = redactor;
        this.reports = reports;
        this.clock = clock;
    }

    /** Redacts every Detection except the Dismissed ones; returns the Redaction Report id. */
    public UUID redact(PdfDocuments.UploadedDocument document, Collection<UUID> dismissedDetectionIds) {
        if (!store.claimRedaction(document.id())) {
            throw new AlreadyRedacted();
        }
        List<LocatedDetection> retained = document.detections().stream()
                .filter(detection -> !dismissedDetectionIds.contains(detection.id()))
                .toList();
        redactor.redact(document, retained);
        List<ReportDetection> reported = document.detections().stream()
                .map(detection -> new ReportDetection(detection.detection().type(), detection.pageNumber(),
                        detection.detection().validated(), detection.detection().partiallyMaskedValue(),
                        retained.contains(detection) ? ReportDetection.Status.REDACTED
                                : ReportDetection.Status.DISMISSED))
                .toList();
        RedactionReport report = new RedactionReport(clock.instant(), document.originalFileName(),
                document.pages().size(), reported);
        return reports.save(report).id();
    }
}
