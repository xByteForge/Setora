package com.byteforge.setorabackend.unit.common.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.byteforge.setorabackend.common.storage.LocalFileStorageService;
import com.byteforge.setorabackend.error.exceptions.InvalidFileException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalFileStorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new LocalFileStorageService(tempDir.toString(), "/uploads/");
    }

    private Set<Path> filesInFolder(String folder) throws IOException {
        Path dir = tempDir.resolve(folder);
        if (!Files.isDirectory(dir)) {
            return Set.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.collect(Collectors.toSet());
        }
    }

    // store
    @Test
    void store_validFolderAndFilename_createsSubfolderWritesBytesAndLeavesNoTempFiles() throws IOException {
        byte[] content = "jpeg-binary-data".getBytes(StandardCharsets.UTF_8);

        String storageKey = storageService.store("businesses", "photo-1.jpg", content, "image/jpeg");

        assertEquals("businesses/photo-1.jpg", storageKey);
        Path expectedFile = tempDir.resolve("businesses").resolve("photo-1.jpg");
        assertTrue(Files.exists(expectedFile));
        assertArrayEquals(content, Files.readAllBytes(expectedFile));
        assertEquals(Set.of(expectedFile), filesInFolder("businesses"));
    }

    @Test
    void store_invalidOrTraversalSegments_throwsInvalidFile() {
        byte[] data = {1, 2, 3};

        assertThrows(InvalidFileException.class, () -> storageService.store("../evil", "a.jpg", data, "image/jpeg"));
        assertThrows(
                InvalidFileException.class, () -> storageService.store("businesses", "../a.jpg", data, "image/jpeg"));
        assertThrows(
                InvalidFileException.class,
                () -> storageService.store("businesses/nested", "a.jpg", data, "image/jpeg"));
        assertThrows(InvalidFileException.class, () -> storageService.store("", "a.jpg", data, "image/jpeg"));
        assertThrows(InvalidFileException.class, () -> storageService.store("businesses", null, data, "image/jpeg"));
    }

    // toPublicUrl
    @Test
    void toPublicUrl_formatsRelativeKeysAndPreservesAbsoluteUrls() {
        assertEquals("/uploads/businesses/photo.jpg", storageService.toPublicUrl("businesses/photo.jpg"));
        assertEquals("/uploads/businesses/photo.jpg", storageService.toPublicUrl("/uploads/businesses/photo.jpg"));
        assertEquals(
                "https://cdn.example.com/photo.jpg", storageService.toPublicUrl("https://cdn.example.com/photo.jpg"));
        assertNull(storageService.toPublicUrl(null));
        assertNull(storageService.toPublicUrl("   "));
    }

    // deleteQuietly & deleteAllQuietly
    @Test
    void deleteQuietly_existingFile_deletesIt() {
        String key = storageService.store("businesses", "to-delete.jpg", new byte[] {1, 2}, "image/jpeg");
        Path file = tempDir.resolve(key);
        assertTrue(Files.exists(file));

        storageService.deleteQuietly(key);

        assertFalse(Files.exists(file));
    }

    @Test
    void deleteQuietly_missingOrTraversalPath_doesNotThrowOrDeleteOutsideRoot() throws IOException {
        Path outsideFile = Files.writeString(tempDir.getParent().resolve("outside-keep.txt"), "keep");
        try {
            assertDoesNotThrow(() -> storageService.deleteQuietly("businesses/non-existent.jpg"));
            assertDoesNotThrow(() -> storageService.deleteQuietly("../" + outsideFile.getFileName()));
            assertDoesNotThrow(() -> storageService.deleteQuietly(null));
            assertDoesNotThrow(() -> storageService.deleteQuietly(""));

            assertTrue(Files.exists(outsideFile));
        } finally {
            Files.deleteIfExists(outsideFile);
        }
    }

    @Test
    void deleteAllQuietly_deletesAllProvidedKeysAndIgnoresNulls() throws IOException {
        String key1 = storageService.store("businesses", "1.jpg", new byte[] {1}, "image/jpeg");
        String key2 = storageService.store("businesses", "2.jpg", new byte[] {2}, "image/jpeg");

        storageService.deleteAllQuietly(List.of(key1, key2, "businesses/missing.jpg"));
        assertDoesNotThrow(() -> storageService.deleteAllQuietly(null));

        assertTrue(filesInFolder("businesses").isEmpty());
    }

    // extractStorageKey & deleteByPublicUrlsQuietly
    @Test
    void extractStorageKey_stripsLocalPrefixAndIgnoresExternalOrInvalidUrls() {
        assertEquals(
                Optional.of("businesses/photo.jpg"), storageService.extractStorageKey("/uploads/businesses/photo.jpg"));
        assertTrue(storageService
                .extractStorageKey("https://cdn.example.com/photo.jpg")
                .isEmpty());
        assertTrue(storageService.extractStorageKey("/assets/mock/salon.jpg").isEmpty());
        assertTrue(storageService.extractStorageKey("/uploads/").isEmpty());
        assertTrue(storageService.extractStorageKey(null).isEmpty());
        assertTrue(storageService.extractStorageKey("   ").isEmpty());
    }

    @Test
    void deleteByPublicUrlsQuietly_deletesMatchingLocalFilesAndIgnoresExternalUrls() throws IOException {
        String key1 = storageService.store("businesses", "p1.jpg", new byte[] {1}, "image/jpeg");
        String key2 = storageService.store("businesses", "p2.jpg", new byte[] {2}, "image/jpeg");
        String url1 = storageService.toPublicUrl(key1);
        String url2 = storageService.toPublicUrl(key2);

        storageService.deleteByPublicUrlsQuietly(
                List.of(url1, url2, url1, "/assets/mock/ignore.jpg", "https://cdn.example.com/ignore.jpg"));
        assertDoesNotThrow(() -> storageService.deleteByPublicUrlsQuietly(null));

        assertTrue(filesInFolder("businesses").isEmpty());
    }

    // resolvePath
    @Test
    void resolvePath_validFile_returnsNormalizedPathInsideFolder() {
        Optional<Path> resolved = storageService.resolvePath("user-avatars", "avatar.png");

        assertTrue(resolved.isPresent());
        assertEquals(
                tempDir.toAbsolutePath().normalize().resolve("user-avatars").resolve("avatar.png"), resolved.get());
    }

    @Test
    void resolvePath_traversalOrNestedSegment_returnsEmpty() {
        assertTrue(storageService.resolvePath("user-avatars", "../secret.txt").isEmpty());
        assertTrue(
                storageService.resolvePath("user-avatars", "nested/avatar.png").isEmpty());
        assertTrue(storageService.resolvePath("../user-avatars", "avatar.png").isEmpty());
    }
}
