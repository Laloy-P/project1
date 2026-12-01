package io.github.laloyp.redaction.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/** Builds small text-based PDFs in memory for tests. All content is synthetic. */
public final class SyntheticPdf {

    private final List<PageSpec> pages = new ArrayList<>();
    private String userPassword;
    private String title;
    private String author;

    private SyntheticPdf() {
    }

    public static SyntheticPdf builder() {
        return new SyntheticPdf();
    }

    public SyntheticPdf page(PDRectangle size, String... lines) {
        pages.add(new PageSpec(size, lines));
        return this;
    }

    public SyntheticPdf page(String... lines) {
        return page(PDRectangle.A4, lines);
    }

    /** Sets the document information title. */
    public SyntheticPdf title(String title) {
        this.title = title;
        return this;
    }

    /** Sets the document information author. */
    public SyntheticPdf author(String author) {
        this.author = author;
        return this;
    }

    /** Encrypts the document so that it cannot be opened without this password. */
    public SyntheticPdf passwordProtected(String password) {
        this.userPassword = password;
        return this;
    }

    public byte[] build() {
        try (PDDocument document = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (PageSpec spec : pages) {
                PDPage page = new PDPage(spec.size());
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.setLeading(16);
                    content.newLineAtOffset(50, spec.size().getHeight() - 60);
                    for (String line : spec.lines()) {
                        content.showText(line);
                        content.newLine();
                    }
                    content.endText();
                }
            }
            document.getDocumentInformation().setTitle(title);
            document.getDocumentInformation().setAuthor(author);
            if (userPassword != null) {
                document.protect(new StandardProtectionPolicy("owner-" + userPassword, userPassword,
                        new AccessPermission()));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record PageSpec(PDRectangle size, String[] lines) {
    }
}
