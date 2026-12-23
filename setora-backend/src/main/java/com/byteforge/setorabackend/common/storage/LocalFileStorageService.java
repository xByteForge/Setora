package com.byteforge.setorabackend.common.storage;

import com.byteforge.setorabackend.error.exceptions.FileStorageException;
import com.byteforge.setorabackend.error.exceptions.InvalidFileException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "setora.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorageService implements FileStorageService {

    private static final Pattern SAFE_SEGMENT = Pattern.compile("^[a-zA-Z0-9._-]+$");

    private final Path rootDir;
    private final String publicBaseUrl;

    public LocalFileStorageService(
            @Value("${setora.storage.local.root-dir:uploads}") String rootDir,
            @Value("${setora.storage.local.public-base-url:/uploads}") String publicBaseUrl) {
        this.rootDir = Paths.get(rootDir).toAbsolutePath().normalize();
        this.publicBaseUrl =
                publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
        log.info("Initialized local file storage at {} (publicBaseUrl={})", this.rootDir, this.publicBaseUrl);
    }

    @Override
    public String store(String folder, String filename, byte[] content, String contentType) {
        validateSegment(folder, "folder");
        validateSegment(filename, "filename");

        String storageKey = folder + "/" + filename;
        Path target = resolveSafely(storageKey);
        writeAtomically(content, target);
        log.trace("Stored file {} ({} bytes, contentType={})", storageKey, content.length, contentType);
        return storageKey;
    }

    @Override
    public void deleteQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafely(storageKey);
            if (Files.deleteIfExists(target)) {
                log.trace("Deleted stored file {}", storageKey);
            }
        } catch (InvalidFileException e) {
            log.error("Refusing to delete suspicious storage path: {}", storageKey);
        } catch (Exception e) {
            log.warn("Failed to delete stored file {}; it may be orphaned", storageKey, e);
        }
    }

    @Override
    public String toPublicUrl(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return null;
        }
        if (storageKey.startsWith("http://") || storageKey.startsWith("https://") || storageKey.startsWith("/")) {
            return storageKey;
        }
        return publicBaseUrl + "/" + storageKey;
    }

    @Override
    public Optional<String> extractStorageKey(String publicUrl) {
        if (publicUrl == null || publicUrl.isBlank()) {
            return Optional.empty();
        }
        String prefix = publicBaseUrl + "/";
        if (!publicUrl.startsWith(prefix)) {
            return Optional.empty();
        }
        String key = publicUrl.substring(prefix.length());
        return key.isBlank() ? Optional.empty() : Optional.of(key);
    }

    @Override
    public Optional<Path> resolvePath(String folder, String filename) {
        try {
            validateSegment(folder, "folder");
            validateSegment(filename, "filename");
            Path folderPath = rootDir.resolve(folder).normalize();
            Path resolved = folderPath.resolve(filename).normalize();
            if (!folderPath.equals(resolved.getParent())) {
                log.warn("Rejected path outside target folder: {}/{}", folder, filename);
                return Optional.empty();
            }
            return Optional.of(resolved);
        } catch (InvalidFileException e) {
            return Optional.empty();
        }
    }

    private void validateSegment(String segment, String label) {
        if (segment == null || !SAFE_SEGMENT.matcher(segment).matches() || segment.contains("..")) {
            log.warn("Rejected invalid storage {}: {}", label, segment);
            throw new InvalidFileException("Invalid storage " + label);
        }
    }

    private Path resolveSafely(String storageKey) {
        Path resolved = rootDir.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDir) || resolved.equals(rootDir)) {
            log.error("Rejected storage path escaping rootDir: {}", storageKey);
            throw new InvalidFileException("Invalid storage path");
        }
        return resolved;
    }

    private void writeAtomically(byte[] data, Path target) {
        Path tmp = null;
        try {
            Files.createDirectories(target.getParent());
            tmp = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
            Files.write(tmp, data);
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                log.warn("Atomic move not supported for {}, falling back to REPLACE_EXISTING", target);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                    log.warn("Failed to clean up temp file {}", tmp);
                }
            }
            log.error("Failed to write file to {}", target, ex);
            throw new FileStorageException("Could not store file", ex);
        }
    }
}
