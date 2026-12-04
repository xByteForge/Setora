package com.byteforge.setorabackend.user;

import com.byteforge.setorabackend.common.storage.FileStorageService;
import com.byteforge.setorabackend.common.storage.ImageProcessor;
import com.byteforge.setorabackend.common.storage.ImageProfile;
import com.byteforge.setorabackend.error.exceptions.AvatarStorageException;
import com.byteforge.setorabackend.error.exceptions.FileStorageException;
import com.byteforge.setorabackend.error.exceptions.InvalidAvatarException;
import com.byteforge.setorabackend.error.exceptions.InvalidFileException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
public class AvatarService {

    private final UserService userService;
    private final ImageProcessor imageProcessor;
    private final FileStorageService fileStorageService;
    private final String avatarFolder;

    public AvatarService(
            UserService userService,
            ImageProcessor imageProcessor,
            FileStorageService fileStorageService,
            @Value("${setora.storage.folders.avatars:user-avatars}") String avatarFolder) {
        this.userService = userService;
        this.imageProcessor = imageProcessor;
        this.fileStorageService = fileStorageService;
        this.avatarFolder = avatarFolder;
    }

    public void storeAvatar(MultipartFile file, int userId) {
        byte[] png;
        try {
            png = imageProcessor.process(file, ImageProfile.AVATAR);
        } catch (InvalidFileException e) {
            throw new InvalidAvatarException(e.getMessage());
        } catch (FileStorageException e) {
            throw new AvatarStorageException("Could not process avatar", e);
        }

        String filename = UUID.randomUUID() + ImageProfile.AVATAR.extension();
        String storageKey;
        try {
            storageKey = fileStorageService.store(avatarFolder, filename, png, ImageProfile.AVATAR.contentType());
        } catch (InvalidFileException e) {
            throw new InvalidAvatarException(e.getMessage());
        } catch (FileStorageException e) {
            throw new AvatarStorageException("Could not store avatar", e);
        }

        String oldFilename;
        try {
            oldFilename = userService.updateAvatarPathByUserId(userId, filename);
        } catch (RuntimeException e) {
            fileStorageService.deleteQuietly(storageKey); // DB failed, so the new file is useless
            throw e;
        }

        if (oldFilename != null && !oldFilename.equals(filename)) {
            if (resolveAvatarFile(oldFilename) != null) {
                fileStorageService.deleteQuietly(avatarFolder + "/" + oldFilename);
            }
        }
    }

    public String getAvatarPathByUser(int userId) {
        return userService.getAvatarPathByUser(userId);
    }

    // full path of a stored avatar, or null if the filename points outside the upload folder
    public Path resolveAvatarFile(String filename) {
        Optional<Path> resolved = fileStorageService.resolvePath(avatarFolder, filename);
        if (resolved.isEmpty()) {
            log.error("Refusing to touch suspicious avatar path from DB: {}", filename);
            return null;
        }
        return resolved.get();
    }
}
