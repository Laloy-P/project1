package io.github.laloyp.redaction.document;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * The text of one page, with the position of each character on the page.
 * {@code positions.get(i)} is the glyph that produced {@code text.charAt(i)}, or {@code null}
 * for separators PDFBox inserted (spaces between words, line breaks).
 */
record PageText(String text, List<TextPosition> positions) {

    static PageText extract(PDDocument pdf, int pageNumber) throws IOException {
        Collector collector = new Collector();
        collector.setStartPage(pageNumber);
        collector.setEndPage(pageNumber);
        collector.getText(pdf);
        return new PageText(collector.text.toString(), collector.positions);
    }

    private static final class Collector extends PDFTextStripper {

        private final StringBuilder text = new StringBuilder();
        private final List<TextPosition> positions = new ArrayList<>();

        @Override
        protected void writeString(String chunk, List<TextPosition> glyphs) {
            for (int i = 0; i < chunk.length(); i++) {
                text.append(chunk.charAt(i));
                // A glyph can map to several characters (ligatures): they share its position.
                positions.add(glyphs.isEmpty() ? null : glyphs.get(Math.min(i, glyphs.size() - 1)));
            }
        }

        @Override
        protected void writeWordSeparator() {
            separator(getWordSeparator());
        }

        @Override
        protected void writeLineSeparator() {
            separator("\n");
        }

        private void separator(String separator) {
            for (int i = 0; i < separator.length(); i++) {
                text.append(separator.charAt(i));
                positions.add(null);
            }
        }
    }
}
