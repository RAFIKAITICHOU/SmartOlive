package com.olive.platform.image.service;

import com.olive.platform.image.exception.StorageException;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class MinioObjectStorageService implements ObjectStorageService {

    private static final Logger log = LoggerFactory.getLogger(MinioObjectStorageService.class);

    private final MinioClient minioClient;
    private final String bucketName;
    private final AtomicBoolean bucketChecked = new AtomicBoolean(false);

    public MinioObjectStorageService(
            MinioClient minioClient,
            @Value("${app.minio.bucket:olive-plant-images}") String bucketName
    ) {
        this.minioClient = minioClient;
        this.bucketName = bucketName;
    }

    @Override
    public void upload(String objectKey, byte[] content, String contentType) {
        ensurePrivateBucketExists();
        try (InputStream stream = new ByteArrayInputStream(content)) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .stream(stream, content.length, -1)
                            .contentType(contentType)
                            .build()
            );
            log.info("Stored plant image in MinIO bucket={} objectKey={}", bucketName, objectKey);
        } catch (Exception ex) {
            throw new StorageException("Failed to upload object to MinIO: " + objectKey, ex);
        }
    }

    @Override
    public byte[] download(String objectKey) {
        try (InputStream stream = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectKey)
                        .build())) {
            return stream.readAllBytes();
        } catch (Exception ex) {
            throw new StorageException("Failed to download object from MinIO: " + objectKey, ex);
        }
    }

    private void ensurePrivateBucketExists() {
        if (bucketChecked.get()) {
            return;
        }
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
                log.info("Created private MinIO bucket: {}", bucketName);
            }
            bucketChecked.set(true);
        } catch (Exception ex) {
            throw new StorageException("Failed to verify or create MinIO bucket: " + bucketName, ex);
        }
    }
}
