-- Redaction Reports only. No column may hold a full personal data value,
-- a document or a page image (ADR 0001).
CREATE TABLE redaction_report (
    id                 UUID         PRIMARY KEY,
    created_at         TIMESTAMPTZ  NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    page_count         INTEGER      NOT NULL
);

CREATE TABLE report_detection (
    id                     UUID         PRIMARY KEY,
    report_id              UUID         NOT NULL REFERENCES redaction_report (id),
    personal_data_type     VARCHAR(20)  NOT NULL,
    page_number            INTEGER      NOT NULL,
    validated              BOOLEAN      NOT NULL,
    partially_masked_value VARCHAR(100) NOT NULL,
    status                 VARCHAR(10)  NOT NULL CHECK (status IN ('REDACTED', 'DISMISSED'))
);

CREATE INDEX report_detection_report_id ON report_detection (report_id);
