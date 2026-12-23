package com.byteforge.setorabackend.unit.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.business.dtos.*;
import com.byteforge.setorabackend.business.events.BusinessSnapshot;
import com.byteforge.setorabackend.business.mapper.BusinessMapper;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.business.service.BusinessPhotoService;
import com.byteforge.setorabackend.business.service.BusinessPhotoService.UploadedGallery;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.business.service.CategoryService;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidPasswordException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class BusinessServiceTest {

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private BusinessMapper businessMapper;

    @Mock
    private CategoryService categoryService;

    @Mock
    private UserService userService;

    @Mock
    private BusinessPhotoService businessPhotoService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private BusinessService businessService;

    // findById
    @Test
    void findById_whenExists_returnsBusiness() {
        Business business = createBusiness(1, "Studio Armonia");
        when(businessRepository.findById(1)).thenReturn(Optional.of(business));

        Business result = businessService.findById(1);

        assertThat(result).isSameAs(business);
        verify(businessRepository).findById(1);
    }

    @Test
    void findById_whenNotFound_throwsEntityNotFoundException() {
        when(businessRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> businessService.findById(99))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Business not found");
    }

    // getBusinessById
    @Test
    void getBusinessById_whenExists_returnsMappedDto() {
        Business business = createBusiness(1, "Studio Armonia");
        BusinessDetailedResponseDto expectedDto = createDetailedDto(1, "Studio Armonia");

        when(businessRepository.findById(1)).thenReturn(Optional.of(business));
        when(businessMapper.toDetailedResponseDto(business)).thenReturn(expectedDto);

        BusinessDetailedResponseDto result = businessService.getBusinessById(1);

        assertThat(result).isEqualTo(expectedDto);
        verify(businessRepository).findById(1);
        verify(businessMapper).toDetailedResponseDto(business);
    }

    @Test
    void getBusinessById_whenNotFound_throwsEntityNotFoundExceptionAndSkipsMapper() {
        when(businessRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> businessService.getBusinessById(99))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Business not found");

        verifyNoInteractions(businessMapper);
    }

    // getAllBusinesses
    @Test
    void getAllBusinesses_delegatesWithNullCriteriaAndDefaultNewestSort() {
        Business business = createBusiness(1, "Studio Armonia");
        BusinessResponseDto dto = createDto(1, "Studio Armonia");
        PaginationParams pageParams = new PaginationParams(0, 10);
        Page<Business> repoPage = new PageImpl<>(List.of(business), Pageable.ofSize(10), 1);

        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(repoPage);
        when(businessMapper.toResponseDto(eq(business), any(BigDecimal.class))).thenReturn(dto);

        Page<BusinessResponseDto> result = businessService.getAllBusinesses(pageParams);

        assertThat(result.getContent()).containsExactly(dto);
        Pageable captured = capturePageable();
        assertThat(captured.getPageNumber()).isEqualTo(0);
        assertThat(captured.getPageSize()).isEqualTo(10);
        assertThat(captured.getSort()).containsExactly(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    }

    @Test
    void getAllBusinesses_whenEmpty_returnsEmptyPage() {
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<BusinessResponseDto> result = businessService.getAllBusinesses(new PaginationParams(0, 20));

        assertThat(result).isEmpty();
        verifyNoInteractions(businessMapper);
    }

    // getBusinesses
    @Test
    void getBusinesses_whenSortByIsNull_defaultsToNewestWithIdTieBreaker() {
        PaginationParams pageParams = new PaginationParams(0, 20);
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        businessService.getBusinesses(emptyCriteria(), null, pageParams);

        Pageable captured = capturePageable();
        assertThat(captured.getSort()).containsExactly(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
    }

    @ParameterizedTest
    @MethodSource("standardSortCases")
    void getBusinesses_standardSort_appliesExpectedOrderAndTieBreaker(
            BusinessSortBy sortBy, Sort.Order primaryOrder, Sort.Order tieBreakerOrder) {
        PaginationParams pageParams = new PaginationParams(1, 10);
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        businessService.getBusinesses(emptyCriteria(), sortBy, pageParams);

        Pageable captured = capturePageable();
        assertThat(captured.getPageNumber()).isEqualTo(1);
        assertThat(captured.getPageSize()).isEqualTo(10);
        assertThat(captured.getSort()).containsExactly(primaryOrder, tieBreakerOrder);
    }

    static Stream<Arguments> standardSortCases() {
        return Stream.of(
                Arguments.of(BusinessSortBy.NAME_ASC, Sort.Order.asc("name"), Sort.Order.asc("id")),
                Arguments.of(BusinessSortBy.NAME_DESC, Sort.Order.desc("name"), Sort.Order.desc("id")),
                Arguments.of(BusinessSortBy.OLDEST, Sort.Order.asc("createdAt"), Sort.Order.asc("id")),
                Arguments.of(BusinessSortBy.NEWEST, Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    @ParameterizedTest
    @EnumSource(
            value = BusinessSortBy.class,
            names = {"PRICE_ASC", "PRICE_DESC"})
    void getBusinesses_priceSort_passesUnsortedPageableSoSpecificationOrderIsNotOverridden(BusinessSortBy priceSort) {
        PaginationParams pageParams = new PaginationParams(2, 15);
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        businessService.getBusinesses(emptyCriteria(), priceSort, pageParams);

        Pageable captured = capturePageable();
        assertThat(captured.getPageNumber()).isEqualTo(2);
        assertThat(captured.getPageSize()).isEqualTo(15);
        assertThat(captured.getSort().isUnsorted()).isTrue();
    }

    @Test
    void getBusinesses_withFullDiscoveryCriteria_mapsResultsAndPreservesMetadata() {
        Business b1 = createBusiness(1, "Alpha Cuts");
        Business b2 = createBusiness(2, "Beta Spa");
        BusinessResponseDto dto1 = createDto(1, "Alpha Cuts");
        BusinessResponseDto dto2 = createDto(2, "Beta Spa");

        BusinessFilterCriteria criteria = new BusinessFilterCriteria(
                null,
                "cuts",
                "Cluj-Napoca",
                List.of("barbershop"),
                1,
                2,
                new BigDecimal("50.00"),
                new BigDecimal("150.00"),
                LocalDate.of(2026, 11, 25),
                LocalTime.of(6, 0),
                LocalTime.of(12, 0));

        PaginationParams pageParams = new PaginationParams(0, 2);
        Page<Business> repoPage = new PageImpl<>(List.of(b1, b2), Pageable.ofSize(2), 5);

        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(repoPage);
        when(businessMapper.toResponseDto(eq(b1), any(BigDecimal.class))).thenReturn(dto1);
        when(businessMapper.toResponseDto(eq(b2), any(BigDecimal.class))).thenReturn(dto2);

        Page<BusinessResponseDto> result = businessService.getBusinesses(criteria, BusinessSortBy.NAME_ASC, pageParams);

        assertThat(result.getContent()).containsExactly(dto1, dto2);
        assertThat(result.getTotalElements()).isEqualTo(5);
        assertThat(result.getTotalPages()).isEqualTo(3);
        assertThat(result.getNumber()).isEqualTo(0);
        verify(businessMapper).toResponseDto(eq(b1), any(BigDecimal.class));
        verify(businessMapper).toResponseDto(eq(b2), any(BigDecimal.class));
    }

    @Test
    void getBusinesses_whenNoMatches_returnsEmptyPageAndSkipsMapper() {
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<BusinessResponseDto> result =
                businessService.getBusinesses(emptyCriteria(), BusinessSortBy.NEWEST, new PaginationParams(0, 20));

        assertThat(result).isEmpty();
        verifyNoInteractions(businessMapper);
    }

    @Test
    void getBusinesses_whenCriteriaIsNull_doesNotThrowAndDelegatesToRepository() {
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<BusinessResponseDto> result =
                businessService.getBusinesses(null, BusinessSortBy.NEWEST, new PaginationParams(null, null));

        assertThat(result).isEmpty();
        Pageable captured = capturePageable();
        assertThat(captured.getPageNumber()).isEqualTo(0);
        assertThat(captured.getPageSize()).isEqualTo(20);
    }

    @Test
    void getBusinesses_withServiceAndPriceCriteria_computesMinPriceFromMatchingActiveItemsOnly() {
        ServiceType haircut = new ServiceType();
        haircut.setId(5);
        ServiceType beard = new ServiceType();
        beard.setId(6);

        ServiceItem inactiveMatching = createServiceItem(false, haircut, new BigDecimal("20.00"));
        ServiceItem wrongServiceType = createServiceItem(true, beard, new BigDecimal("25.00"));
        ServiceItem missingServiceType = createServiceItem(true, null, new BigDecimal("30.00"));
        ServiceItem belowMinPrice = createServiceItem(true, haircut, new BigDecimal("49.99"));
        ServiceItem aboveMaxPrice = createServiceItem(true, haircut, new BigDecimal("150.01"));
        ServiceItem validExpensive = createServiceItem(true, haircut, new BigDecimal("120.00"));
        ServiceItem validCheapest = createServiceItem(true, haircut, new BigDecimal("75.00"));

        Business business = createBusiness(1, "Studio Verde");
        business.setServiceItems(List.of(
                inactiveMatching,
                wrongServiceType,
                missingServiceType,
                belowMinPrice,
                aboveMaxPrice,
                validExpensive,
                validCheapest));

        BusinessFilterCriteria criteria = new BusinessFilterCriteria(
                null, null, null, null, null, 5, new BigDecimal("50.00"), new BigDecimal("150.00"), null, null, null);

        Page<Business> repoPage = new PageImpl<>(List.of(business), Pageable.ofSize(10), 1);
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(repoPage);
        when(businessMapper.toResponseDto(eq(business), any(BigDecimal.class)))
                .thenReturn(createDto(1, "Studio Verde"));

        businessService.getBusinesses(criteria, BusinessSortBy.NEWEST, new PaginationParams(0, 10));

        verify(businessMapper).toResponseDto(business, new BigDecimal("75.00"));
    }

    @Test
    void getBusinesses_whenNoServiceItemsMatchPriceCriteria_passesZeroAsMinPrice() {
        ServiceType haircut = new ServiceType();
        haircut.setId(5);

        Business business = createBusiness(1, "Studio Verde");
        business.setServiceItems(List.of(
                createServiceItem(true, haircut, new BigDecimal("30.00")),
                createServiceItem(true, haircut, new BigDecimal("200.00"))));

        BusinessFilterCriteria criteria = new BusinessFilterCriteria(
                null, null, null, null, null, 5, new BigDecimal("50.00"), new BigDecimal("150.00"), null, null, null);

        Page<Business> repoPage = new PageImpl<>(List.of(business), Pageable.ofSize(10), 1);
        when(businessRepository.findAll(ArgumentMatchers.<Specification<Business>>any(), any(Pageable.class)))
                .thenReturn(repoPage);
        when(businessMapper.toResponseDto(eq(business), any(BigDecimal.class)))
                .thenReturn(createDto(1, "Studio Verde"));

        businessService.getBusinesses(criteria, BusinessSortBy.NEWEST, new PaginationParams(0, 10));

        verify(businessMapper).toResponseDto(business, BigDecimal.ZERO);
    }

    // BusinessFilterCriteria validation & helper methods
    @Test
    void filterCriteria_validatesPriceAndTimeRanges() {
        BusinessFilterCriteria valid = new BusinessFilterCriteria(
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("60"),
                new BigDecimal("120"),
                null,
                LocalTime.of(12, 0),
                LocalTime.of(18, 0));
        assertThat(valid.isPriceRangeValid()).isTrue();
        assertThat(valid.isTimeRangeValid()).isTrue();

        BusinessFilterCriteria equalBounds = new BusinessFilterCriteria(
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("100"),
                new BigDecimal("100"),
                null,
                LocalTime.of(12, 0),
                LocalTime.of(12, 0));
        assertThat(equalBounds.isPriceRangeValid()).isTrue();
        assertThat(equalBounds.isTimeRangeValid()).isTrue();

        BusinessFilterCriteria invalid = new BusinessFilterCriteria(
                null,
                null,
                null,
                null,
                null,
                null,
                new BigDecimal("200"),
                new BigDecimal("50"),
                null,
                LocalTime.of(18, 0),
                LocalTime.of(6, 0));
        assertThat(invalid.isPriceRangeValid()).isFalse();
        assertThat(invalid.isTimeRangeValid()).isFalse();
    }

    @Test
    void filterCriteria_helperFlagsDetectActiveFilters() {
        assertThat(emptyCriteria().hasText()).isFalse();
        assertThat(emptyCriteria().hasService()).isFalse();
        assertThat(emptyCriteria().hasScheduleFilter()).isFalse();

        BusinessFilterCriteria active = new BusinessFilterCriteria(
                null, "  barber ", null, null, null, 3, null, null, null, LocalTime.of(18, 0), null);
        assertThat(active.hasText()).isTrue();
        assertThat(active.hasService()).isTrue();
        assertThat(active.hasScheduleFilter()).isTrue();
    }

    // getAvailableLocations
    @Test
    void getAvailableLocations_returnsDistinctSortedLocationsFromRepository() {
        List<String> expected = List.of("Brașov", "București", "Cluj-Napoca");
        when(businessRepository.findDistinctLocations()).thenReturn(expected);

        List<String> result = businessService.getAvailableLocations();

        assertThat(result).containsExactly("Brașov", "București", "Cluj-Napoca");
        verify(businessRepository).findDistinctLocations();
    }

    @Test
    void getAvailableLocations_returnsEmptyListWhenNoBusinessesHaveLocations() {
        when(businessRepository.findDistinctLocations()).thenReturn(List.of());

        List<String> result = businessService.getAvailableLocations();

        assertThat(result).isEmpty();
        verify(businessRepository).findDistinctLocations();
    }

    // countBusinesses
    @Test
    void countBusinesses_withFilterCriteria_returnsRepositoryCount() {
        BusinessFilterCriteria criteria = new BusinessFilterCriteria(
                null,
                "salon",
                "Cluj-Napoca",
                List.of("haircut"),
                1,
                5,
                new BigDecimal("50.00"),
                new BigDecimal("200.00"),
                LocalDate.of(2026, 11, 25),
                LocalTime.of(9, 0),
                LocalTime.of(17, 0));

        when(businessRepository.count(ArgumentMatchers.<Specification<Business>>any()))
                .thenReturn(14L);

        long result = businessService.countBusinesses(criteria);

        assertThat(result).isEqualTo(14L);
        verify(businessRepository).count(ArgumentMatchers.<Specification<Business>>any());
    }

    @Test
    void countBusinesses_withNullFilter_returnsTotalCount() {
        when(businessRepository.count(ArgumentMatchers.<Specification<Business>>any()))
                .thenReturn(0L);

        long result = businessService.countBusinesses(null);

        assertThat(result).isZero();
        verify(businessRepository).count(ArgumentMatchers.<Specification<Business>>any());
    }

    // createBusiness
    @Test
    void createBusiness_whenValid_storesPhotosPersistsEntityAndReturnsDetailedDto() {
        CreateBusinessRequestDto request = createValidRequest();
        List<MultipartFile> photos =
                List.of(new MockMultipartFile("photos", "cover.jpg", "image/jpeg", new byte[] {1, 2, 3}));

        User owner = new User();
        owner.setId(10);
        Category category = new Category();
        category.setId(1);
        category.setName("Barbershop");

        UploadedGallery gallery = new UploadedGallery(
                List.of("businesses/img-1.jpg"),
                List.of("https://cdn.example.com/businesses/img-1.jpg"),
                "https://cdn.example.com/businesses/img-1.jpg");

        Business mappedEntity = new Business();
        Business savedEntity = createBusiness(42, "Studio Verde");
        savedEntity.setSlug("studio-verde");
        BusinessDetailedResponseDto expectedDto = createDetailedDto(42, "Studio Verde");

        when(userService.findById(10)).thenReturn(owner);
        when(categoryService.findById(1)).thenReturn(category);
        when(businessPhotoService.storeAll(photos, 0)).thenReturn(gallery);
        when(businessMapper.toEntity(
                        eq(request),
                        eq(owner),
                        eq(category),
                        eq(ZoneId.of("Europe/Bucharest")),
                        eq(gallery.photoUrls()),
                        eq(gallery.thumbnailUrl())))
                .thenReturn(mappedEntity);
        when(businessRepository.saveAndFlush(mappedEntity)).thenReturn(savedEntity);
        when(businessMapper.toDetailedResponseDto(savedEntity)).thenReturn(expectedDto);

        BusinessDetailedResponseDto result = businessService.createBusiness(10, request, photos);

        assertThat(result).isEqualTo(expectedDto);
        verify(businessPhotoService).validateSelection(photos, 0);
        verify(businessPhotoService, never()).deleteAllQuietly(any());
    }

    @Test
    void createBusiness_whenValid_publishesBusinessCreatedEventWithOwnerAsActor() {
        CreateBusinessRequestDto request = createValidRequest();
        List<MultipartFile> photos =
                List.of(new MockMultipartFile("photos", "cover.jpg", "image/jpeg", new byte[] {1, 2, 3}));
        User owner = new User();
        owner.setId(10);
        UploadedGallery gallery = new UploadedGallery(
                List.of("businesses/img-1.jpg"),
                List.of("https://cdn.example.com/businesses/img-1.jpg"),
                "https://cdn.example.com/businesses/img-1.jpg");
        Business mappedEntity = new Business();

        when(userService.findById(10)).thenReturn(owner);
        when(categoryService.findById(1)).thenReturn(new Category());
        when(businessPhotoService.storeAll(photos, 0)).thenReturn(gallery);
        when(businessMapper.toEntity(eq(request), eq(owner), any(), any(), any(), any()))
                .thenReturn(mappedEntity);
        when(businessRepository.saveAndFlush(mappedEntity)).thenReturn(createBusiness(42, "Studio Verde"));

        businessService.createBusiness(10, request, photos);

        verify(eventPublisher)
                .publishEvent(argThat((DomainEvent e) -> e.type() == ActionType.BUSINESS_CREATED && e.actorId() == 10));
    }

    @Test
    void createBusiness_whenValid_makesOwnerAdmin() {
        CreateBusinessRequestDto request = createValidRequest();
        User owner = new User();
        owner.setId(10);
        Business mappedEntity = new Business();

        when(userService.findById(10)).thenReturn(owner);
        when(categoryService.findById(1)).thenReturn(new Category());
        when(businessPhotoService.storeAll(any(), eq(0))).thenReturn(new UploadedGallery(List.of(), List.of(), null));
        when(businessMapper.toEntity(eq(request), eq(owner), any(), any(), any(), any()))
                .thenReturn(mappedEntity);
        when(businessRepository.saveAndFlush(mappedEntity)).thenReturn(createBusiness(42, "Studio Verde"));

        businessService.createBusiness(10, request, List.of());

        assertThat(owner.getRole()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void createBusiness_whenSaveFails_keepsOwnerRole() {
        CreateBusinessRequestDto request = createValidRequest();
        User owner = new User();
        owner.setId(10);

        when(userService.findById(10)).thenReturn(owner);
        when(businessPhotoService.storeAll(any(), eq(0))).thenReturn(new UploadedGallery(List.of(), List.of(), null));
        when(businessRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(DataConflictException.class);

        assertThat(owner.getRole()).isEqualTo(UserRole.CLIENT);
    }

    @Test
    void createBusiness_whenTimezoneInvalid_throwsInvalidInputExceptionBeforeUploading() {
        CreateBusinessRequestDto request = new CreateBusinessRequestDto(
                "Studio Verde",
                "studio-verde",
                null,
                1,
                null,
                null,
                "contact@studioverde.ro",
                "Invalid/Timezone",
                List.of(),
                null);

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("Invalid timezone");

        verifyNoInteractions(businessRepository, userService, categoryService, businessPhotoService);
    }

    @Test
    void createBusiness_whenSlugTaken_throwsDataConflictExceptionBeforeUploading() {
        CreateBusinessRequestDto request = createValidRequest();
        when(businessRepository.existsBySlugIgnoreCase("studio-verde")).thenReturn(true);

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(DataConflictException.class)
                .hasMessage("This slug is not available.");

        verify(businessPhotoService, never()).storeAll(any(), any());
    }

    @Test
    void createBusiness_whenEmailTaken_throwsDataConflictExceptionBeforeUploading() {
        CreateBusinessRequestDto request = createValidRequest();
        when(businessRepository.existsByEmailIgnoreCase("contact@studioverde.ro"))
                .thenReturn(true);

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(DataConflictException.class)
                .hasMessage("This email is not available.");

        verify(businessPhotoService, never()).storeAll(any(), any());
    }

    @Test
    void createBusiness_whenOwnerNotFound_throwsEntityNotFoundExceptionBeforeUploading() {
        CreateBusinessRequestDto request = createValidRequest();
        when(userService.findById(10)).thenThrow(new EntityNotFoundException("User not found"));

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("User not found");

        verify(businessPhotoService, never()).storeAll(any(), any());
    }

    @Test
    void createBusiness_whenCategoryNotFound_throwsEntityNotFoundExceptionBeforeUploading() {
        CreateBusinessRequestDto request = createValidRequest();
        when(categoryService.findById(1)).thenThrow(new EntityNotFoundException("Category not found"));

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Category not found");

        verify(businessPhotoService, never()).storeAll(any(), any());
    }

    @Test
    void createBusiness_whenSaveThrowsDataIntegrityViolation_rollsBackPhotosAndThrowsConflict() {
        CreateBusinessRequestDto request = createValidRequest();
        List<String> keys = List.of("businesses/img-1.jpg");
        UploadedGallery gallery =
                new UploadedGallery(keys, List.of("https://cdn.example.com/1.jpg"), "https://cdn.example.com/1.jpg");

        when(businessPhotoService.storeAll(any(), eq(0))).thenReturn(gallery);
        when(businessRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(DataConflictException.class)
                .hasMessage("This slug or email is not available.");

        verify(businessPhotoService).deleteAllQuietly(keys);
    }

    @Test
    void createBusiness_whenUnexpectedRuntimeExceptionOccurs_rollsBackPhotosAndRethrows() {
        CreateBusinessRequestDto request = createValidRequest();
        List<String> keys = List.of("businesses/img-1.jpg");
        UploadedGallery gallery =
                new UploadedGallery(keys, List.of("https://cdn.example.com/1.jpg"), "https://cdn.example.com/1.jpg");

        when(businessPhotoService.storeAll(any(), eq(0))).thenReturn(gallery);
        when(businessRepository.saveAndFlush(any())).thenThrow(new IllegalStateException("DB down"));

        assertThatThrownBy(() -> businessService.createBusiness(10, request, List.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DB down");

        verify(businessPhotoService).deleteAllQuietly(keys);
    }

    // isSlugAvailable
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void isSlugAvailable_whenNullOrBlank_throwsInvalidInputException(String rawSlug) {
        assertThatThrownBy(() -> businessService.isSlugAvailable(rawSlug))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("Slug is required");

        verifyNoInteractions(businessRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "a", "-studio", "studio-", "studio--verde", "studio_verde", "studio verde!"})
    void isSlugAvailable_whenFormatOrMinLengthInvalid_returnsUnavailableWithoutQueryingRepository(String rawSlug) {
        SlugAvailabilityResponseDto result = businessService.isSlugAvailable(rawSlug);

        assertThat(result.available()).isFalse();
        verify(businessRepository, never()).existsBySlugIgnoreCase(any());
    }

    @Test
    void isSlugAvailable_whenSlugExceedsMaxLength_returnsUnavailableWithoutQueryingRepository() {
        String tooLongSlug = "a".repeat(101);

        SlugAvailabilityResponseDto result = businessService.isSlugAvailable(tooLongSlug);

        assertThat(result).isEqualTo(new SlugAvailabilityResponseDto(tooLongSlug, false));
        verify(businessRepository, never()).existsBySlugIgnoreCase(any());
    }

    @Test
    void isSlugAvailable_whenValidAndNotTaken_normalizesSlugAndReturnsAvailable() {
        when(businessRepository.existsBySlugIgnoreCase("studio-verde-01")).thenReturn(false);

        SlugAvailabilityResponseDto result = businessService.isSlugAvailable("  Studio-Verde-01  ");

        assertThat(result).isEqualTo(new SlugAvailabilityResponseDto("studio-verde-01", true));
        verify(businessRepository).existsBySlugIgnoreCase("studio-verde-01");
    }

    @Test
    void isSlugAvailable_whenValidAndAlreadyTaken_normalizesSlugAndReturnsUnavailable() {
        when(businessRepository.existsBySlugIgnoreCase("studio-verde")).thenReturn(true);

        SlugAvailabilityResponseDto result = businessService.isSlugAvailable("  STUDIO-VERDE ");

        assertThat(result).isEqualTo(new SlugAvailabilityResponseDto("studio-verde", false));
        verify(businessRepository).existsBySlugIgnoreCase("studio-verde");
    }

    // helpers
    private Pageable capturePageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(businessRepository).findAll(ArgumentMatchers.<Specification<Business>>any(), captor.capture());
        return captor.getValue();
    }

    private BusinessFilterCriteria emptyCriteria() {
        return new BusinessFilterCriteria(null, null, null, null, null, null, null, null, null, null, null);
    }

    private Business createBusiness(int id, String name) {
        Business business = new Business();
        business.setId(id);
        business.setName(name);
        return business;
    }

    private BusinessResponseDto createDto(int id, String name) {
        return new BusinessResponseDto(
                id,
                10,
                "Barbershop",
                name,
                name.toLowerCase().replace(" ", "-"),
                null,
                new BusinessLocationDto("Piezisa", "Piezisa nr. 4", 46.77, 23.59),
                "Cluj-Napoca",
                null,
                "contact@example.com",
                "Europe/Bucharest",
                Instant.parse("2026-11-01T10:00:00Z"),
                List.of(),
                null,
                List.of(),
                BigDecimal.ZERO);
    }

    private BusinessDetailedResponseDto createDetailedDto(int id, String name) {
        return new BusinessDetailedResponseDto(
                id,
                10,
                new CategoryDto(1, "Barbershop"),
                name,
                name.toLowerCase().replace(" ", "-"),
                null,
                new BusinessLocationDto("Piezisa", "Piezisa nr. 4", 46.77, 23.59),
                null,
                "contact@example.com",
                "Europe/Bucharest",
                Instant.parse("2026-11-01T10:00:00Z"),
                List.of(),
                null,
                List.of(),
                List.of());
    }

    private CreateBusinessRequestDto createValidRequest() {
        return new CreateBusinessRequestDto(
                "Studio Verde",
                "  Studio-Verde  ",
                "Modern hair studio",
                1,
                new BusinessLocationRequestDto("Piezisa", "Piezisa nr. 4", 46.77, 23.59),
                "+40740123456",
                "  Contact@StudioVerde.ro ",
                "Europe/Bucharest",
                List.of("barbershop"),
                0);
    }

    private ServiceItem createServiceItem(boolean active, ServiceType serviceType, BigDecimal price) {
        ServiceItem item = new ServiceItem();
        item.setActive(active);
        item.setServiceType(serviceType);
        item.setPrice(price);
        return item;
    }

    // updateBusiness
    @Test
    void updateBusiness_whenOwner_updatesDiffsPhotosPublishesEventAndDeletesRemoved() {
        User owner = new User();
        owner.setId(10);

        Category category = new Category();
        category.setId(1);
        category.setName("Barbershop");

        Business business = createBusiness(42, "Old Name");
        business.setOwner(owner);
        business.setCategory(category);
        business.setSlug("old-name");
        business.setEmail("old@example.com");
        business.setPhotoUrls(new String[] {"/uploads/businesses/keep.jpg", "/uploads/businesses/remove.jpg"});
        business.setThumbnailUrl("/uploads/businesses/remove.jpg");

        UpdateBusinessRequestDto request = createValidUpdateRequest(
                1,
                List.of("/uploads/businesses/keep.jpg", "/uploads/businesses/foreign-ignored.jpg"),
                "/uploads/businesses/keep.jpg",
                null);
        MultipartFile newPhoto = new MockMultipartFile("photos", "new.jpg", "image/jpeg", new byte[] {1, 2, 3});
        UploadedGallery gallery = new UploadedGallery(
                List.of("businesses/new.jpg"), List.of("/uploads/businesses/new.jpg"), "/uploads/businesses/new.jpg");
        BusinessDetailedResponseDto expectedDto = createDetailedDto(42, "Studio Verde Updated");

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));
        when(businessRepository.existsBySlugIgnoreCaseAndIdNot("studio-verde", 42))
                .thenReturn(false);
        when(businessRepository.existsByEmailIgnoreCaseAndIdNot("contact@studioverde.ro", 42))
                .thenReturn(false);
        when(businessPhotoService.storeAll(List.of(newPhoto), null)).thenReturn(gallery);
        when(businessRepository.saveAndFlush(business)).thenReturn(business);
        when(businessMapper.toDetailedResponseDto(business)).thenReturn(expectedDto);

        BusinessDetailedResponseDto result = businessService.updateBusiness(42, 10, request, List.of(newPhoto));

        assertThat(result).isEqualTo(expectedDto);
        verify(businessPhotoService).validateSelection(List.of(newPhoto), null);
        verify(businessPhotoService).validateTotalCount(1, 1);
        verify(businessMapper)
                .applyUpdate(
                        eq(business),
                        eq(request),
                        eq(category),
                        eq(ZoneId.of("Europe/Bucharest")),
                        eq(List.of("/uploads/businesses/keep.jpg", "/uploads/businesses/new.jpg")),
                        eq("/uploads/businesses/keep.jpg"));
        verify(businessPhotoService).deleteAllByUrlsQuietly(List.of("/uploads/businesses/remove.jpg"));

        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().type()).isEqualTo(ActionType.BUSINESS_UPDATED);
        assertThat(eventCaptor.getValue().actorId()).isEqualTo(10);
    }

    @Test
    void updateBusiness_whenCategoryChangesWithExistingServices_throwsInvalidState() {
        User owner = new User();
        owner.setId(10);

        Category category = new Category();
        category.setId(1);

        Business business = createBusiness(42, "Studio");
        business.setOwner(owner);
        business.setCategory(category);
        business.setServiceItems(List.of(createServiceItem(true, null, BigDecimal.TEN)));

        UpdateBusinessRequestDto request = createValidUpdateRequest(2, List.of(), null, null);
        when(businessRepository.findById(42)).thenReturn(Optional.of(business));

        assertThatThrownBy(() -> businessService.updateBusiness(42, 10, request, List.of()))
                .isInstanceOf(InvalidStateException.class)
                .hasMessage("Remove existing services before changing the business category.");

        verifyNoInteractions(businessPhotoService, eventPublisher);
        verify(businessRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateBusiness_whenNotOwner_throwsAccessDenied() {
        User owner = new User();
        owner.setId(10);

        Business business = createBusiness(42, "Studio");
        business.setOwner(owner);

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));

        assertThatThrownBy(() -> businessService.updateBusiness(
                        42, 999, createValidUpdateRequest(1, List.of(), null, null), List.of()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You cannot manage this business");

        verifyNoInteractions(businessPhotoService, eventPublisher);
    }

    @Test
    void updateBusiness_whenSaveFails_rollsBackOnlyNewPhotos() {
        User owner = new User();
        owner.setId(10);

        Category category = new Category();
        category.setId(1);

        Business business = createBusiness(42, "Studio");
        business.setOwner(owner);
        business.setCategory(category);
        business.setPhotoUrls(new String[] {"/uploads/businesses/old.jpg"});

        MultipartFile newPhoto = new MockMultipartFile("photos", "new.jpg", "image/jpeg", new byte[] {1, 2, 3});
        UploadedGallery gallery = new UploadedGallery(
                List.of("businesses/new.jpg"), List.of("/uploads/businesses/new.jpg"), "/uploads/businesses/new.jpg");

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));
        when(businessRepository.existsBySlugIgnoreCaseAndIdNot("studio-verde", 42))
                .thenReturn(false);
        when(businessRepository.existsByEmailIgnoreCaseAndIdNot("contact@studioverde.ro", 42))
                .thenReturn(false);
        when(businessPhotoService.storeAll(List.of(newPhoto), 0)).thenReturn(gallery);
        when(businessRepository.saveAndFlush(business)).thenThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> businessService.updateBusiness(
                        42, 10, createValidUpdateRequest(1, List.of(), null, 0), List.of(newPhoto)))
                .isInstanceOf(DataConflictException.class);

        verify(businessPhotoService).deleteAllQuietly(List.of("businesses/new.jpg"));
        verify(businessPhotoService, never()).deleteAllByUrlsQuietly(any());
        verifyNoInteractions(eventPublisher);
    }

    private UpdateBusinessRequestDto createValidUpdateRequest(
            int categoryId, List<String> existingPhotoUrls, String coverPhotoUrl, Integer coverPhotoIndex) {
        return new UpdateBusinessRequestDto(
                "Studio Verde Updated",
                "studio-verde",
                "Updated description",
                categoryId,
                new BusinessLocationRequestDto("Piezisa", "Piezisa nr. 4", 46.77, 23.59),
                "+40740123456",
                "contact@studioverde.ro",
                "Europe/Bucharest",
                List.of("barbershop"),
                existingPhotoUrls,
                coverPhotoUrl,
                coverPhotoIndex);
    }

    // deleteBusiness
    @Test
    void deleteBusiness_whenOwner_deletesPublishesEventAndCleansUpPhotos() {
        User owner = new User();
        owner.setId(10);
        owner.setPasswordHash("hashed-pw");

        Business business = createBusiness(42, "Studio Armonia");
        business.setSlug("studio-armonia");
        business.setOwner(owner);
        business.setPhotoUrls(new String[] {"/uploads/businesses/1.jpg", "/uploads/businesses/2.jpg"});
        business.setThumbnailUrl("/uploads/businesses/1.jpg");

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));
        when(passwordEncoder.matches("secret", "hashed-pw")).thenReturn(true);

        businessService.deleteBusiness(42, 10, "secret");

        verify(businessRepository).delete(business);
        verify(businessRepository).flush();
        verify(businessPhotoService)
                .deleteAllByUrlsQuietly(
                        List.of("/uploads/businesses/1.jpg", "/uploads/businesses/2.jpg", "/uploads/businesses/1.jpg"));

        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        DomainEvent event = eventCaptor.getValue();
        assertThat(event.type()).isEqualTo(ActionType.BUSINESS_DELETED);
        assertThat(event.actorId()).isEqualTo(10);
        assertThat(event.payload()).isEqualTo(new BusinessSnapshot(42, "Studio Armonia", "studio-armonia"));
    }

    @Test
    void deleteBusiness_whenOwnerAndNoPhotos_skipsPhotoCleanup() {
        User owner = new User();
        owner.setId(10);
        owner.setPasswordHash("hashed-pw");

        Business business = createBusiness(42, "Studio Armonia");
        business.setSlug("studio-armonia");
        business.setOwner(owner);

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));
        when(passwordEncoder.matches("secret", "hashed-pw")).thenReturn(true);

        businessService.deleteBusiness(42, 10, "secret");

        verify(businessRepository).delete(business);
        verify(businessRepository).flush();
        verifyNoInteractions(businessPhotoService);
        verify(eventPublisher).publishEvent(any(DomainEvent.class));
    }

    @Test
    void deleteBusiness_whenPasswordIncorrect_throwsInvalidPassword() {
        User owner = new User();
        owner.setId(10);
        owner.setPasswordHash("hashed-pw");

        Business business = createBusiness(42, "Studio Armonia");
        business.setOwner(owner);

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));
        when(passwordEncoder.matches("wrong", "hashed-pw")).thenReturn(false);

        assertThatThrownBy(() -> businessService.deleteBusiness(42, 10, "wrong"))
                .isInstanceOf(InvalidPasswordException.class)
                .hasMessage("Current password is incorrect.");

        verify(businessRepository, never()).delete(any(Business.class));
        verifyNoInteractions(businessPhotoService, eventPublisher);
    }

    @Test
    void deleteBusiness_whenNotOwner_throwsAccessDenied() {
        User owner = new User();
        owner.setId(10);

        Business business = createBusiness(42, "Studio Armonia");
        business.setOwner(owner);

        when(businessRepository.findById(42)).thenReturn(Optional.of(business));

        assertThatThrownBy(() -> businessService.deleteBusiness(42, 999, "secret"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You cannot manage this business");

        verify(businessRepository, never()).delete(any(Business.class));
        verifyNoInteractions(businessPhotoService, eventPublisher, passwordEncoder);
    }

    @Test
    void deleteBusiness_whenNotFound_throwsEntityNotFound() {
        when(businessRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> businessService.deleteBusiness(99, 10, "secret"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Business not found");

        verify(businessRepository, never()).delete(any(Business.class));
        verifyNoInteractions(businessPhotoService, eventPublisher, passwordEncoder);
    }
}
