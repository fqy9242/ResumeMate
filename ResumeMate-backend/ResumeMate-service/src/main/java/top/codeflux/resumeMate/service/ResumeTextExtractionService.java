package top.codeflux.resumeMate.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ResumeTextExtractionService {

    public String extract(byte[] content, String filename, String contentType) {
        if (content == null || content.length == 0) {
            return "";
        }
        String lowerName = filename == null ? "" : filename.toLowerCase();
        String lowerType = contentType == null ? "" : contentType.toLowerCase();
        try {
            if (lowerType.contains("pdf") || lowerName.endsWith(".pdf")) {
                return extractPdf(content);
            }
            if (lowerName.endsWith(".docx") || lowerType.contains("wordprocessingml")) {
                return extractDocx(content);
            }
            if (lowerType.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md")) {
                return new String(content, StandardCharsets.UTF_8);
            }
            if (lowerName.endsWith(".doc")) {
                return "";
            }
            return "";
        } catch (RuntimeException | IOException error) {
            return "";
        }
    }

    private String extractPdf(byte[] content) throws IOException {
        try (PDDocument document = Loader.loadPDF(content)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String extractDocx(byte[] content) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (name.equals("word/document.xml") || name.startsWith("word/header") || name.startsWith("word/footer")) {
                    String xml = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    builder.append(xmlToText(xml)).append('\n');
                }
            }
        }
        return builder.toString();
    }

    private String xmlToText(String xml) {
        return xml
                .replaceAll("</w:p>", "\n")
                .replaceAll("</w:tr>", "\n")
                .replaceAll("<[^>]+>", "")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replaceAll("[ \\t\\x0B\\f\\r]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }
}
