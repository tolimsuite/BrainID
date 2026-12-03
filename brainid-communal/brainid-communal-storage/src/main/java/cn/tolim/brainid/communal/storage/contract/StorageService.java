package cn.tolim.brainid.communal.storage.contract;

import java.io.InputStream;
import java.time.Duration;

public interface StorageService {

    StorageObject upload(StorageUploadRequest request);

    InputStream download(String bucket, String key);

    void delete(String bucket, String key);

    String generatePresignedUrl(String bucket, String key, Duration expiry);
}
