package cn.tolim.brainid.communal.storage.contract;

import java.io.InputStream;

public record StorageUploadRequest(
        String bucket,
        String key,
        String contentType,
        InputStream content,
        long size) {

    public StorageUploadRequest {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("bucket must not be blank");
        }
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        if (size < 0) {
            throw new IllegalArgumentException("size must not be negative: " + size);
        }
    }
}
