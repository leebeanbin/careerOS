package com.careeros.global.storage;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FileStorageTest {

    @Test
    void safeExtension_normalFilename_returnsLowercasedExt() {
        assertThat(FileStorage.safeExtension("resume.PDF")).isEqualTo(".pdf");
        assertThat(FileStorage.safeExtension("이력서.docx")).isEqualTo(".docx");
    }

    @Test
    void safeExtension_noExtension_returnsEmpty() {
        assertThat(FileStorage.safeExtension("README")).isEmpty();
        assertThat(FileStorage.safeExtension(null)).isEmpty();
    }

    @Test
    void safeExtension_pathTraversalPayload_dropped() {
        assertThat(FileStorage.safeExtension("x./../../../tmp/evil")).isEmpty();
        assertThat(FileStorage.safeExtension("a.b/c")).isEmpty();
        assertThat(FileStorage.safeExtension("shell.sh;rm -rf")).isEmpty();
        assertThat(FileStorage.safeExtension("dot-ending.")).isEmpty();
    }

    @Test
    void localStore_traversalFilename_staysUnderBasePath() throws Exception {
        Path base = Files.createTempDirectory("storage-test");
        LocalFileStorage storage = new LocalFileStorage();
        ReflectionTestUtils.setField(storage, "basePath", base.toString());

        StoredFile stored = storage.store(1L, "resumes", "cv./../../escape", "data".getBytes(), "application/pdf");

        Path resolved = Path.of(base.toString(), stored.key()).normalize();
        assertThat(resolved.startsWith(base)).isTrue();
        assertThat(storage.retrieve(stored.key())).isEqualTo("data".getBytes());
    }
}
