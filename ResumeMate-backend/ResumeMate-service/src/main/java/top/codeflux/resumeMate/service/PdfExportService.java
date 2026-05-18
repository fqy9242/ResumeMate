package top.codeflux.resumeMate.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfExportService {

    public byte[] exportResume(ResumeDocumentData resume) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDFont font = loadChineseFont(document);
            PdfPageWriter writer = new PdfPageWriter(document, font);
            writer.startPage();
            writer.writeTitle(resume.name());
            writer.writeSubtitle(resume.title());
            writer.writeParagraph(String.join("  |  ", safeList(resume.contacts())), 10, 18, Color.DARK_GRAY);
            writer.writeSection("个人总结");
            writer.writeParagraph(resume.summary(), 11, 20, Color.BLACK);
            writer.writeSection("专业技能");
            writer.writeParagraph(String.join("    ", safeList(resume.skills())), 11, 20, Color.BLACK);

            if (resume.work() != null && !resume.work().isEmpty()) {
                writer.writeSection("工作经历");
                for (WorkItem item : resume.work()) {
                    writer.writeItemHeader(item.company(), item.period());
                    writer.writeParagraph(item.role(), 11, 18, Color.DARK_GRAY);
                    writer.writeBullets(item.bullets());
                }
            }

            if (resume.projects() != null && !resume.projects().isEmpty()) {
                writer.writeSection("项目经历");
                for (ProjectItem item : resume.projects()) {
                    writer.writeItemHeader(item.name(), item.period());
                    writer.writeParagraph(item.role(), 11, 18, Color.DARK_GRAY);
                    writer.writeBullets(item.bullets());
                }
            }

            if (resume.education() != null) {
                writer.writeSection("教育背景");
                writer.writeItemHeader(resume.education().school(), resume.education().period());
                writer.writeParagraph(resume.education().major(), 11, 18, Color.BLACK);
            }

            writer.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("生成 PDF 失败", exception);
        }
    }

    private PDFont loadChineseFont(PDDocument document) throws IOException {
        String configuredFont = System.getenv("RESUMEMATE_PDF_FONT_PATH");
        List<String> candidates = new ArrayList<>();
        if (configuredFont != null && !configuredFont.isBlank()) {
            candidates.add(configuredFont);
        }
        candidates.add("C:\\Windows\\Fonts\\NotoSansSC-VF.ttf");
        candidates.add("C:\\Windows\\Fonts\\msyhbd.ttf");
        candidates.add("C:\\Windows\\Fonts\\simhei.ttf");
        candidates.add("C:\\Windows\\Fonts\\Deng.ttf");
        candidates.add("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc");
        candidates.add("/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc");
        candidates.add("/usr/share/fonts/truetype/wqy/wqy-microhei.ttc");

        return candidates.stream()
                .map(File::new)
                .filter(File::isFile)
                .findFirst()
                .map(fontFile -> loadFont(document, fontFile))
                .orElseThrow(() -> new IllegalStateException("未找到可用中文字体，请配置 RESUMEMATE_PDF_FONT_PATH"));
    }

    private PDFont loadFont(PDDocument document, File fontFile) {
        try {
            return PDType0Font.load(document, fontFile);
        } catch (IOException exception) {
            throw new IllegalStateException("加载 PDF 字体失败: " + fontFile.getAbsolutePath(), exception);
        }
    }

    private List<String> safeList(List<String> values) {
        return values == null ? List.of() : values;
    }

    private static final class PdfPageWriter {
        private static final float MARGIN = 56;
        private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
        private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
        private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;

        private final PDDocument document;
        private final PDFont font;
        private PDPageContentStream stream;
        private float y;

        private PdfPageWriter(PDDocument document, PDFont font) {
            this.document = document;
            this.font = font;
        }

        private void startPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
            }
        }

        private void writeTitle(String text) throws IOException {
            writeCentered(text, 24, 34, Color.BLACK);
        }

        private void writeSubtitle(String text) throws IOException {
            writeCentered(text, 14, 26, new Color(7, 88, 216));
        }

        private void writeSection(String title) throws IOException {
            y -= 12;
            writeLine(title, 15, 26, Color.BLACK, MARGIN);
        }

        private void writeItemHeader(String title, String period) throws IOException {
            writeLine(safe(title) + "    " + safe(period), 12, 20, Color.BLACK, MARGIN);
        }

        private void writeBullets(List<String> bullets) throws IOException {
            if (bullets == null) {
                return;
            }
            for (String bullet : bullets) {
                writeParagraph("• " + bullet, 11, 18, Color.BLACK);
            }
        }

        private void writeParagraph(String text, float size, float leading, Color color) throws IOException {
            for (String line : wrap(safe(text), size)) {
                writeLine(line, size, leading, color, MARGIN);
            }
        }

        private void writeCentered(String text, float size, float leading, Color color) throws IOException {
            String value = safe(text);
            float width = textWidth(value, size);
            float x = Math.max(MARGIN, (PAGE_WIDTH - width) / 2);
            writeLine(value, size, leading, color, x);
        }

        private void writeLine(String text, float size, float leading, Color color, float x) throws IOException {
            ensureSpace(leading);
            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, y);
            stream.showText(safe(text));
            stream.endText();
            y -= leading;
        }

        private void ensureSpace(float requiredHeight) throws IOException {
            if (y - requiredHeight < MARGIN) {
                startPage();
            }
        }

        private List<String> wrap(String text, float size) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                char current = text.charAt(i);
                if (current == '\n') {
                    lines.add(line.toString());
                    line.setLength(0);
                    continue;
                }

                String candidate = line + String.valueOf(current);
                if (!line.isEmpty() && textWidth(candidate, size) > CONTENT_WIDTH) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.append(current);
            }
            if (!line.isEmpty()) {
                lines.add(line.toString());
            }
            return lines.isEmpty() ? List.of("") : lines;
        }

        private float textWidth(String text, float size) throws IOException {
            return font.getStringWidth(safe(text)) / 1000 * size;
        }

        private String safe(String text) {
            return text == null ? "" : text.replace("\r", "");
        }
    }
}
