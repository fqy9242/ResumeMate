package top.codeflux.resumeMate.service.storage;

public interface ResumeStorageService {

    StorageResult upload(String objectName, byte[] content, String contentType);

    byte[] read(String storageKey);

    void delete(String storageKey);

    String type();

    record StorageResult(String storageType, String storageKey, String fileUrl) {
    }
}
