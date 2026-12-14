package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.storage.FileStorage;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageTest {

    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
    private static final byte[] JPG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};

    @Test
    void savesValidPngAndJpegAndRejectsInvalidUploads(@TempDir Path tempDir) {
        FileStorage defaultStorage = new FileStorage("  ");
        assertEquals(Path.of("uploads").toAbsolutePath().normalize(), defaultStorage.getRootDir());
        assertEquals(Path.of("uploads").toAbsolutePath().normalize(), new FileStorage(null).getRootDir());

        FileStorage storage = new FileStorage(tempDir.toString());
        String pngPath = storage.save("avatar.PNG", PNG_BYTES);
        assertTrue(pngPath.startsWith("/uploads/"));
        assertTrue(pngPath.endsWith(".png"));
        assertTrue(Files.exists(storage.resolve(pngPath)));

        String jpgPath = storage.save("photo.jpeg", JPG_BYTES);
        assertTrue(jpgPath.endsWith(".jpg"));
        assertTrue(Files.exists(storage.resolve(jpgPath.substring("/uploads/".length()))));
        assertTrue(storage.save("photo.jpg", JPG_BYTES).endsWith(".jpg"));

        String noExtPath = storage.save("noext", PNG_BYTES);
        assertTrue(noExtPath.endsWith(".png"));
        assertTrue(storage.save(null, JPG_BYTES).endsWith(".jpg"));
        assertTrue(storage.save("   ", JPG_BYTES).endsWith(".jpg"));

        assertThrows(ValidationException.class, () -> storage.save("a.png", null));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[0]));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[FileStorage.MAX_BYTES + 1]));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[]{0x01, 0x02, 0x03}));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[]{(byte) 0x89, 0x50, 0x4E}));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[]{(byte) 0xFF, (byte) 0xD8}));
        assertThrows(ValidationException.class, () -> storage.save("a.png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x00, 0x00, 0x00, 0x00}));
        assertThrows(ValidationException.class, () -> storage.save("a.svg", PNG_BYTES));

        assertThrows(ValidationException.class, () -> storage.resolve(null));
        assertThrows(ValidationException.class, () -> storage.resolve(" "));
        assertThrows(ValidationException.class, () -> storage.resolve("../secret.txt"));
    }

    @Test
    void throwsUncheckedIoWhenRootIsAFile(@TempDir Path tempDir) throws IOException {
        Path fileRoot = tempDir.resolve("not-a-dir");
        Files.writeString(fileRoot, "locked");
        FileStorage broken = new FileStorage(fileRoot.toString());
        assertThrows(UncheckedIOException.class, () -> broken.save("avatar.png", PNG_BYTES));
    }
}
