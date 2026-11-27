# Never persist a full personal data value

The whole point of the app is to protect personal data, so it must not become a store of it. Original documents and Redacted Documents live only in temporary storage (never in PostgreSQL) and are deleted once the Redacted Document is downloaded, or after 30 minutes without activity. The only thing persisted is the Redaction Report, and it holds Partially Masked Values only (e.g. `FR76 •••• •••• 1234`), never a full value.

## Consequences

- A history of past Redaction Reports is possible; re-downloading an old Redacted Document is not. That is deliberate.
- Do not "simplify" by keeping originals in the database for debugging or re-processing: that reverses this decision and needs a new ADR.
