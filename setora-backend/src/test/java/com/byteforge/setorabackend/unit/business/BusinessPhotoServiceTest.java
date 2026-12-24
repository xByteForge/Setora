package com.byteforge.setorabackend.unit.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.business.service.BusinessPhotoService;
import com.byteforge.setorabackend.business.service.BusinessPhotoService.UploadedGallery;
import com.byteforge.setorabackend.common.storage.FileStorageService;
import com.byteforge.setorabackend.common.storage.ImageProcessor;
import com.byteforge.setorabackend.common.storage.ImageProfile;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class BusinessPhotoServiceTest {

    @Mock
    private ImageProcessor imageProcessor;

    @Mock
    private FileStorageService fileStorageService;

    private BusinessPhotoService businessPhotoService;

    @BeforeEach
    void setUp() {
        businessPhotoService = new BusinessPhotoService(imageProcessor, fileStorageService);
        ReflectionTestUtils.setField(businessPhotoService, "businessesFolder", "businesses");
        ReflectionTestUtils.setField(businessPhotoService, "maxPhotos", 2);
    }

    // validateSelection
    @Test
    void validateSelection_whenPhotosNullOrEmptyAndCoverIndexNull_doesNotThrow() {
        assertThatCode(() -> businessPhotoService.validateSelection(null, null)).doesNotThrowAnyException();
        assertThatCode(() -> businessPhotoService.validateSelection(List.of(), null))
                .doesNotThrowAnyException();
    }

    @Test
    void validateSelection_whenValidPhotosAndCoverIndex_doesNotThrow() {
        MultipartFile photo = createPhoto("a.jpg");

        assertThatCode(() -> businessPhotoService.validateSelection(List.of(photo), null))
                .doesNotThrowAnyException();
        assertThatCode(() -> businessPhotoService.validateSelection(List.of(photo), 0))
                .doesNotThrowAnyException();
    }

    @Test
    void validateSelection_whenPhotoCountExceedsMax_throwsInvalidInputException() {
        List<MultipartFile> photos = List.of(createPhoto("1.jpg"), createPhoto("2.jpg"), createPhoto("3.jpg"));

        assertThatThrownBy(() -> businessPhotoService.validateSelection(photos, 0))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("At most 2 photos are allowed.");
    }

    @Test
    void validateSelection_whenCoverIndexOutOfBounds_throwsInvalidInputException() {
        MultipartFile photo = createPhoto("a.jpg");

        assertThatThrownBy(() -> businessPhotoService.validateSelection(List.of(photo), -1))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Cover photo index is out of bounds.");

        assertThatThrownBy(() -> businessPhotoService.validateSelection(List.of(photo), 1))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Cover photo index is out of bounds.");

        assertThatThrownBy(() -> businessPhotoService.validateSelection(List.of(), 0))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Cover photo index is out of bounds.");
    }

    // validateTotalCount
    @Test
    void validateTotalCount_withinMax_doesNotThrow() {
        assertThatCode(() -> businessPhotoService.validateTotalCount(1, 1)).doesNotThrowAnyException();
        assertThatCode(() -> businessPhotoService.validateTotalCount(2, 0)).doesNotThrowAnyException();
    }

    @Test
    void validateTotalCount_exceedsMax_throwsInvalidInputException() {
        assertThatThrownBy(() -> businessPhotoService.validateTotalCount(2, 1))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("At most 2 photos are allowed.");
    }

    // storeAll
    @Test
    void storeAll_whenPhotosNullOrEmpty_returnsEmptyGalleryWithoutTouchingStorage() {
        UploadedGallery fromNull = businessPhotoService.storeAll(null, null);
        UploadedGallery fromEmpty = businessPhotoService.storeAll(List.of(), null);

        assertThat(fromNull).isEqualTo(new UploadedGallery(List.of(), List.of(), null));
        assertThat(fromEmpty).isEqualTo(new UploadedGallery(List.of(), List.of(), null));
        verifyNoInteractions(imageProcessor, fileStorageService);
    }

    @Test
    void storeAll_whenCoverIndexProvided_usesSelectedPhotoAsThumbnail() {
        MultipartFile first = createPhoto("1.jpg");
        MultipartFile second = createPhoto("2.jpg");

        when(imageProcessor.process(any(), eq(ImageProfile.BUSINESS_PHOTO))).thenReturn(new byte[] {9, 9});
        when(fileStorageService.store(eq("businesses"), any(), any(), eq("image/jpeg")))
                .thenReturn("businesses/key-1.jpg", "businesses/key-2.jpg");
        when(fileStorageService.toPublicUrl("businesses/key-1.jpg")).thenReturn("https://cdn.example.com/1.jpg");
        when(fileStorageService.toPublicUrl("businesses/key-2.jpg")).thenReturn("https://cdn.example.com/2.jpg");

        UploadedGallery gallery = businessPhotoService.storeAll(List.of(first, second), 1);

        assertThat(gallery.storageKeys()).containsExactly("businesses/key-1.jpg", "businesses/key-2.jpg");
        assertThat(gallery.photoUrls())
                .containsExactly("https://cdn.example.com/1.jpg", "https://cdn.example.com/2.jpg");
        assertThat(gallery.thumbnailUrl()).isEqualTo("https://cdn.example.com/2.jpg");
    }

    @Test
    void storeAll_whenCoverIndexIsNull_defaultsThumbnailToFirstPhoto() {
        MultipartFile first = createPhoto("1.jpg");
        MultipartFile second = createPhoto("2.jpg");

        when(imageProcessor.process(any(), eq(ImageProfile.BUSINESS_PHOTO))).thenReturn(new byte[] {9, 9});
        when(fileStorageService.store(eq("businesses"), any(), any(), eq("image/jpeg")))
                .thenReturn("businesses/key-1.jpg", "businesses/key-2.jpg");
        when(fileStorageService.toPublicUrl("businesses/key-1.jpg")).thenReturn("https://cdn.example.com/1.jpg");
        when(fileStorageService.toPublicUrl("businesses/key-2.jpg")).thenReturn("https://cdn.example.com/2.jpg");

        UploadedGallery gallery = businessPhotoService.storeAll(List.of(first, second), null);

        assertThat(gallery.thumbnailUrl()).isEqualTo("https://cdn.example.com/1.jpg");
    }

    @Test
    void storeAll_whenLaterImageFails_deletesPreviouslyStoredKeysAndRethrows() {
        MultipartFile first = createPhoto("1.jpg");
        MultipartFile second = createPhoto("2.jpg");

        when(imageProcessor.process(first, ImageProfile.BUSINESS_PHOTO)).thenReturn(new byte[] {9});
        when(fileStorageService.store(eq("businesses"), any(), any(), eq("image/jpeg")))
                .thenReturn("businesses/key-1.jpg");
        when(fileStorageService.toPublicUrl("businesses/key-1.jpg")).thenReturn("https://cdn.example.com/1.jpg");
        when(imageProcessor.process(second, ImageProfile.BUSINESS_PHOTO))
                .thenThrow(new InvalidInputException("Corrupt image"));

        assertThatThrownBy(() -> businessPhotoService.storeAll(List.of(first, second), 0))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Corrupt image");

        verify(fileStorageService).deleteAllQuietly(List.of("businesses/key-1.jpg"));
    }

    // deleteAllQuietly
    @Test
    void deleteAllQuietly_whenKeysPresent_delegatesToStorageService() {
        List<String> keys = List.of("businesses/key-1.jpg");

        businessPhotoService.deleteAllQuietly(keys);

        verify(fileStorageService).deleteAllQuietly(keys);
    }

    @Test
    void deleteAllByUrlsQuietly_delegatesToStorageService() {
        List<String> urls = List.of("/uploads/businesses/key-1.jpg");

        businessPhotoService.deleteAllByUrlsQuietly(urls);

        verify(fileStorageService).deleteByPublicUrlsQuietly(urls);
    }

    // helpers
    private MultipartFile createPhoto(String filename) {
        return new MockMultipartFile("photos", filename, "image/jpeg", new byte[] {1, 2, 3});
    }
}
