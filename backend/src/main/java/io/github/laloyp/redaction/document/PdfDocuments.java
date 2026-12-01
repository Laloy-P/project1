package io.github.laloyp.redaction.document;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

/** PDF intake and page rendering: turns an uploaded file into an analysed document. */
@Service
public class PdfDocuments {

    static final float RENDER_DPI = 150;

    private final TemporaryDocumentStore store;
    private final StorageProperties storage;
    private final Clock clock;

    public PdfDocuments(TemporaryDocumentStore store, StorageProperties storage, Clock clock) {
        this.store = store;
        this.storage = storage;
        this.clock = clock;
    }

    public UploadedDocument upload(String originalFileName, byte[] content) {
        UUID id = store.create(content);
        try (PDDocument pdf = Loader.loadPDF(content)) {
            PDFRenderer renderer = new PDFRenderer(pdf);
            List<Page> pages = new ArrayList<>();
            for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                PDPage page = pdf.getPage(i);
                PDRectangle box = page.getCropBox();
                pages.add(new Page(i + 1, box.getWidth(), box.getHeight()));
                BufferedImage image = renderer.renderImageWithDPI(i, RENDER_DPI, ImageType.RGB);
                store.savePageRender(id, i + 1, toPng(image));
            }
            Instant expiresAt = clock.instant().plus(storage.inactivityTimeout());
            return new UploadedDocument(id, originalFileName, expiresAt, pages);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    public record UploadedDocument(UUID id, String originalFileName, Instant expiresAt, List<Page> pages) {
    }
}
