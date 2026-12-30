package com.byteforge.setorabackend.business.service;

import com.byteforge.setorabackend.business.dtos.*;
import com.byteforge.setorabackend.business.events.BusinessSnapshot;
import com.byteforge.setorabackend.business.mapper.BusinessMapper;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.business.repository.BusinessSpecification;
import com.byteforge.setorabackend.common.DateTimeUtils;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidPasswordException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessService {

    private static final Pattern SLUG_PATTERN = Pattern.compile(Business.SLUG_REGEX);

    private final BusinessRepository businessRepository;

    private final CategoryService categoryService;
    private final UserService userService;
    private final BusinessPhotoService businessPhotoService;

    private final BusinessMapper businessMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;

    public Business findById(int businessId) {
        if (businessId <= 0) throw new InvalidInputException("Business id must be positive");
        return businessRepository.findById(businessId).orElseThrow(() -> {
            log.warn("Business lookup failed: businessId={} not found", businessId);
            return new EntityNotFoundException("Business not found");
        });
    }

    @Transactional(readOnly = true)
    public BusinessDetailedResponseDto getBusinessById(int businessId) {
        return businessMapper.toDetailedResponseDto(findById(businessId));
    }

    @Transactional(readOnly = true)
    public Page<BusinessResponseDto> getBusinesses(
            BusinessFilterCriteria criteria, BusinessSortBy sortBy, PaginationParams pageParams) {
        BusinessSortBy effectiveSort = (sortBy != null) ? sortBy : BusinessSortBy.NEWEST;
        boolean isPriceSort = effectiveSort == BusinessSortBy.PRICE_ASC || effectiveSort == BusinessSortBy.PRICE_DESC;

        Pageable pageable = isPriceSort
                ? PageRequest.of(pageParams.page(), pageParams.size())
                : PageRequest.of(pageParams.page(), pageParams.size(), buildStandardSort(effectiveSort));

        Specification<Business> spec = BusinessSpecification.withCriteria(criteria)
                .and(BusinessSpecification.withPriceSort(criteria, effectiveSort));

        Page<BusinessResponseDto> result = businessRepository
                .findAll(spec, pageable)
                .map(business -> businessMapper.toResponseDto(business, resolveMinPrice(business, criteria)));

        log.debug(
                "Queried businesses: page={}, size={}, sortBy={}, criteria={}, returned={}/{}",
                pageParams.page(),
                pageParams.size(),
                effectiveSort,
                criteria,
                result.getNumberOfElements(),
                result.getTotalElements());
        return result;
    }

    @Transactional(readOnly = true)
    public Page<BusinessResponseDto> getAllBusinesses(PaginationParams pageParams) {
        return getBusinesses(null, null, pageParams);
    }

    @Transactional(readOnly = true)
    public long countBusinesses(BusinessFilterCriteria filter) {
        Specification<Business> spec = BusinessSpecification.withCriteria(filter);
        long count = businessRepository.count(spec);
        log.debug("Counted businesses matching filter={}: count={}", filter, count);
        return count;
    }

    @Transactional(readOnly = true)
    public List<String> getAvailableLocations() {
        List<String> locations = businessRepository.findDistinctLocations();
        log.debug("Fetched {} distinct business location(s)", locations.size());
        return locations;
    }

    @Transactional(readOnly = true)
    public SlugAvailabilityResponseDto isSlugAvailable(String rawSlug) {
        if (rawSlug == null || rawSlug.isBlank()) {
            throw new InvalidInputException("Slug is required");
        }
        String normalizedSlug = rawSlug.trim().toLowerCase(Locale.ROOT);
        if (normalizedSlug.length() < 3
                || normalizedSlug.length() > 100
                || !SLUG_PATTERN.matcher(normalizedSlug).matches()) {
            log.debug("Slug availability check failed format validation for slug='{}'", normalizedSlug);
            return new SlugAvailabilityResponseDto(normalizedSlug, false);
        }
        boolean available = !businessRepository.existsBySlugIgnoreCase(normalizedSlug);
        log.debug("Slug availability check for slug='{}': available={}", normalizedSlug, available);
        return new SlugAvailabilityResponseDto(normalizedSlug, available);
    }

    @Transactional
    public BusinessDetailedResponseDto createBusiness(
            int ownerId, CreateBusinessRequestDto dto, List<MultipartFile> photos) {
        String normalizedSlug = dto.slug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);
        ZoneId timezone = DateTimeUtils.parseZoneId(dto.timezone());

        businessPhotoService.validateSelection(photos, dto.coverPhotoIndex());

        if (businessRepository.existsBySlugIgnoreCase(normalizedSlug)) {
            log.warn("Business creation rejected: duplicate slug='{}' for ownerId={}", normalizedSlug, ownerId);
            throw new DataConflictException("This slug is not available.");
        }
        if (businessRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Business creation rejected: duplicate email='{}' for ownerId={}", normalizedEmail, ownerId);
            throw new DataConflictException("This email is not available.");
        }

        User owner = userService.findById(ownerId);
        Category category = categoryService.findById(dto.categoryId());

        log.info(
                "Creating business slug='{}' for ownerId={} with {} photo(s)",
                normalizedSlug,
                ownerId,
                photos == null ? 0 : photos.size());

        BusinessPhotoService.UploadedGallery gallery = businessPhotoService.storeAll(photos, dto.coverPhotoIndex());

        try {
            Business business = businessMapper.toEntity(
                    dto, owner, category, timezone, gallery.photoUrls(), gallery.thumbnailUrl());

            Business saved = businessRepository.saveAndFlush(business);
            // ADMIN means business owner
            owner.setRole(UserRole.ADMIN);
            log.info(
                    "Successfully created business id={} slug='{}' for ownerId={}",
                    saved.getId(),
                    saved.getSlug(),
                    ownerId);
            eventPublisher.publishEvent(
                    DomainEvent.of(ActionType.BUSINESS_CREATED, ownerId, BusinessSnapshot.from(saved)));
            return businessMapper.toDetailedResponseDto(saved);
        } catch (DataIntegrityViolationException ex) {
            log.warn(
                    "Database integrity conflict while saving business slug='{}' for ownerId={}, rolling back {} stored file(s)",
                    normalizedSlug,
                    ownerId,
                    gallery.storageKeys().size(),
                    ex);
            businessPhotoService.deleteAllQuietly(gallery.storageKeys());
            throw new DataConflictException("This slug or email is not available.");
        } catch (RuntimeException ex) {
            log.error(
                    "Failed to create business slug='{}' for ownerId={}, rolling back {} stored file(s)",
                    normalizedSlug,
                    ownerId,
                    gallery.storageKeys().size(),
                    ex);
            businessPhotoService.deleteAllQuietly(gallery.storageKeys());
            throw ex;
        }
    }

    @Transactional
    public BusinessDetailedResponseDto updateBusiness(
            int businessId, int ownerId, UpdateBusinessRequestDto dto, List<MultipartFile> newPhotos) {
        Business business = findById(businessId);
        if (business.getOwner().getId() != ownerId) {
            log.warn("Business update rejected: userId={} is not owner of businessId={}", ownerId, businessId);
            throw new AccessDeniedException("You cannot manage this business");
        }

        String normalizedSlug = dto.slug().trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = dto.email().trim().toLowerCase(Locale.ROOT);
        ZoneId timezone = DateTimeUtils.parseZoneId(dto.timezone());

        boolean categoryChanged =
                business.getCategory() == null || business.getCategory().getId() != dto.categoryId();
        if (categoryChanged
                && business.getServiceItems() != null
                && !business.getServiceItems().isEmpty()) {
            throw new InvalidStateException("Remove existing services before changing the business category.");
        }

        if (businessRepository.existsBySlugIgnoreCaseAndIdNot(normalizedSlug, businessId)) {
            log.warn(
                    "Business update rejected: duplicate slug='{}' for businessId={} ownerId={}",
                    normalizedSlug,
                    businessId,
                    ownerId);
            throw new DataConflictException("This slug is not available.");
        }
        if (businessRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, businessId)) {
            log.warn(
                    "Business update rejected: duplicate email='{}' for businessId={} ownerId={}",
                    normalizedEmail,
                    businessId,
                    ownerId);
            throw new DataConflictException("This email is not available.");
        }

        List<String> oldUrls = collectPhotoUrls(business);
        Set<String> oldUrlSet = new HashSet<>(oldUrls);
        List<String> keptUrls = filterKeptUrls(dto.existingPhotoUrls(), oldUrlSet);
        int newPhotoCount = newPhotos == null ? 0 : newPhotos.size();

        businessPhotoService.validateSelection(newPhotos, dto.coverPhotoIndex());
        businessPhotoService.validateTotalCount(keptUrls.size(), newPhotoCount);

        Category category = categoryChanged ? categoryService.findById(dto.categoryId()) : business.getCategory();

        BusinessPhotoService.UploadedGallery gallery = businessPhotoService.storeAll(newPhotos, dto.coverPhotoIndex());

        List<String> finalPhotoUrls =
                new ArrayList<>(keptUrls.size() + gallery.photoUrls().size());
        finalPhotoUrls.addAll(keptUrls);
        finalPhotoUrls.addAll(gallery.photoUrls());

        String thumbnailUrl = resolveUpdatedThumbnail(dto, keptUrls, gallery, finalPhotoUrls);
        List<String> removedUrls = computeRemovedUrls(oldUrls, keptUrls);

        try {
            businessMapper.applyUpdate(business, dto, category, timezone, finalPhotoUrls, thumbnailUrl);
            Business saved = businessRepository.saveAndFlush(business);

            log.info(
                    "Successfully updated business id={} slug='{}' for ownerId={}",
                    saved.getId(),
                    saved.getSlug(),
                    ownerId);
            eventPublisher.publishEvent(
                    DomainEvent.of(ActionType.BUSINESS_UPDATED, ownerId, BusinessSnapshot.from(saved)));
            deletePhotosAfterCommit(removedUrls);

            return businessMapper.toDetailedResponseDto(saved);
        } catch (DataIntegrityViolationException ex) {
            log.warn(
                    "Database integrity conflict while updating business id={} slug='{}' for ownerId={}, rolling back {} new file(s)",
                    businessId,
                    normalizedSlug,
                    ownerId,
                    gallery.storageKeys().size(),
                    ex);
            businessPhotoService.deleteAllQuietly(gallery.storageKeys());
            throw new DataConflictException("This slug or email is not available.");
        } catch (RuntimeException ex) {
            log.error(
                    "Failed to update business id={} slug='{}' for ownerId={}, rolling back {} new file(s)",
                    businessId,
                    normalizedSlug,
                    ownerId,
                    gallery.storageKeys().size(),
                    ex);
            businessPhotoService.deleteAllQuietly(gallery.storageKeys());
            throw ex;
        }
    }

    private List<String> filterKeptUrls(List<String> requestedExisting, Set<String> oldUrlSet) {
        if (requestedExisting == null || requestedExisting.isEmpty() || oldUrlSet.isEmpty()) {
            return List.of();
        }
        Set<String> kept = new LinkedHashSet<>();
        for (String url : requestedExisting) {
            if (url != null && !url.isBlank() && oldUrlSet.contains(url)) {
                kept.add(url);
            }
        }
        return new ArrayList<>(kept);
    }

    private List<String> computeRemovedUrls(List<String> oldUrls, List<String> keptUrls) {
        if (oldUrls.isEmpty()) {
            return List.of();
        }
        Set<String> keptSet = new HashSet<>(keptUrls);
        Set<String> removed = new LinkedHashSet<>();
        for (String url : oldUrls) {
            if (!keptSet.contains(url)) {
                removed.add(url);
            }
        }
        return new ArrayList<>(removed);
    }

    private String resolveUpdatedThumbnail(
            UpdateBusinessRequestDto dto,
            List<String> keptUrls,
            BusinessPhotoService.UploadedGallery gallery,
            List<String> finalPhotoUrls) {
        if (dto.coverPhotoUrl() != null && !dto.coverPhotoUrl().isBlank() && keptUrls.contains(dto.coverPhotoUrl())) {
            return dto.coverPhotoUrl();
        }
        if (dto.coverPhotoIndex() != null && !gallery.photoUrls().isEmpty()) {
            return gallery.thumbnailUrl();
        }
        return finalPhotoUrls.isEmpty() ? null : finalPhotoUrls.getFirst();
    }

    @Transactional
    public void deleteBusiness(int businessId, int currentUserId, String currentPassword) {
        Business business = findById(businessId);
        if (business.getOwner().getId() != currentUserId) {
            log.warn("Business deletion rejected: userId={} is not owner of businessId={}", currentUserId, businessId);
            throw new AccessDeniedException("You cannot manage this business");
        }

        if (currentPassword == null
                || currentPassword.isBlank()
                || !passwordEncoder.matches(currentPassword, business.getOwner().getPasswordHash())) {
            log.warn(
                    "Business deletion rejected: invalid password for userId={} businessId={}",
                    currentUserId,
                    businessId);
            throw new InvalidPasswordException("Current password is incorrect.");
        }

        BusinessSnapshot snapshot = BusinessSnapshot.from(business);
        List<String> photoUrls = collectPhotoUrls(business);

        businessRepository.delete(business);
        businessRepository.flush();

        eventPublisher.publishEvent(DomainEvent.of(ActionType.BUSINESS_DELETED, currentUserId, snapshot));
        deletePhotosAfterCommit(photoUrls);

        log.info(
                "Successfully deleted business id={} slug='{}' for ownerId={}",
                businessId,
                snapshot.slug(),
                currentUserId);
    }

    private List<String> collectPhotoUrls(Business business) {
        List<String> urls = new ArrayList<>();
        if (business.getPhotoUrls() != null) {
            for (String url : business.getPhotoUrls()) {
                if (url != null && !url.isBlank()) {
                    urls.add(url);
                }
            }
        }
        if (business.getThumbnailUrl() != null && !business.getThumbnailUrl().isBlank()) {
            urls.add(business.getThumbnailUrl());
        }
        return urls;
    }

    private void deletePhotosAfterCommit(List<String> photoUrls) {
        if (photoUrls.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    businessPhotoService.deleteAllByUrlsQuietly(photoUrls);
                }
            });
        } else {
            businessPhotoService.deleteAllByUrlsQuietly(photoUrls);
        }
    }

    private Sort buildStandardSort(BusinessSortBy sortBy) {
        return switch (sortBy) {
            case NAME_ASC -> Sort.by(Sort.Direction.ASC, "name").and(Sort.by(Sort.Direction.ASC, "id"));
            case NAME_DESC -> Sort.by(Sort.Direction.DESC, "name").and(Sort.by(Sort.Direction.DESC, "id"));
            case OLDEST -> Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));
            case NEWEST, PRICE_ASC, PRICE_DESC ->
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        };
    }

    private BigDecimal resolveMinPrice(Business business, BusinessFilterCriteria criteria) {
        if (business.getServiceItems() == null) {
            return BigDecimal.ZERO;
        }
        return business.getServiceItems().stream()
                .filter(ServiceItem::isActive)
                .filter(item -> matchesPriceCriteria(item, criteria))
                .map(ServiceItem::getPrice)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    private boolean matchesPriceCriteria(ServiceItem item, BusinessFilterCriteria criteria) {
        if (criteria == null) {
            return true;
        }
        if (criteria.hasService()
                && (item.getServiceType() == null
                        || !criteria.serviceTypeId()
                                .equals(item.getServiceType().getId()))) {
            return false;
        }
        if (criteria.minPrice() != null && item.getPrice().compareTo(criteria.minPrice()) < 0) {
            return false;
        }
        if (criteria.maxPrice() != null && item.getPrice().compareTo(criteria.maxPrice()) > 0) {
            return false;
        }
        return true;
    }
}
