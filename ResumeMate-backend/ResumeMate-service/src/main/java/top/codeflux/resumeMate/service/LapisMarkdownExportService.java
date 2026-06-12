package top.codeflux.resumeMate.service;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.Education;
import top.codeflux.resumeMate.domain.ResumeModels.ProjectItem;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeDocumentData;
import top.codeflux.resumeMate.domain.ResumeModels.WorkItem;
import top.codeflux.resumeMate.service.storage.ResumeStorageRouter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class LapisMarkdownExportService {

    private static final String TEMPLATE_RESOURCE = "resume-templates/lapiscv-tech-template.md";
    private static final String LAPIS_RESOURCE_ROOT = "resume-templates/lapiscv";
    private static final String TECH_TEMPLATE_TITLE = "技术岗模板";
    private static final List<String> LAPIS_FONT_FILES = List.of(
            "SourceHanSerifCN-Bold.ttf",
            "SourceHanSansCN-Regular.ttf",
            "SourceHanSansCN-Medium.ttf",
            "SourceHanSansCN-Bold.ttf",
            "JetBrainsMono-Regular.ttf",
            "iconfont.ttf"
    );

    private final ResumeStorageRouter resumeStorageService;

    public LapisMarkdownExportService(ResumeStorageRouter resumeStorageService) {
        this.resumeStorageService = resumeStorageService;
    }

    public boolean supports(String templateTitle) {
        return TECH_TEMPLATE_TITLE.equals(templateTitle);
    }

    public byte[] exportResume(ResumeDocumentData resume) {
        String markdown = buildMarkdown(resume);
        String html = renderHtml(markdown);
        return printHtmlToPdf(html);
    }

    public String buildMarkdown(ResumeDocumentData resume) {
        String template = loadResource(TEMPLATE_RESOURCE);
        return template
                .replace("{{profileHeader}}", renderProfileHeader(resume))
                .replace("{{summary}}", safe(resume.summary()))
                .replace("{{educationEntries}}", renderEducation(educationItems(resume)))
                .replace("{{workSection}}", renderWorkSection(resume.work()))
                .replace("{{projectSection}}", renderProjectSection(resume.projects()))
                .replace("{{skillEntries}}", renderSkills(resume.skills()));
    }

    private String renderHtml(String markdown) {
        Parser parser = Parser.builder().build();
        HtmlRenderer renderer = HtmlRenderer.builder().build();
        String body = renderer.render(parser.parse(markdown));
        return """
                <!doctype html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <link rel="stylesheet" href="lapis-cv/styles/main.css">
                  <link rel="stylesheet" href="lapis-cv/styles/lapis-cv-serif.css">
                  <style>
                    @page { size: A4; margin: 13mm 15mm; }
                    .resume-profile {
                      margin: 0 1mm 6mm;
                    }
                    .resume-profile.with-photo {
                      display: grid;
                      min-height: 36mm;
                      grid-template-columns: minmax(0, 1fr) 28mm;
                      gap: 8mm;
                      align-items: start;
                    }
                    .resume-profile h1 {
                      margin: 3mm 0 0;
                      padding: 1mm 0 0;
                    }
                    .resume-profile blockquote {
                      margin: 0;
                    }
                    .resume-profile blockquote p {
                      text-align: left;
                    }
                    .resume-photo {
                      width: 28mm;
                      height: 36mm;
                      margin: 0;
                      border: 1px solid #d5dbe7;
                      overflow: hidden;
                      background: #fff;
                    }
                    .resume-photo img {
                      width: 100%;
                      height: 100%;
                      object-fit: cover;
                      display: block;
                    }
                  </style>
                </head>
                <body>
                  {{body}}
                </body>
                </html>
                """.replace("{{body}}", body);
    }

    private byte[] printHtmlToPdf(String html) {
        Path tempDirectory = null;
        try {
            tempDirectory = Files.createTempDirectory("resumemate-lapiscv-");
            Path htmlFile = tempDirectory.resolve("resume.html");
            Path pdfFile = tempDirectory.resolve("resume.pdf");
            copyLapisAssets(tempDirectory);
            Files.writeString(htmlFile, html, StandardCharsets.UTF_8);

            List<String> command = new ArrayList<>();
            command.add(resolveBrowserExecutable());
            command.add("--headless=new");
            command.add("--disable-gpu");
            command.add("--no-sandbox");
            command.add("--disable-dev-shm-usage");
            command.add("--no-pdf-header-footer");
            command.add("--print-to-pdf-no-header");
            command.add("--print-to-pdf=" + pdfFile.toAbsolutePath());
            command.add(htmlFile.toUri().toString());

            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(Duration.ofSeconds(40).toSeconds(), TimeUnit.SECONDS);
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!finished) {
                process.destroyForcibly();
                throw new IllegalStateException("Chromium 导出 PDF 超时");
            }
            if (process.exitValue() != 0) {
                throw new IllegalStateException("Chromium 导出 PDF 失败: " + output);
            }
            if (!Files.isRegularFile(pdfFile)) {
                throw new IllegalStateException("Chromium 未生成 PDF 文件: " + output);
            }
            return Files.readAllBytes(pdfFile);
        } catch (IOException exception) {
            throw new IllegalStateException("导出 LapisCV PDF 失败", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("导出 LapisCV PDF 被中断", exception);
        } finally {
            deleteQuietly(tempDirectory);
        }
    }

    private void copyLapisAssets(Path tempDirectory) throws IOException {
        copyResource(LAPIS_RESOURCE_ROOT + "/styles/main.css", tempDirectory.resolve("lapis-cv/styles/main.css"));
        copyResource(LAPIS_RESOURCE_ROOT + "/styles/lapis-cv.css", tempDirectory.resolve("lapis-cv/styles/lapis-cv.css"));
        copyResource(LAPIS_RESOURCE_ROOT + "/styles/lapis-cv-serif.css", tempDirectory.resolve("lapis-cv/styles/lapis-cv-serif.css"));
        for (String fontFile : LAPIS_FONT_FILES) {
            copyResource(LAPIS_RESOURCE_ROOT + "/fonts/" + fontFile, tempDirectory.resolve("lapis-cv/fonts/" + fontFile));
        }
    }

    private void copyResource(String resourcePath, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (input == null) {
                throw new IllegalStateException("未找到资源: " + resourcePath);
            }
            Files.copy(input, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String resolveBrowserExecutable() {
        String configuredPath = System.getenv("RESUMEMATE_CHROME_PATH");
        List<String> candidates = new ArrayList<>();
        if (configuredPath != null && !configuredPath.isBlank()) {
            candidates.add(configuredPath);
        }
        candidates.add("C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe");
        candidates.add("C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe");
        candidates.add("C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe");
        candidates.add("C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe");

        return candidates.stream()
                .map(Path::of)
                .filter(Files::isRegularFile)
                .map(Path::toString)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("未找到 Chrome 或 Edge，请配置 RESUMEMATE_CHROME_PATH"));
    }

    private String loadResource(String resourcePath) {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (input == null) {
                throw new IllegalStateException("未找到资源: " + resourcePath);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("读取资源失败: " + resourcePath, exception);
        }
    }

    private String renderProfileHeader(ResumeDocumentData resume) {
        String photo = renderPhoto(resume);
        String className = photo.isBlank() ? "resume-profile" : "resume-profile with-photo";
        return """
                <section class="%s">
                    <div class="resume-profile-main">
                        <h1>%s</h1>
                        %s
                    </div>
                    %s
                </section>
                """.formatted(
                className,
                escapeHtml(resume == null ? "" : resume.name()),
                renderContactsHtml(resume == null ? List.of() : resume.contacts()),
                photo
        ).trim();
    }

    private String renderContactsHtml(List<String> contacts) {
        List<String> values = contacts == null ? List.of() : contacts.stream()
                .filter(value -> value != null && !value.isBlank())
                .toList();
        if (values.isEmpty()) {
            return "";
        }
        String[] icons = {"&#xe60f;", "&#xe7ca;", "&#xe8ae;", "&#xe600;"};
        List<String> items = new ArrayList<>();
        for (int index = 0; index < values.size(); index++) {
            String icon = icons[Math.min(index, icons.length - 1)];
            items.add("<span class=\"icon\">" + icon + "</span> " + renderContactValueHtml(values.get(index)));
        }
        return "<blockquote><p>" + String.join("&emsp;&emsp;", items) + "</p></blockquote>";
    }

    private String renderContactValueHtml(String value) {
        String cleanValue = safe(value);
        if (cleanValue.startsWith("http://") || cleanValue.startsWith("https://")) {
            return "<a href=\"" + escapeAttribute(cleanValue) + "\">" + escapeHtml(cleanValue) + "</a>";
        }
        if (cleanValue.contains(".com/") || cleanValue.startsWith("github.com/")) {
            String href = cleanValue.startsWith("http") ? cleanValue : "https://" + cleanValue;
            return "<a href=\"" + escapeAttribute(href) + "\">" + escapeHtml(cleanValue) + "</a>";
        }
        return "<code>" + escapeHtml(cleanValue) + "</code>";
    }

    private String renderContacts(List<String> contacts) {
        List<String> values = contacts == null ? List.of() : contacts.stream()
                .filter(value -> value != null && !value.isBlank())
                .toList();
        if (values.isEmpty()) {
            return "";
        }
        String[] icons = {"&#xe60f;", "&#xe7ca;", "&#xe8ae;", "&#xe600;"};
        List<String> lines = new ArrayList<>();
        for (int index = 0; index < values.size(); index++) {
            String icon = icons[Math.min(index, icons.length - 1)];
            lines.add("> <span class=\"icon\">" + icon + "</span> " + renderContactValue(values.get(index)) + "&emsp;&emsp;");
        }
        return String.join("\n", lines);
    }

    private String renderContactValue(String value) {
        String cleanValue = safe(value);
        if (cleanValue.startsWith("http://") || cleanValue.startsWith("https://")) {
            return "[" + cleanValue + "](" + cleanValue + ")";
        }
        if (cleanValue.contains(".com/") || cleanValue.startsWith("github.com/")) {
            String href = cleanValue.startsWith("http") ? cleanValue : "https://" + cleanValue;
            return "[" + cleanValue + "](" + href + ")";
        }
        return "`" + cleanValue + "`";
    }

    private String renderPhoto(ResumeDocumentData resume) {
        String source = photoSource(resume);
        if (source.isBlank()) {
            return "";
        }
        return "<div class=\"resume-photo\"><img src=\"" + escapeAttribute(source) + "\" alt=\"profile photo\"></div>";
    }

    private String photoSource(ResumeDocumentData resume) {
        if (resume == null) {
            return "";
        }
        String storageKey = safe(resume.photoStorageKey()).trim();
        if (!storageKey.isBlank()) {
            try {
                byte[] content = resumeStorageService.read(storageKey);
                return "data:" + contentTypeOf(content, resume.photoUrl()) + ";base64," + Base64.getEncoder().encodeToString(content);
            } catch (RuntimeException ignored) {
            }
        }
        String photoUrl = safe(resume.photoUrl()).trim();
        if (photoUrl.startsWith("data:image/") || photoUrl.startsWith("http://") || photoUrl.startsWith("https://")) {
            return photoUrl;
        }
        return "";
    }

    private String contentTypeOf(byte[] content, String fallbackUrl) {
        if (content != null && content.length >= 12) {
            if ((content[0] & 0xff) == 0x89 && content[1] == 0x50 && content[2] == 0x4e && content[3] == 0x47) {
                return "image/png";
            }
            if (content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                    && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
                return "image/webp";
            }
        }
        String url = safe(fallbackUrl).toLowerCase();
        if (url.startsWith("data:image/")) {
            int end = url.indexOf(';');
            return end > 5 ? url.substring(5, end) : "image/jpeg";
        }
        if (url.endsWith(".png")) {
            return "image/png";
        }
        if (url.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    private String renderEducation(List<Education> educations) {
        if (educations == null || educations.isEmpty()) {
            return "";
        }
        return educations.stream()
                .filter(this::hasEducationContent)
                .map(education -> """
                        <div class="entry-title">
                            <h3>%s - %s</h3>
                            <p>%s</p>
                        </div>
                        """.formatted(safe(education.school()), safe(education.major()), safe(education.period())).trim())
                .filter(value -> !value.isBlank())
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
    }

    private List<Education> educationItems(ResumeDocumentData resume) {
        if (resume == null) {
            return List.of();
        }
        if (resume.educations() != null && !resume.educations().isEmpty()) {
            return resume.educations();
        }
        return resume.education() == null ? List.of() : List.of(resume.education());
    }

    private boolean hasEducationContent(Education education) {
        return education != null && !(safe(education.school()).isBlank()
                && safe(education.major()).isBlank()
                && safe(education.period()).isBlank());
    }

    private String renderWorkSection(List<WorkItem> work) {
        if (work == null || work.isEmpty()) {
            return "";
        }
        StringBuilder section = new StringBuilder("## &#xe618; 工作经验\n");
        for (WorkItem item : work) {
            section.append('\n')
                    .append(renderEntry(safe(item.role()) + " - " + safe(item.company()), item.period(), "", item.bullets()))
                    .append('\n');
        }
        return section.toString().trim();
    }

    private String renderProjectSection(List<ProjectItem> projects) {
        if (projects == null || projects.isEmpty()) {
            return "";
        }
        StringBuilder section = new StringBuilder("## &#xe635; 项目经历\n");
        for (ProjectItem item : projects) {
            section.append('\n')
                    .append(renderEntry(item.name(), item.period(), item.role(), item.bullets()))
                    .append('\n');
        }
        return section.toString().trim();
    }

    private String renderEntry(String title, String period, String role, List<String> bullets) {
        StringBuilder entry = new StringBuilder("""
                <div class="entry-title">
                    <h3>%s</h3>
                    <p>%s</p>
                </div>
                """.formatted(safe(title), safe(period)).trim());
        if (role != null && !role.isBlank()) {
            entry.append('\n').append(safe(role));
        }
        for (String bullet : bullets == null ? List.<String>of() : bullets) {
            if (bullet != null && !bullet.isBlank()) {
                entry.append('\n').append("- ").append(safe(bullet));
            }
        }
        return entry.toString();
    }

    private String renderSkills(List<String> skills) {
        List<String> values = skills == null ? List.of() : skills.stream()
                .filter(value -> value != null && !value.isBlank())
                .toList();
        if (values.isEmpty()) {
            return "";
        }
        StringBuilder content = new StringBuilder();
        for (String skill : values) {
            content.append("- ").append(safe(skill)).append('\n');
        }
        return content.toString().trim();
    }

    private String safe(String value) {
        return value == null ? "" : value.replace("\r", "");
    }

    private String escapeHtml(String value) {
        return safe(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String escapeAttribute(String value) {
        return safe(value)
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private void deleteQuietly(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }
        try (var paths = Files.walk(path)) {
            paths.sorted((left, right) -> right.getNameCount() - left.getNameCount())
                    .forEach(item -> {
                        try {
                            Files.deleteIfExists(item);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }
}
