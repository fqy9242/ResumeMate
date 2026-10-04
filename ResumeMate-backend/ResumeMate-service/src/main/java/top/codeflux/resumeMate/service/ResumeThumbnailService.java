package top.codeflux.resumeMate.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ResumeThumbnailService {

    private static final int THUMBNAIL_DPI = 120;
    private static final float PDF_POINT_DPI = 72F;
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?<!\\d)1[3-9]\\d[\\s-]?\\d{4}[\\s-]?\\d{4}(?!\\d)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("(?<![0-9Xx])\\d{6}\\d{8}\\d{3}[0-9Xx](?![0-9Xx])");
    private static final Pattern SENSITIVE_LABEL_PATTERN = Pattern.compile("(?i)(姓名|手机|电话|联系方式|邮箱|email|e-mail|QQ|微信|wechat|身份证|证件)");
    private static final Pattern NAME_TEXT_PATTERN = Pattern.compile("[\\p{IsHan}A-Za-z·.]{2,20}");
    private static final Pattern SECTION_TITLE_PATTERN = Pattern.compile("(教育经历|项目经历|工作经历|专业技能|技能特长|求职意向|自我评价|个人信息|工程师|开发|岗位|简历|Resume)");

    public byte[] renderPdfFirstPage(String cacheKey, byte[] pdf) {
        return renderPdfFirstPage(cacheKey, pdf, false);
    }

    public byte[] renderMaskedPdfFirstPage(String cacheKey, byte[] pdf) {
        return renderPdfFirstPage(cacheKey, pdf, true);
    }

    public byte[] renderMaskedPdf(byte[] pdf) {
        if (pdf == null || pdf.length == 0) {
            throw new IllegalArgumentException("简历文件为空，无法生成脱敏 PDF");
        }
        try (PDDocument source = Loader.loadPDF(pdf);
             PDDocument output = new PDDocument();
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            if (source.getNumberOfPages() == 0) {
                throw new IllegalArgumentException("PDF 没有可渲染页面");
            }
            PDFRenderer renderer = new PDFRenderer(source);
            float scale = THUMBNAIL_DPI / PDF_POINT_DPI;
            for (int pageIndex = 0; pageIndex < source.getNumberOfPages(); pageIndex++) {
                BufferedImage image = renderer.renderImageWithDPI(pageIndex, THUMBNAIL_DPI, ImageType.RGB);
                applyPrivacyMasks(image, new PrivacyTextCollector(
                        image.getWidth(),
                        image.getHeight(),
                        pageIndex + 1
                ).collect(source));

                PDPage page = new PDPage(new PDRectangle(image.getWidth() / scale, image.getHeight() / scale));
                output.addPage(page);
                PDImageXObject imageObject = JPEGFactory.createFromImage(output, image, 0.88f);
                try (PDPageContentStream content = new PDPageContentStream(output, page)) {
                    content.drawImage(imageObject, 0, 0, page.getMediaBox().getWidth(), page.getMediaBox().getHeight());
                }
            }
            output.save(bytes);
            return bytes.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("生成脱敏 PDF 失败", exception);
        }
    }

    private byte[] renderPdfFirstPage(String cacheKey, byte[] pdf, boolean maskPrivateInfo) {
        if (pdf == null || pdf.length == 0) {
            throw new IllegalArgumentException("简历文件为空，无法生成缩略图");
        }
        try (PDDocument document = Loader.loadPDF(pdf);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (document.getNumberOfPages() == 0) {
                throw new IllegalArgumentException("PDF 没有可渲染页面");
            }
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, THUMBNAIL_DPI, ImageType.RGB);
            if (maskPrivateInfo) {
                applyPrivacyMasks(image, new PrivacyTextCollector(image.getWidth(), image.getHeight()).collect(document));
            }
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("生成简历缩略图失败", exception);
        }
    }

    private void applyPrivacyMasks(BufferedImage image, List<TextMaskRegion> regions) {
        if (image == null || regions.isEmpty()) {
            return;
        }
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (TextMaskRegion region : regions) {
                TextMaskRegion clipped = region.clip(image.getWidth(), image.getHeight());
                if (clipped.width() <= 0 || clipped.height() <= 0) {
                    continue;
                }
                mosaic(image, clipped);
                graphics.setColor(new Color(241, 245, 249, 215));
                graphics.fillRoundRect(clipped.x(), clipped.y(), clipped.width(), clipped.height(), 10, 10);
                graphics.setColor(new Color(148, 163, 184, 190));
                graphics.drawRoundRect(clipped.x(), clipped.y(), clipped.width(), clipped.height(), 10, 10);
            }
        } finally {
            graphics.dispose();
        }
    }

    private void mosaic(BufferedImage image, TextMaskRegion region) {
        int block = Math.max(14, Math.min(28, Math.max(region.width(), region.height()) / 3));
        for (int y = region.y(); y < region.y() + region.height(); y += block) {
            for (int x = region.x(); x < region.x() + region.width(); x += block) {
                int right = Math.min(x + block, region.x() + region.width());
                int bottom = Math.min(y + block, region.y() + region.height());
                int red = 0;
                int green = 0;
                int blue = 0;
                int count = 0;
                for (int py = y; py < bottom; py++) {
                    for (int px = x; px < right; px++) {
                        Color color = new Color(image.getRGB(px, py));
                        red += color.getRed();
                        green += color.getGreen();
                        blue += color.getBlue();
                        count++;
                    }
                }
                if (count == 0) {
                    continue;
                }
                int rgb = new Color(red / count, green / count, blue / count).getRGB();
                for (int py = y; py < bottom; py++) {
                    for (int px = x; px < right; px++) {
                        image.setRGB(px, py, rgb);
                    }
                }
            }
        }
    }

    private boolean shouldMaskLine(String text, TextMaskRegion region, int imageHeight, boolean nameAlreadyMasked) {
        String compact = text == null ? "" : text.replaceAll("\\s+", "");
        if (compact.isBlank()) {
            return false;
        }
        if (PHONE_PATTERN.matcher(text).find()
                || EMAIL_PATTERN.matcher(text).find()
                || ID_CARD_PATTERN.matcher(text).find()
                || SENSITIVE_LABEL_PATTERN.matcher(text).find()) {
            return true;
        }
        if (nameAlreadyMasked || region.y() > imageHeight * 0.24) {
            return false;
        }
        if (SECTION_TITLE_PATTERN.matcher(compact).find()) {
            return false;
        }
        return NAME_TEXT_PATTERN.matcher(compact).matches();
    }

    private class PrivacyTextCollector extends PDFTextStripper {
        private final int imageWidth;
        private final int imageHeight;
        private final int pageNumber;
        private final List<TextMaskRegion> regions = new ArrayList<>();
        private boolean nameMasked;
        private boolean hasSelectableText;

        PrivacyTextCollector(int imageWidth, int imageHeight) throws IOException {
            this(imageWidth, imageHeight, 1);
        }

        PrivacyTextCollector(int imageWidth, int imageHeight, int pageNumber) throws IOException {
            this.imageWidth = imageWidth;
            this.imageHeight = imageHeight;
            this.pageNumber = pageNumber;
            setStartPage(pageNumber);
            setEndPage(pageNumber);
            setSortByPosition(true);
        }

        List<TextMaskRegion> collect(PDDocument document) throws IOException {
            getText(document);
            if (!hasSelectableText) {
                throw new IllegalArgumentException("PDF 第 " + pageNumber + " 页没有可识别的文字层，无法可靠脱敏；请上传可选择文字的 PDF 后再公开分享");
            }
            return regions;
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) throws IOException {
            hasSelectableText |= text != null && !text.isBlank() && textPositions != null && !textPositions.isEmpty();
            TextMaskRegion region = regionOf(textPositions);
            if (region != null && shouldMaskLine(text, region, imageHeight, nameMasked)) {
                regions.add(region);
                String compact = text == null ? "" : text.replaceAll("\\s+", "");
                if (NAME_TEXT_PATTERN.matcher(compact).matches() && region.y() <= imageHeight * 0.24) {
                    nameMasked = true;
                }
            }
        }

        private TextMaskRegion regionOf(List<TextPosition> positions) {
            if (positions == null || positions.isEmpty()) {
                return null;
            }
            double scale = THUMBNAIL_DPI / PDF_POINT_DPI;
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxX = 0;
            double maxY = 0;
            for (TextPosition position : positions) {
                double height = Math.max(position.getHeightDir(), position.getHeight()) * scale;
                double width = Math.max(position.getWidthDirAdj(), position.getWidth()) * scale;
                double x = position.getXDirAdj() * scale;
                double y = (position.getYDirAdj() - Math.max(position.getHeightDir(), position.getHeight())) * scale;
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x + width);
                maxY = Math.max(maxY, y + height);
            }
            if (minX == Double.MAX_VALUE || minY == Double.MAX_VALUE || maxX <= minX || maxY <= minY) {
                return null;
            }
            int paddingX = 10;
            int paddingY = 7;
            return new TextMaskRegion(
                    (int) Math.floor(minX) - paddingX,
                    (int) Math.floor(minY) - paddingY,
                    (int) Math.ceil(maxX - minX) + paddingX * 2,
                    (int) Math.ceil(maxY - minY) + paddingY * 2
            ).clip(imageWidth, imageHeight);
        }
    }

    private record TextMaskRegion(int x, int y, int width, int height) {
        TextMaskRegion clip(int imageWidth, int imageHeight) {
            int clippedX = Math.max(0, x);
            int clippedY = Math.max(0, y);
            int clippedRight = Math.min(imageWidth, x + width);
            int clippedBottom = Math.min(imageHeight, y + height);
            return new TextMaskRegion(clippedX, clippedY, clippedRight - clippedX, clippedBottom - clippedY);
        }
    }
}
