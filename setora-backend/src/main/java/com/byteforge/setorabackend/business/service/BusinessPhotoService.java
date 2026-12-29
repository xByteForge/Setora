package com.byteforge.setorabackend.business.service;

import com.byteforge.setorabackend.common.storage.FileStorageService;
import com.byteforge.setorabackend.common.storage.ImageProcessor;
import com.byteforge.setorabackend.common.storage.ImageProfile;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class BusinessPhotoService {

    private final ImageProcessor imageProcessor;
    private final FileStorageService fileStorageService;

    @Value("${setora.storage.folders.businesses:businesses}")
    private String businessesFolder;

    @Value("${setora.business.max-photos:10}")
    private int maxPhotos;

    public record UploadedGallery(List<String> storageKeys, List<String> photoUrls, String thumbnailUrl) {}

    public void validateSelection(List<MultipartFile> photos, Integer coverPhotoIndex) {
        int count = photos == null ? 0 : photos.size();
        if (count > maxPhotos) {
            throw new InvalidInputException("At most " + maxPhotos + " photos are allowed.");
        }
        if (coverPhotoIndex != null && (coverPhotoIndex < 0 || count == 0 || coverPhotoIndex >= count)) {
            throw new InvalidInputException("Cover photo index is out of bounds.");
        }
    }

    public void validateTotalCount(int existingCount, int newCount) {
        if (existingCount + newCount > maxPhotos) {
            throw new InvalidInputException("At most " + maxPhotos + " photos are allowed.");
        }
    }

    public UploadedGallery storeAll(List<MultipartFile> photos, Integer coverPhotoIndex) {
        if (photos == null || photos.isEmpty()) {
            return new UploadedGallery(List.of(), List.of(), null);
        }
        List<String> keys = new ArrayList<>(photos.size());
        List<String> urls = new ArrayList<>(photos.size());
        try {
            ImageProfile profile = ImageProfile.BUSINESS_PHOTO;

            for (MultipartFile photo : photos) {
                byte[] processed = imageProcessor.process(photo, profile);
                String filename = UUID.randomUUID() + profile.extension();
                String key = fileStorageService.store(businessesFolder, filename, processed, profile.contentType());
                keys.add(key);
                urls.add(fileStorageService.toPublicUrl(key));
            }
            int coverIdx = coverPhotoIndex != null ? coverPhotoIndex : 0;
            return new UploadedGallery(keys, urls, urls.get(coverIdx));
        } catch (RuntimeException ex) {
            fileStorageService.deleteAllQuietly(keys);
            throw ex;
        }
    }

    public void deleteAllQuietly(List<String> storageKeys) {
        fileStorageService.deleteAllQuietly(storageKeys);
    }

    public void deleteAllByUrlsQuietly(Collection<String> photoUrls) {
        fileStorageService.deleteByPublicUrlsQuietly(photoUrls);
    }
}
