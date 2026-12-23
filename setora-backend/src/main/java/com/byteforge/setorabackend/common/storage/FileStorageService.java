package com.byteforge.setorabackend.common.storage;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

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

    default Optional<String> extractStorageKey(String publicUrl) {
        return Optional.empty();
    }

    default void deleteByPublicUrlsQuietly(Collection<String> publicUrls) {
        if (publicUrls == null || publicUrls.isEmpty()) {
            return;
        }
        Set<String> keys = new LinkedHashSet<>();
        for (String url : publicUrls) {
            extractStorageKey(url).ifPresent(keys::add);
        }
        deleteAllQuietly(keys);
    }

    default Optional<Path> resolvePath(String folder, String filename) {
        return Optional.empty();
    }
}
