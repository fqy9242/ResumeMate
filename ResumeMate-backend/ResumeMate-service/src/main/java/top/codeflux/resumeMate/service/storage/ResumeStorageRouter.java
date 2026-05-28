package top.codeflux.resumeMate.service.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ResumeStorageRouter implements ResumeStorageService {

    private final String uploadType;
    private final LocalResumeStorageService localStorageService;
    private final AliyunOssResumeStorageService ossStorageService;

    public ResumeStorageRouter(
            @Value("${resumemate.upload.type:local}") String uploadType,
            LocalResumeStorageService localStorageService,
            AliyunOssResumeStorageService ossStorageService
    ) {
        this.uploadType = uploadType == null ? "local" : uploadType.trim().toLowerCase();
        this.localStorageService = localStorageService;
        this.ossStorageService = ossStorageService;
    }

    @Override
    public StorageResult upload(String objectName, byte[] content, String contentType) {
        return delegate().upload(objectName, content, contentType);
    }

    @Override
    public byte[] read(String storageKey) {
        return delegate().read(storageKey);
    }

    @Override
    public void delete(String storageKey) {
        delegate().delete(storageKey);
    }

    @Override
    public String type() {
        return delegate().type();
    }

    private ResumeStorageService delegate() {
        if ("oss".equals(uploadType)) {
            return ossStorageService;
        }
        if ("local".equals(uploadType)) {
            return localStorageService;
        }
        throw new IllegalStateException("不支持的上传服务类型：" + uploadType);
    }
}
