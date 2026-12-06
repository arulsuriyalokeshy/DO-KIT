package com.dokit.upload.service;

import com.dokit.common.exception.BadRequestException;
import com.dokit.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalStorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new LocalStorageService();
        ReflectionTestUtils.setField(storageService, "localPath", tempDir.toString());
        storageService.init();
    }

    @Test
    void storeRetrieveAndDelete_shouldWorkEndToEnd() throws Exception {
        byte[] content = "DOKit sample file content".getBytes(StandardCharsets.UTF_8);
        storageService.store("documents", "u1/d1/sample.txt",
                new ByteArrayInputStream(content), content.length, "text/plain");

        assertTrue(storageService.exists("documents", "u1/d1/sample.txt"));

        try (InputStream in = storageService.retrieve("documents", "u1/d1/sample.txt")) {
            String read = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertEquals("DOKit sample file content", read);
        }

        storageService.delete("documents", "u1/d1/sample.txt");
        assertFalse(storageService.exists("documents", "u1/d1/sample.txt"));
    }

    @Test
    void retrieve_missingFile_shouldThrowNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> storageService.retrieve("documents", "nonexistent.txt"));
    }

    @Test
    void store_pathTraversal_shouldThrowBadRequest() {
        byte[] content = "x".getBytes(StandardCharsets.UTF_8);
        assertThrows(BadRequestException.class, () ->
                storageService.store("documents", "../../evil.txt",
                        new ByteArrayInputStream(content), content.length, "text/plain"));
    }
}
