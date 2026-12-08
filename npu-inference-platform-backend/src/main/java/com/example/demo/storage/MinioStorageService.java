package com.example.demo.storage;

import com.example.demo.exception.BusinessException;
import com.example.demo.observability.ModelForgeMetrics;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * MinIO / S3-compatible object storage service supporting SHA-256 content addressing and presigned URLs.
 */
@Service
public class MinioStorageService {

    private final MinioProperties properties;
    private final ModelForgeMetrics metrics;
    private volatile MinioClient cachedClient;

    public MinioStorageService(MinioProperties properties) {
        this(properties, (ModelForgeMetrics) null);
    }

    @Autowired
    public MinioStorageService(MinioProperties properties, ObjectProvider<ModelForgeMetrics> metricsProvider) {
        this(properties, metricsProvider == null ? null : metricsProvider.getIfAvailable());
    }

    public MinioStorageService(MinioProperties properties, ModelForgeMetrics metrics) {
        this.properties = properties;
        this.metrics = metrics;
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public StoredObjectVO uploadBytes(String objectKey, byte[] data, String contentType) {
        if (objectKey == null || objectKey.isBlank()) {
            throw new BusinessException("objectKey 不能为空");
        }
        byte[] payload = data == null ? new byte[0] : data;
        String sha256 = sha256Hex(payload);
        if (!properties.isEnabled()) {
            return new StoredObjectVO(properties.getBucket(), objectKey, sha256, payload.length, "");
        }

        try {
            MinioClient client = getClient();
            ensureBucketExists(client);

            String resolvedContentType = (contentType == null || contentType.isBlank())
                    ? "application/octet-stream"
                    : contentType;

            try (ByteArrayInputStream in = new ByteArrayInputStream(payload)) {
                client.putObject(
                        PutObjectArgs.builder()
                                .bucket(properties.getBucket())
                                .object(objectKey)
                                .stream(in, payload.length, -1)
                                .contentType(resolvedContentType)
                                .build()
                );
            }

            String url = getPresignedUrl(objectKey, properties.getPresignExpirySeconds());
            if (metrics != null) {
                metrics.recordMinioUpload(false);
            }
            return new StoredObjectVO(properties.getBucket(), objectKey, sha256, payload.length, url);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("上传对象到 MinIO 失败：" + e.getMessage());
        }
    }

    public boolean objectExists(String objectKey) {
        if (!properties.isEnabled() || objectKey == null || objectKey.isBlank()) {
            return false;
        }
        try {
            MinioClient client = getClient();
            ensureBucketExists(client);
            return objectExists(client, objectKey);
        } catch (Exception e) {
            throw new BusinessException("检查 MinIO 对象是否存在失败：" + e.getMessage());
        }
    }

    /**
     * Uploads payload under a SHA-256 content-addressed key (`<prefix>/<sha256><ext>`), skipping putObject if present.
     */
    public StoredObjectVO uploadContentAddressed(String prefix, String filename, byte[] data, String contentType) {
        byte[] payload = data == null ? new byte[0] : data;
        String sha256 = sha256Hex(payload);
        String normalizedPrefix = (prefix == null || prefix.isBlank())
                ? "models/sha256"
                : prefix.replaceAll("^/+|/+$", "");
        String ext = extractSafeExtension(filename);
        String objectKey = normalizedPrefix + "/" + sha256 + ext;

        if (!properties.isEnabled()) {
            return new StoredObjectVO(properties.getBucket(), objectKey, sha256, payload.length, "", false);
        }

        try {
            MinioClient client = getClient();
            ensureBucketExists(client);
            boolean exists = objectExists(client, objectKey);
            if (!exists) {
                String resolvedContentType = (contentType == null || contentType.isBlank())
                        ? "application/octet-stream"
                        : contentType;
                try (ByteArrayInputStream in = new ByteArrayInputStream(payload)) {
                    client.putObject(
                            PutObjectArgs.builder()
                                    .bucket(properties.getBucket())
                                    .object(objectKey)
                                    .stream(in, payload.length, -1)
                                    .contentType(resolvedContentType)
                                    .build()
                    );
                }
            }
            String url = getPresignedUrl(objectKey, properties.getPresignExpirySeconds());
            if (metrics != null) {
                metrics.recordMinioUpload(exists);
            }
            return new StoredObjectVO(properties.getBucket(), objectKey, sha256, payload.length, url, exists);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("上传内容寻址对象到 MinIO 失败：" + e.getMessage());
        }
    }

    private boolean objectExists(MinioClient client, String objectKey) throws Exception {
        try {
            client.statObject(
                    StatObjectArgs.builder()
                            .bucket(properties.getBucket())
                            .object(objectKey)
                            .build()
            );
            return true;
        } catch (ErrorResponseException e) {
            String code = e.errorResponse() == null ? "" : e.errorResponse().code();
            if ("NoSuchKey".equals(code) || "NoSuchObject".equals(code) || "NoSuchBucket".equals(code)) {
                return false;
            }
            throw e;
        }
    }

    private static String extractSafeExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }
        int dotIdx = filename.lastIndexOf('.');
        if (dotIdx < 0 || dotIdx == filename.length() - 1) {
            return "";
        }
        String rawExt = filename.substring(dotIdx).replaceAll("[^a-zA-Z0-9.]", "").toLowerCase();
        return rawExt.length() > 16 ? "" : rawExt;
    }

    public byte[] downloadBytes(String objectKey) {
        if (!properties.isEnabled()) {
            throw new BusinessException("MinIO 未启用，无法下载对象：" + objectKey);
        }
        if (objectKey == null || objectKey.isBlank()) {
            throw new BusinessException("objectKey 不能为空");
        }
        try (InputStream in = getClient().getObject(
                GetObjectArgs.builder()
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new BusinessException("从 MinIO 读取对象失败：" + e.getMessage());
        }
    }

    public String getPresignedUrl(String objectKey, int expirySeconds) {
        if (!properties.isEnabled()) {
            return "";
        }
        if (objectKey == null || objectKey.isBlank()) {
            throw new BusinessException("objectKey 不能为空");
        }
        int ttl = expirySeconds > 0 ? expirySeconds : properties.getPresignExpirySeconds();
        try {
            return getClient().getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(properties.getBucket())
                            .object(objectKey)
                            .expiry(ttl, TimeUnit.SECONDS)
                            .build()
            );
        } catch (Exception e) {
            throw new BusinessException("生成 MinIO 预签名链接失败：" + e.getMessage());
        }
    }

    public Map<String, Object> healthCheck() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", properties.isEnabled());
        result.put("endpoint", properties.getEndpoint());
        result.put("bucket", properties.getBucket());
        if (!properties.isEnabled()) {
            result.put("status", "DISABLED");
            return result;
        }
        try {
            MinioClient client = getClient();
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(properties.getBucket()).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(properties.getBucket()).build());
            }
            result.put("status", "UP");
            result.put("bucketReady", true);
        } catch (Exception e) {
            result.put("status", "DOWN");
            result.put("bucketReady", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    private MinioClient getClient() {
        MinioClient client = cachedClient;
        if (client == null) {
            synchronized (this) {
                client = cachedClient;
                if (client == null) {
                    client = MinioClient.builder()
                            .endpoint(properties.getEndpoint())
                            .credentials(properties.getAccessKey(), properties.getSecretKey())
                            .build();
                    cachedClient = client;
                }
            }
        }
        return client;
    }

    private void ensureBucketExists(MinioClient client) throws Exception {
        boolean exists = client.bucketExists(
                BucketExistsArgs.builder().bucket(properties.getBucket()).build()
        );
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket(properties.getBucket()).build());
        }
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data == null ? new byte[0] : data);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new BusinessException("计算 SHA-256 失败：" + e.getMessage());
        }
    }
}
