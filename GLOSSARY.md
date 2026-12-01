# Redaction

Finding personal data in documents and producing an anonymised version that can be shared safely, with a report of what was removed.

## Language

### Finding personal data

**Personal Data Type**:
One kind of personal data the app knows how to find: IBAN, NIR, card number, email, French phone number, SIRET.
_Avoid_: PII type, category, entity

**Detection**:
One occurrence of a Personal Data Type found at a specific location (page, position) in a document.
_Avoid_: Match, hit, finding

**Validated Detection**:
A Detection whose value passes its type's mathematical check (mod-97, NIR key, Luhn).
_Avoid_: Confirmed, certain

**Pattern-Only Detection**:
A Detection that matches the expected shape but is not confirmed by a mathematical check: either none exists (email, phone), or the value fails it (an IBAN failing mod-97, see ADR 0003).
_Avoid_: Unverified, guess

### Review

**Review**:
The step where a person looks at the Detections on a document before Redaction and dismisses false positives.
_Avoid_: Validation (reserved for the mathematical check), approval

**Dismissed Detection**:
A Detection the person rejected during Review as a false positive; it is not Redacted.
_Avoid_: Ignored, deleted, unchecked

**Retained Detection**:
A Detection still kept at the end of Review; it will be Redacted.
_Avoid_: Approved, accepted

### Producing the output

**Redaction**:
The removal of a Detection's text from the document, so that it can no longer be read, copied or extracted, together with a visible mark in its place.
_Avoid_: Masking, hiding, overlay (a black box drawn over text that is still present is _not_ a Redaction)

**Redacted Document**:
The copy of the original document in which every retained Detection has been Redacted.
_Avoid_: Anonymised file, masked PDF

**Redaction Report**:
The lasting record of a document's processing: every Detection with its type, location, whether it was Validated, its Partially Masked Value, and whether it was Redacted or Dismissed. It never contains a full personal data value.
_Avoid_: Log, audit, summary

**Partially Masked Value**:
The form in which a Detection's value appears in a Redaction Report: just enough to recognise it, never enough to reconstruct it (e.g. `FR76 •••• •••• 1234`).
_Avoid_: Value hint, preview, truncated value. Not to be confused with Redaction, which removes the value entirely from the document.
