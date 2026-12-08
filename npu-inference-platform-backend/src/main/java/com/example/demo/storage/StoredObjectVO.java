package com.example.demo.storage;

/**
 * Metadata returned after storing an object in MinIO.
 */
public record StoredObjectVO(
        String bucket,
        String objectKey,
        String sha256,
        long size,
        String presignedUrl,
        boolean deduplicated
) {
    public StoredObjectVO(String bucket,
                          String objectKey,
                          String sha256,
                          long size,
                          String presignedUrl) {
        this(bucket, objectKey, sha256, size, presignedUrl, false);
    }
}
