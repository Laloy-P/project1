package io.github.laloyp.redaction.report;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/** Redaction Report store, in PostgreSQL. */
public interface RedactionReports extends JpaRepository<RedactionReport, UUID> {

    List<RedactionReport> findAllByOrderByCreatedAtDesc();
}
