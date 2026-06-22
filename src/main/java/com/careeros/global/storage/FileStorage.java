package com.careeros.global.storage;

public interface FileStorage {
    StoredFile store(Long userId, String subfolder, String originalFilename, byte[] content, String contentType);
    byte[] retrieve(String key);
    void delete(String key);
}
