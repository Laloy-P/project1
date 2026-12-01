# An IBAN that fails its check is still detected

An IBAN-shaped string that fails the mod-97 check is reported as a **Pattern-Only Detection**, not ignored. It is framed during Review like any other Detection, marked as not Validated, and the person decides whether to dismiss it.

A mistyped IBAN is still personal data: mod-97 catches every single-character error, so trying the few dozen one-character variants of a mistyped IBAN finds the one that passes and recovers the real account number. Ignoring it would leave a recoverable bank account in the Redacted Document, and version 1 gives the person no way to add a Detection the app missed. This follows the same rule as refusing scanned pages: when in doubt, a false positive (one click to dismiss) is better than a leak (irreversible).

## Considered Options

- **Ignore IBAN-shaped strings that fail mod-97** (the original user story 9): fewer false positives, but a mistyped IBAN stays readable. Rejected.
- **Report them as Pattern-Only Detections**: chosen. The shape (two letters, two check digits, 11 to 30 letters or digits) is distinctive enough that few ordinary strings match it.

## Consequences

- User story 9 changes: an IBAN that passes mod-97 is a Validated Detection; one that fails is a Pattern-Only Detection.
- More false positives during Review, which the not-Validated marking helps the person spot.
- The existing overlap rule (Validated beats Pattern-Only) needs no change.
- Only country codes that issue IBANs (from the SWIFT IBAN Registry) are accepted as the first two letters, to limit false positives from reference numbers such as invoice numbers like `FA2024…`. A reference with an IBAN country prefix (`FR2024…`) is still reported, which is accepted noise. An IBAN whose typo falls on the country code is not detected; this is rare and accepted.
- This does **not** extend to card numbers, SIRETs or NIRs. They are digits only, so every invoice or order number of the right length would become a false positive. For them, failing the check still means no Detection.
