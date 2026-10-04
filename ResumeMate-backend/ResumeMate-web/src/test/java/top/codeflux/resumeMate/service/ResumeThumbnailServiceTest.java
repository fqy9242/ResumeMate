package top.codeflux.resumeMate.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumeThumbnailServiceTest {
    private final ResumeThumbnailService service = new ResumeThumbnailService();

    @Test
    void imageOnlyPdfRemainsAvailableToOwnerButCannotBePublishedUnmasked() throws Exception {
        byte[] pdf = pdf(false);
        assertThat(service.renderPdfFirstPage("private", pdf)).isNotEmpty();
        assertThatThrownBy(() -> service.renderMaskedPdfFirstPage("public", pdf))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("文字层");
        assertThatThrownBy(() -> service.renderMaskedPdf(pdf))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("文字层");
    }

    @Test
    void textPdfProducesADifferentMaskedImageAndRasterizedPdf() throws Exception {
        byte[] pdf = pdf(true);
        assertThat(service.renderMaskedPdfFirstPage("public", pdf))
                .isNotEqualTo(service.renderPdfFirstPage("private", pdf));
        assertThat(service.renderMaskedPdf(pdf)).startsWith("%PDF".getBytes());
    }

    private byte[] pdf(boolean withText) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                if (withText) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 16);
                    content.newLineAtOffset(50, 740);
                    content.showText("13843216789 | li.ming@example.test");
                    content.endText();
                } else {
                    content.addRect(50, 700, 180, 30);
                    content.fill();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
