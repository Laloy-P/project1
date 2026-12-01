package io.github.laloyp.redaction.document;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Component;

/**
 * Rasterising Redaction (ADR 0002): paints each Retained Detection's box solid black with its type label
 * on the page render, then builds a brand-new PDF from those images. Nothing of the original file is copied.
 */
@Component
class Redactor {

    /** Label height as a share of the box height. */
    private static final double LABEL_HEIGHT = 0.7;

    private final TemporaryDocumentStore store;

    Redactor(TemporaryDocumentStore store) {
        this.store = store;
    }

    /** Builds the Redacted Document and its page renders, and saves them in the temporary store. */
    void redact(PdfDocuments.UploadedDocument document, List<LocatedDetection> retained) {
        try (PDDocument redacted = new PDDocument()) {
            for (Page page : document.pages()) {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(
                        store.pageRender(document.id(), page.number()).orElseThrow()));
                paint(image, retained.stream().filter(d -> d.pageNumber() == page.number()).toList());
                store.saveRedactedPageRender(document.id(), page.number(), toPng(image));
                addPage(redacted, image, page);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            redacted.save(out);
            store.saveRedactedDocument(document.id(), out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void paint(BufferedImage image, List<LocatedDetection> detections) {
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (LocatedDetection detection : detections) {
                Box box = detection.box();
                int x = (int) Math.floor(box.x() * image.getWidth());
                int y = (int) Math.floor(box.y() * image.getHeight());
                int width = (int) Math.ceil(box.width() * image.getWidth()) + 1;
                int height = (int) Math.ceil(box.height() * image.getHeight()) + 1;
                graphics.setColor(Color.BLACK);
                graphics.fillRect(x, y, width, height);
                drawLabel(graphics, RedactionLabel.of(detection.detection().type()), x, y, width, height);
            }
        } finally {
            graphics.dispose();
        }
    }

    /** Draws the label in white, centred in the box, shrunk to fit its width. */
    private static void drawLabel(Graphics2D graphics, String label, int x, int y, int width, int height) {
        float size = (float) Math.max(1, height * LABEL_HEIGHT);
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(size);
        FontMetrics metrics = graphics.getFontMetrics(font);
        if (metrics.stringWidth(label) > width) {
            font = font.deriveFont(size * width / metrics.stringWidth(label));
            metrics = graphics.getFontMetrics(font);
        }
        graphics.setFont(font);
        graphics.setColor(Color.WHITE);
        int textX = x + (width - metrics.stringWidth(label)) / 2;
        int textY = y + (height - metrics.getHeight()) / 2 + metrics.getAscent();
        graphics.drawString(label, textX, textY);
    }

    /** A page of the original size whose only content is the image. */
    private static void addPage(PDDocument redacted, BufferedImage image, Page page) throws IOException {
        PDPage pdfPage = new PDPage(new PDRectangle(page.width(), page.height()));
        redacted.addPage(pdfPage);
        PDImageXObject pdfImage = LosslessFactory.createFromImage(redacted, image);
        try (PDPageContentStream content = new PDPageContentStream(redacted, pdfPage)) {
            content.drawImage(pdfImage, 0, 0, page.width(), page.height());
        }
    }

    private static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
