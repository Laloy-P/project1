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

import io.github.laloyp.redaction.detection.Detection;
import io.github.laloyp.redaction.detection.DetectionEngine;

/** PDF intake and page rendering: turns an uploaded file into an analysed document. */
@Service
public class PdfDocuments {

    static final float RENDER_DPI = 150;

    private final TemporaryDocumentStore store;
    private final DetectionEngine engine;
    private final StorageProperties storage;
    private final Clock clock;

    public PdfDocuments(TemporaryDocumentStore store, DetectionEngine engine, StorageProperties storage, Clock clock) {
        this.store = store;
        this.engine = engine;
        this.storage = storage;
        this.clock = clock;
    }

    public UploadedDocument upload(String originalFileName, byte[] content) {
        UUID id = store.create(content);
        try (PDDocument pdf = Loader.loadPDF(content)) {
            PDFRenderer renderer = new PDFRenderer(pdf);
            List<Page> pages = new ArrayList<>();
            List<LocatedDetection> detections = new ArrayList<>();
            for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                PDPage page = pdf.getPage(i);
                PDRectangle box = page.getCropBox();
                pages.add(new Page(i + 1, box.getWidth(), box.getHeight()));
                BufferedImage image = renderer.renderImageWithDPI(i, RENDER_DPI, ImageType.RGB);
                store.savePageRender(id, i + 1, toPng(image));
                detections.addAll(detect(pdf, i + 1, box));
            }
            Instant expiresAt = clock.instant().plus(storage.inactivityTimeout());
            return new UploadedDocument(id, originalFileName, expiresAt, pages, detections);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private List<LocatedDetection> detect(PDDocument pdf, int pageNumber, PDRectangle page) throws IOException {
        PageText pageText = PageText.extract(pdf, pageNumber);
        List<LocatedDetection> located = new ArrayList<>();
        for (Detection detection : engine.detect(pageText.text())) {
            Box box = Box.around(pageText.positions().subList(detection.start(), detection.end()),
                    page.getWidth(), page.getHeight());
            located.add(new LocatedDetection(UUID.randomUUID(), pageNumber, box, detection));
        }
        return located;
    }

    private static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    public record UploadedDocument(UUID id, String originalFileName, Instant expiresAt, List<Page> pages,
                                   List<LocatedDetection> detections) {
    }
}
