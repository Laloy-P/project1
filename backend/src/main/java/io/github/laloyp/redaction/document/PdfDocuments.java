package io.github.laloyp.redaction.document;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import io.github.laloyp.redaction.detection.Detection;
import io.github.laloyp.redaction.detection.DetectionEngine;

/** PDF intake and page rendering: turns an uploaded file into an analysed document. */
@Service
public class PdfDocuments {

    static final float RENDER_DPI = 150;
    private static final byte[] PDF_MAGIC_BYTES = {'%', 'P', 'D', 'F'};
    static final int MAX_FILE_SIZE_MEGABYTES = 10;
    private static final int MAX_FILE_SIZE_BYTES = MAX_FILE_SIZE_MEGABYTES * 1024 * 1024;
    private static final int MIN_CHARACTERS_PER_PAGE = 20;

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
        if (!startsWithPdfMagicBytes(content)) {
            throw new UploadRefused(UploadRefused.Reason.NOT_A_PDF);
        }
        if (content.length > MAX_FILE_SIZE_BYTES) {
            throw new UploadRefused(UploadRefused.Reason.FILE_TOO_LARGE);
        }
        try (PDDocument pdf = open(content)) {
            refuseNearlyEmptyPages(pdf);
            // Only an accepted document reaches the temporary store: a refusal leaves nothing behind.
            UUID id = store.create(content);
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
            UploadedDocument document = new UploadedDocument(id, originalFileName, expiresAt, pages, detections);
            store.saveAnalysis(document);
            return document;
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

    private static PDDocument open(byte[] content) {
        try {
            return Loader.loadPDF(content);
        } catch (InvalidPasswordException e) {
            throw new UploadRefused(UploadRefused.Reason.PASSWORD_PROTECTED);
        } catch (IOException e) {
            throw new UploadRefused(UploadRefused.Reason.UNREADABLE_PDF);
        }
    }

    /** A page with almost no text is likely scanned or blank: its personal data could not be found. */
    private static void refuseNearlyEmptyPages(PDDocument pdf) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        for (int number = 1; number <= pdf.getNumberOfPages(); number++) {
            stripper.setStartPage(number);
            stripper.setEndPage(number);
            long characters = stripper.getText(pdf).codePoints().filter(c -> !Character.isWhitespace(c)).count();
            if (characters < MIN_CHARACTERS_PER_PAGE) {
                throw UploadRefused.scannedPage(number);
            }
        }
    }

    private static boolean startsWithPdfMagicBytes(byte[] content) {
        return content.length >= PDF_MAGIC_BYTES.length
                && Arrays.equals(content, 0, PDF_MAGIC_BYTES.length, PDF_MAGIC_BYTES, 0, PDF_MAGIC_BYTES.length);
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
