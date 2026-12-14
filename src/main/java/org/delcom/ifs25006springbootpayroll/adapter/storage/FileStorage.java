package org.delcom.ifs25006springbootpayroll.adapter.storage;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

/**
 * Penyimpanan lokal khusus foto profil dengan validasi allowlist JPEG/PNG, magic bytes, dan batas 2 MB.
 */
public class FileStorage {

    public static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final byte[] PNG_MAGIC = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPG_MAGIC = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private final Path rootDir;

    public FileStorage(String uploadDir) {
        String effective = (uploadDir == null || uploadDir.isBlank()) ? "uploads" : uploadDir.trim();
        this.rootDir = Path.of(effective).toAbsolutePath().normalize();
    }

    public String save(String originalFileName, byte[] content) {
        if (content == null || content.length == 0) {
            throw new ValidationException("File foto tidak boleh kosong.");
        }
        if (content.length > MAX_BYTES) {
            throw new ValidationException("Ukuran foto profil maksimal 2 MB.");
        }
        String magicExt = detectAllowedExtension(content);
        if (magicExt == null) {
            throw new ValidationException("Format foto harus JPEG atau PNG.");
        }
        validateFilenameExtension(originalFileName);
        String storedName = UUID.randomUUID() + magicExt;
        try {
            Files.createDirectories(rootDir);
            Files.write(rootDir.resolve(storedName), content);
            return "/uploads/" + storedName;
        } catch (IOException ex) {
            throw new UncheckedIOException("Gagal menyimpan foto profil.", ex);
        }
    }

    public Path resolve(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            throw new ValidationException("Path foto tidak valid.");
        }
        String cleaned = storedPath.startsWith("/uploads/")
                ? storedPath.substring("/uploads/".length())
                : storedPath;
        Path resolved = rootDir.resolve(cleaned).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new ValidationException("Akses path di luar direktori unggahan ditolak.");
        }
        return resolved;
    }

    public Path getRootDir() {
        return rootDir;
    }

    private static String detectAllowedExtension(byte[] content) {
        if (content.length >= PNG_MAGIC.length && Arrays.equals(content, 0, PNG_MAGIC.length, PNG_MAGIC, 0, PNG_MAGIC.length)) {
            return ".png";
        }
        if (content.length >= JPG_MAGIC.length && Arrays.equals(content, 0, JPG_MAGIC.length, JPG_MAGIC, 0, JPG_MAGIC.length)) {
            return ".jpg";
        }
        return null;
    }

    private static void validateFilenameExtension(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return;
        }
        int dot = fileName.trim().lastIndexOf('.');
        if (dot >= 0) {
            String ext = fileName.trim().substring(dot).toLowerCase(Locale.ROOT);
            if (!ext.equals(".jpg") && !ext.equals(".jpeg") && !ext.equals(".png")) {
                throw new ValidationException("Ekstensi foto hanya mendukung .jpg, .jpeg, atau .png.");
            }
        }
    }
}
