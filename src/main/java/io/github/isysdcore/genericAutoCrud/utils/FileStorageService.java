package io.github.isysdcore.genericAutoCrud.utils;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.Objects;

public class FileStorageService {

    /**
     * Save a multipart file to the configured path.
     */
    public static String saveFile(MultipartFile file, String storagePath) {
        Objects.requireNonNull(file, "file must not be null");
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("File name must not be null or blank");
        }
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            if (!Files.exists(root)) {
                Files.createDirectories(root);
            }

            Path destination = resolveWithinRoot(root, originalName);
            Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);

            return destination.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file: " + originalName, e);
        }
    }

    /**
     * Read a file by its name and return its bytes.
     */
    public static byte[] readFile(String fileName, String storagePath) {
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            Path filePath = resolveWithinRoot(root, fileName);
            if (!Files.exists(filePath)) {
                throw new RuntimeException("File not found: " + fileName);
            }
            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read file: " + fileName, e);
        }
    }

    /**
     * Delete a file by name if it exists.
     */
    public static boolean deleteFile(String fileName, String storagePath) {
        try {
            Path root = Paths.get(storagePath).toAbsolutePath().normalize();
            Path filePath = resolveWithinRoot(root, fileName);
            return Files.deleteIfExists(filePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to delete file: " + fileName, e);
        }
    }

    /**
     * Check if the storage path contains a specific file.
     */
    public static boolean fileExists(String fileName, String storagePath) {
        Path root = Paths.get(storagePath).toAbsolutePath().normalize();
        Path filePath = resolveWithinRoot(root, fileName);
        return Files.exists(filePath);
    }

    /**
     * Resolves a file name against the storage root and guarantees the result stays
     * inside the root directory, preventing path traversal (e.g. {@code ../..} or
     * absolute paths).
     */
    private static Path resolveWithinRoot(Path root, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("File name must not be null or blank");
        }
        Path resolved = root.resolve(fileName).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file name (path traversal attempt): " + fileName);
        }
        return resolved;
    }
}
