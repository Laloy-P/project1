# Redaction removes the text, it does not cover it

A Redaction must make the Detection's text impossible to read, copy, search or extract. Simply drawing a black rectangle over the text is the common approach, but the text stays in the file, which is a well-known cause of real-world data leaks.

We achieve this by **rasterising**: every page of the original is rendered to an image, the Retained Detections are painted over with a labelled black box (`[IBAN]`), and a new PDF is built from those images. The sensitive text is guaranteed gone, and the rebuild also drops document metadata (author, title), hidden layers and annotations, which can themselves hold personal data.

## Considered Options

- **Overlay a black box on the original PDF**: rejected, the text remains extractable.
- **Edit each page's content stream to delete the matching glyphs (PDFBox)**: correct and keeps the rest of the text selectable, but rewriting content streams glyph by glyph is complex and fragile (fonts, encodings, kerning). Too costly for version 1; it stays on the roadmap.
- **Rasterise every page**: chosen.

## Consequences

- The Redacted Document has **no selectable text** and is larger than the original. Accepted trade-off for version 1.
- The same page images drive Review (highlight boxes), Redaction and the before/after comparison: one rendering pipeline, not three.
- Tests must check that the Redacted Document's extracted text no longer contains any Retained Detection's value, not only that a box was drawn.
