package io.github.isysdcore.genericAutoCrud.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link FileStorageService}, focusing on path traversal protection.
 */
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void savesAndReadsFileWithinRoot() {
        String root = tempDir.toString();
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        String saved = FileStorageService.saveFile(file, root);

        assertTrue(Path.of(saved).startsWith(tempDir.toAbsolutePath().normalize()));
        assertEquals("hello", new String(FileStorageService.readFile("notes.txt", root)));
    }

    @Test
    void rejectsTraversalInUploadedFilename() {
        MockMultipartFile file = new MockMultipartFile("file", "../../evil.txt", "text/plain", "x".getBytes());

        assertThrows(IllegalArgumentException.class,
                () -> FileStorageService.saveFile(file, tempDir.toString()));
    }

    @Test
    void rejectsTraversalInReadAndDelete() {
        assertThrows(IllegalArgumentException.class,
                () -> FileStorageService.readFile("../secret.txt", tempDir.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> FileStorageService.deleteFile("../../etc/passwd", tempDir.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> FileStorageService.fileExists("/etc/passwd", tempDir.toString()));
    }

    @Test
    void rejectsBlankFilename() {
        MockMultipartFile file = new MockMultipartFile("file", "   ", "text/plain", "x".getBytes());

        assertThrows(IllegalArgumentException.class,
                () -> FileStorageService.saveFile(file, tempDir.toString()));
    }
}
