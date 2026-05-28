package top.codeflux.resumeMate.service.storage;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.ObjectMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;

@Component
public class AliyunOssResumeStorageService implements ResumeStorageService {

    private final String endpoint;
    private final String bucket;
    private final String accessKeyId;
    private final String accessKeySecret;
    private final String objectPrefix;
    private final String publicBaseUrl;

    public AliyunOssResumeStorageService(
            @Value("${resumemate.upload.oss.endpoint:}") String endpoint,
            @Value("${resumemate.upload.oss.bucket:}") String bucket,
            @Value("${resumemate.upload.oss.access-key-id:}") String accessKeyId,
            @Value("${resumemate.upload.oss.access-key-secret:}") String accessKeySecret,
            @Value("${resumemate.upload.oss.object-prefix:resumes}") String objectPrefix,
            @Value("${resumemate.upload.oss.public-base-url:}") String publicBaseUrl
    ) {
        this.endpoint = clean(endpoint);
        this.bucket = clean(bucket);
        this.accessKeyId = clean(accessKeyId);
        this.accessKeySecret = clean(accessKeySecret);
        this.objectPrefix = clean(objectPrefix);
        this.publicBaseUrl = clean(publicBaseUrl);
    }

    @Override
    public StorageResult upload(String objectName, byte[] content, String contentType) {
        validateConfig();
        String storageKey = objectKey(objectName);
        OSS ossClient = client();
        try {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(content.length);
            metadata.setContentType(contentType == null || contentType.isBlank() ? "application/octet-stream" : contentType);
            ossClient.putObject(bucket, storageKey, new ByteArrayInputStream(content), metadata);
            return new StorageResult(type(), storageKey, resolvePublicUrl(storageKey));
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public byte[] read(String storageKey) {
        validateConfig();
        OSS ossClient = client();
        try (OSSObject object = ossClient.getObject(bucket, storageKey)) {
            return object.getObjectContent().readAllBytes();
        } catch (IOException error) {
            throw new IllegalStateException("读取 OSS 简历文件失败", error);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        validateConfig();
        OSS ossClient = client();
        try {
            ossClient.deleteObject(bucket, storageKey);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public String type() {
        return "oss";
    }

    private OSS client() {
        return new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
    }

    private String objectKey(String objectName) {
        String name = clean(objectName).replace("\\", "/").replaceAll("^/+", "");
        String prefix = objectPrefix.replace("\\", "/").replaceAll("^/+", "").replaceAll("/+$", "");
        return prefix.isBlank() ? name : prefix + "/" + name;
    }

    private String resolvePublicUrl(String storageKey) {
        if (publicBaseUrl.isBlank()) {
            return "";
        }
        return publicBaseUrl.replaceAll("/+$", "") + "/" + storageKey;
    }

    private void validateConfig() {
        if (endpoint.isBlank() || bucket.isBlank() || accessKeyId.isBlank() || accessKeySecret.isBlank()) {
            throw new IllegalStateException("OSS上传已启用，但 endpoint/bucket/access-key-id/access-key-secret 未配置完整");
        }
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
