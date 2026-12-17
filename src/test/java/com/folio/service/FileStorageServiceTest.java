package com.folio.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("unit")
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void acceptsAllowedDocumentExtensions() {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "attachment", "ders_notu.pdf", "application/pdf", "PDF content".getBytes()
        );

        FileStorageService.StoredFile stored = storage.storeNoteAttachment(file);

        assertEquals("ders_notu.pdf", stored.originalName());
        assertNotNull(storage.loadAsResource(stored.storedName()));
    }

    @Test
    void rejectsDisallowedExecutableExtension() {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        MockMultipartFile exe = new MockMultipartFile(
                "attachment", "virus.exe", "application/octet-stream", "MZ".getBytes()
        );

        assertThrows(IllegalArgumentException.class, () -> storage.storeNoteAttachment(exe));
    }

    @Test
    void rejectsEmptyFile() {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        MockMultipartFile empty = new MockMultipartFile("attachment", "bos.txt", "text/plain", new byte[0]);

        assertThrows(IllegalArgumentException.class, () -> storage.storeNoteAttachment(empty));
    }
}
