package com.careeros.global.storage;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
@Slf4j
public class LocalFileStorage implements FileStorage {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Value("${app.storage.local-base-path}")
    private String basePath;

    @Override
    public StoredFile store(Long userId, String subfolder, String originalFilename, byte[] content, String contentType) {
        String date = LocalDate.now().format(DATE_FMT);
        String uuid8 = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String ext = originalFilename.contains(".") ? originalFilename.substring(originalFilename.lastIndexOf('.')) : "";
        String key = subfolder + "/" + userId + "/" + date + "-" + uuid8 + ext;

        try {
            Path target = Path.of(basePath, key);
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            log.debug("Stored file: key={} bytes={}", key, content.length);
            return new StoredFile(key, contentType, content.length);
        } catch (IOException e) {
            log.error("Failed to store file: key={}", key, e);
            throw new DomainException(ErrorCode.FILE_STORAGE_FAILED);
        }
    }

    @Override
    public byte[] retrieve(String key) {
        try {
            return Files.readAllBytes(Path.of(basePath, key));
        } catch (IOException e) {
            throw new DomainException(ErrorCode.RESOURCE_NOT_FOUND, "파일을 찾을 수 없습니다: " + key);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(Path.of(basePath, key));
        } catch (IOException e) {
            log.warn("Failed to delete file: key={}", key, e);
        }
    }
}
