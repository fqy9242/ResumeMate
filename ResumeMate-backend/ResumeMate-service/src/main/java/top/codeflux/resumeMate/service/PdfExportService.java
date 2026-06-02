package top.codeflux.resumeMate.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;
import top.codeflux.resumeMate.service.storage.ResumeStorageRouter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfExportService {

    private final LapisMarkdownExportService lapisMarkdownExportService;
    private final ResumeStorageRouter resumeStorageService;

    public PdfExportService(LapisMarkdownExportService lapisMarkdownExportService, ResumeStorageRouter resumeStorageService) {
        this.lapisMarkdownExportService = lapisMarkdownExportService;
        this.resumeStorageService = resumeStorageService;
    }

    public byte[] exportResume(ResumeDocumentData resume) {
        return exportResume(resume, "");
    }

    public byte[] exportResume(ResumeDocumentData resume, String templateTitle) {
        if (lapisMarkdownExportService.supports(templateTitle)) {
            return lapisMarkdownExportService.exportResume(resume);
        }

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDFont font = loadChineseFont(document);
            PdfPageWriter writer = new PdfPageWriter(document, font);
            writer.startPage();
            writeDefaultResume(writer, resume);
            writer.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("生成 PDF 失败", exception);
        }
    }

    private void writeDefaultResume(PdfPageWriter writer, ResumeDocumentData resume) throws IOException {
        writer.writeHeader(resume.name(), resume.title(), String.join("  |  ", safeList(resume.contacts())), photoBytes(resume));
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

        List<Education> educations = educationItems(resume);
        if (!educations.isEmpty()) {
            writer.writeSection("教育背景");
            for (Education education : educations) {
                writer.writeItemHeader(education.school(), education.period());
                writer.writeParagraph(education.major(), 11, 18, Color.BLACK);
            }
        }
    }

    private PDFont loadChineseFont(PDDocument document) throws IOException {
        String configuredFont = System.getenv("RESUMEMATE_PDF_FONT_PATH");
        List<String> candidates = new ArrayList<>();
        if (configuredFont != null && !configuredFont.isBlank()) {
            candidates.add(configuredFont);
        }
        candidates.add("C:\\Windows\\Fonts\\NotoSansSC-VF.ttf");
        candidates.add("C:\\Windows\\Fonts\\msyh.ttc");
        candidates.add("C:\\Windows\\Fonts\\msyhbd.ttf");
        candidates.add("C:\\Windows\\Fonts\\simsun.ttc");
        candidates.add("C:\\Windows\\Fonts\\simhei.ttf");
        candidates.add("C:\\Windows\\Fonts\\simkai.ttf");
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

    private List<Education> educationItems(ResumeDocumentData resume) {
        if (resume == null) {
            return List.of();
        }
        if (resume.educations() != null && !resume.educations().isEmpty()) {
            return resume.educations().stream()
                    .filter(this::hasEducationContent)
                    .toList();
        }
        return hasEducationContent(resume.education()) ? List.of(resume.education()) : List.of();
    }

    private boolean hasEducationContent(Education education) {
        return education != null && !(safe(education.school()).isBlank()
                && safe(education.major()).isBlank()
                && safe(education.period()).isBlank());
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private byte[] photoBytes(ResumeDocumentData resume) {
        if (resume == null || resume.photoStorageKey() == null || resume.photoStorageKey().isBlank()) {
            return null;
        }
        try {
            return resumeStorageService.read(resume.photoStorageKey());
        } catch (RuntimeException error) {
            return null;
        }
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

        private void writeHeader(String name, String title, String contacts, byte[] photoBytes) throws IOException {
            if (photoBytes == null || photoBytes.length == 0) {
                writeTitle(name);
                writeSubtitle(title);
                writeParagraph(contacts, 10, 18, Color.DARK_GRAY);
                return;
            }

            float headerTop = y;
            writeLineAt(safe(name), 24, Color.BLACK, MARGIN, y);
            y -= 30;
            writeLineAt(safe(title), 14, new Color(7, 88, 216), MARGIN, y);
            y -= 22;
            for (String line : wrap(safe(contacts), 10, CONTENT_WIDTH - 102)) {
                writeLineAt(line, 10, Color.DARK_GRAY, MARGIN, y);
                y -= 16;
            }
            drawPhoto(photoBytes, PAGE_WIDTH - MARGIN - 82, headerTop - 92, 82, 92);
            y = Math.min(y, headerTop - 108);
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
                writeParagraph("- " + bullet, 11, 18, Color.BLACK);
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
            writeLineAt(text, size, color, x, y);
            y -= leading;
        }

        private void writeLineAt(String text, float size, Color color, float x, float baseline) throws IOException {
            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, baseline);
            stream.showText(sanitizeForFont(safe(text)));
            stream.endText();
        }

        private void drawPhoto(byte[] photoBytes, float x, float y, float width, float height) throws IOException {
            PDImageXObject image = PDImageXObject.createFromByteArray(document, photoBytes, "profile-photo");
            stream.drawImage(image, x, y, width, height);
        }

        private void ensureSpace(float requiredHeight) throws IOException {
            if (y - requiredHeight < MARGIN) {
                startPage();
            }
        }

        private List<String> wrap(String text, float size) throws IOException {
            return wrap(text, size, CONTENT_WIDTH);
        }

        private List<String> wrap(String text, float size, float contentWidth) throws IOException {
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
                if (!line.isEmpty() && textWidth(candidate, size) > contentWidth) {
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

        private String sanitizeForFont(String text) {
            StringBuilder result = new StringBuilder();
            text.codePoints().forEach(codePoint -> {
                String value = new String(Character.toChars(codePoint));
                try {
                    font.encode(value);
                    result.append(value);
                } catch (IOException | IllegalArgumentException error) {
                    result.append(' ');
                }
            });
            return result.toString();
        }
    }
}
