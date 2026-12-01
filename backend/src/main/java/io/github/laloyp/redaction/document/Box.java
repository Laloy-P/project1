package io.github.laloyp.redaction.document;

import java.util.List;
import java.util.Objects;

import org.apache.pdfbox.text.TextPosition;

/**
 * Where a Detection sits on its page, as fractions (0 to 1) of the page width and height,
 * from the top-left corner, so the same box fits any render size.
 */
public record Box(double x, double y, double width, double height) {

    /** Share of the font size kept above the baseline (ascenders) and below it (descenders). */
    private static final float ASCENT = 0.9f;
    private static final float DESCENT = 0.25f;

    /** The union of the given characters' positions. Version 1 assumes they sit on one line. */
    static Box around(List<TextPosition> glyphs, float pageWidth, float pageHeight) {
        List<TextPosition> present = glyphs.stream().filter(Objects::nonNull).toList();
        float left = Float.MAX_VALUE;
        float right = 0;
        float top = Float.MAX_VALUE;
        float bottom = 0;
        for (TextPosition glyph : present) {
            float baseline = glyph.getYDirAdj();
            float size = glyph.getFontSizeInPt();
            left = Math.min(left, glyph.getXDirAdj());
            right = Math.max(right, glyph.getXDirAdj() + glyph.getWidthDirAdj());
            top = Math.min(top, baseline - size * ASCENT);
            bottom = Math.max(bottom, baseline + size * DESCENT);
        }
        return new Box(left / pageWidth, top / pageHeight, (right - left) / pageWidth, (bottom - top) / pageHeight);
    }
}
