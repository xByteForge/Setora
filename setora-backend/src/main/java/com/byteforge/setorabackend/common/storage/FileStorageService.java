package com.byteforge.setorabackend.common.storage;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;

public interface FileStorageService {
    String store(String folder, String filename, byte[] content, String contentType);

    void deleteQuietly(String storageKey);

    default void deleteAllQuietly(Collection<String> storageKeys) {
        if (storageKeys == null) {
            return;
        }
        storageKeys.forEach(this::deleteQuietly);
    }

    String toPublicUrl(String storageKey);

    default Optional<Path> resolvePath(String folder, String filename) {
        return Optional.empty();
    }
}
