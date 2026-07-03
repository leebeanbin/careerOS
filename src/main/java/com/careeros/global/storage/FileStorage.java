package com.careeros.global.storage;

public interface FileStorage {
    StoredFile store(Long userId, String subfolder, String originalFilename, byte[] content, String contentType);
    byte[] retrieve(String key);
    void delete(String key);

    /**
     * Extension from a user-supplied filename, restricted to alphanumerics.
     * Raw {@code substring(lastIndexOf('.'))} lets "x./../../etc" traverse out
     * of the storage root — anything not matching [a-zA-Z0-9]{1,10} is dropped.
     */
    static String safeExtension(String originalFilename) {
        if (originalFilename == null) return "";
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0) return "";
        String raw = originalFilename.substring(dot + 1);
        return raw.matches("[a-zA-Z0-9]{1,10}") ? "." + raw.toLowerCase() : "";
    }
}
