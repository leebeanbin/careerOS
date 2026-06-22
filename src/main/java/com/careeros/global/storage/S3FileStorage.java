package com.careeros.global.storage;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "s3")
@Slf4j
public class S3FileStorage implements FileStorage {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Value("${app.storage.s3-bucket}")
    private String bucket;

    private final S3Client s3Client;

    public S3FileStorage(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public StoredFile store(Long userId, String subfolder, String originalFilename,
                            byte[] content, String contentType) {
        String date = LocalDate.now().format(DATE_FMT);
        String uuid8 = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String ext = originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf('.')) : "";
        String key = subfolder + "/" + userId + "/" + date + "-" + uuid8 + ext;

        try {
            s3Client.putObject(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(contentType)
                            .contentLength((long) content.length)
                            .build(),
                    RequestBody.fromBytes(content));
            log.debug("Stored file to S3: key={} bytes={}", key, content.length);
            return new StoredFile(key, contentType, content.length);
        } catch (S3Exception e) {
            log.error("Failed to store file to S3: key={} error={}", key, e.getMessage());
            throw new DomainException(ErrorCode.FILE_STORAGE_FAILED);
        }
    }

    @Override
    public byte[] retrieve(String key) {
        try {
            return s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build()).asByteArray();
        } catch (NoSuchKeyException e) {
            throw new DomainException(ErrorCode.RESOURCE_NOT_FOUND, "파일을 찾을 수 없습니다: " + key);
        } catch (S3Exception e) {
            log.error("Failed to retrieve file from S3: key={} error={}", key, e.getMessage());
            throw new DomainException(ErrorCode.FILE_STORAGE_FAILED);
        }
    }

    @Override
    public void delete(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
        } catch (S3Exception e) {
            log.warn("Failed to delete file from S3: key={} error={}", key, e.getMessage());
        }
    }
}
