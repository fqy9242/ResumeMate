package top.codeflux.resumeMate.service.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class LocalResumeStorageService implements ResumeStorageService {

    private final Path rootPath;
    private final String publicBaseUrl;

    public LocalResumeStorageService(
            @Value("${resumemate.upload.local.root-path:uploads/resumes}") String rootPath,
            @Value("${resumemate.upload.local.public-base-url:}") String publicBaseUrl
    ) {
        this.rootPath = Path.of(rootPath).toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl == null ? "" : publicBaseUrl.trim();
    }

    @Override
    public StorageResult upload(String objectName, byte[] content, String contentType) {
        String storageKey = sanitizeObjectName(objectName);
        Path target = rootPath.resolve(storageKey).normalize();
        if (!target.startsWith(rootPath)) {
            throw new IllegalArgumentException("非法文件路径");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException error) {
            throw new IllegalStateException("本地简历文件保存失败", error);
        }
        return new StorageResult(type(), storageKey, resolvePublicUrl(storageKey));
    }

    @Override
    public byte[] read(String storageKey) {
        Path target = rootPath.resolve(sanitizeObjectName(storageKey)).normalize();
        if (!target.startsWith(rootPath)) {
            throw new IllegalArgumentException("非法文件路径");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException error) {
            throw new IllegalStateException("读取本地简历文件失败", error);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Path target = rootPath.resolve(sanitizeObjectName(storageKey)).normalize();
        if (!target.startsWith(rootPath)) {
            return;
        }
        try {
            if (!Files.deleteIfExists(target)) {
                return;
            }
            cleanupEmptyParents(target.getParent());
        } catch (IOException error) {
            throw new IllegalStateException("删除本地简历文件失败", error);
        }
    }

    @Override
    public String type() {
        return "local";
    }

    private String resolvePublicUrl(String storageKey) {
        if (publicBaseUrl.isBlank()) {
            return "";
        }
        return publicBaseUrl.replaceAll("/+$", "") + "/" + storageKey.replace("\\", "/");
    }

    private String sanitizeObjectName(String objectName) {
        String value = objectName == null ? "" : objectName.trim().replace("\\", "/");
        value = value.replaceAll("^/+", "");
        return value.isBlank() ? "resume.pdf" : value;
    }

    private void cleanupEmptyParents(Path start) throws IOException {
        Path current = start;
        while (current != null && !current.equals(rootPath) && current.startsWith(rootPath)) {
            if (!Files.exists(current)) {
                return;
            }
            try (var children = Files.list(current)) {
                if (children.findAny().isPresent()) {
                    return;
                }
            }
            Files.deleteIfExists(current);
            current = current.getParent();
        }
    }
}
