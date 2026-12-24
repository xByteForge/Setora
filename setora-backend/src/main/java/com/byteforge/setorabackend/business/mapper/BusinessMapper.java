package com.byteforge.setorabackend.business.mapper;

import com.byteforge.setorabackend.business.dtos.*;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.model.Location;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.mapper.ServiceItemMapper;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.user.User;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BusinessMapper {

    private final ServiceItemMapper serviceItemMapper;

    public BusinessResponseDto toResponseDto(Business business) {
        BigDecimal defaultMinPrice = business.getServiceItems() == null
                ? BigDecimal.ZERO
                : business.getServiceItems().stream()
                        .filter(ServiceItem::isActive)
                        .map(ServiceItem::getPrice)
                        .min(BigDecimal::compareTo)
                        .orElse(BigDecimal.ZERO);

        return toResponseDto(business, defaultMinPrice);
    }

    public BusinessResponseDto toResponseDto(Business business, BigDecimal minPrice) {
        String categoryName =
                business.getCategory() != null ? business.getCategory().getName() : "";

        String city = business.getLocation() != null && business.getLocation().getLocationName() != null
                ? business.getLocation().getLocationName()
                : "";

        return new BusinessResponseDto(
                business.getId(),
                business.getOwner().getId(),
                categoryName,
                business.getName(),
                business.getSlug(),
                business.getDescription(),
                toLocationDto(business.getLocation()),
                city,
                business.getPhone(),
                business.getEmail(),
                business.getTimezone().getId(),
                business.getCreatedAt(),
                business.getPhotoUrls() != null ? List.of(business.getPhotoUrls()) : List.of(),
                business.getThumbnailUrl(),
                business.getTags() != null ? List.of(business.getTags()) : List.of(),
                minPrice != null ? minPrice : BigDecimal.ZERO);
    }

    public BusinessDetailedResponseDto toDetailedResponseDto(Business business) {
        List<ServiceResponseDto> activeServices = business.getServiceItems() == null
                ? List.of()
                : serviceItemMapper.toResponseDtoList(business.getServiceItems().stream()
                        .filter(ServiceItem::isActive)
                        .toList());

        return new BusinessDetailedResponseDto(
                business.getId(),
                business.getOwner().getId(),
                toCategoryDto(business.getCategory()),
                business.getName(),
                business.getSlug(),
                business.getDescription(),
                toLocationDto(business.getLocation()),
                business.getPhone(),
                business.getEmail(),
                business.getTimezone().getId(),
                business.getCreatedAt(),
                business.getPhotoUrls() != null ? List.of(business.getPhotoUrls()) : List.of(),
                business.getThumbnailUrl(),
                business.getTags() != null ? List.of(business.getTags()) : List.of(),
                activeServices);
    }

    private BusinessLocationDto toLocationDto(Location location) {
        if (location == null) {
            return new BusinessLocationDto(null, null, null, null, null, null);
        }
        return new BusinessLocationDto(
                location.getLocationName(),
                location.getAddress(),
                location.getLatitude(),
                location.getLongitude(),
                location.getPostalCode(),
                location.getCountry());
    }

    private CategoryDto toCategoryDto(Category category) {
        if (category == null) {
            return null;
        }
        return new CategoryDto(category.getId(), category.getName());
    }

    public Business toEntity(
            CreateBusinessRequestDto dto,
            User owner,
            Category category,
            ZoneId timezone,
            List<String> photoUrls,
            String thumbnailUrl) {
        Business business = new Business();
        business.setOwner(owner);
        business.setCategory(category);
        business.setName(dto.name().trim());
        business.setSlug(dto.slug().trim().toLowerCase(Locale.ROOT));
        business.setDescription(trimToNull(dto.description()));
        business.setLocation(toLocationEntity(dto.location()));
        business.setPhone(trimToNull(dto.phone()));
        business.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
        business.setTimezone(timezone);
        business.setPhotoUrls(photoUrls.toArray(String[]::new));
        business.setThumbnailUrl(thumbnailUrl);
        business.setTags(normalizeTags(dto.tags()));
        return business;
    }

    public void applyUpdate(
            Business business,
            UpdateBusinessRequestDto dto,
            Category category,
            ZoneId timezone,
            List<String> photoUrls,
            String thumbnailUrl) {
        business.setCategory(category);
        business.setName(dto.name().trim());
        business.setSlug(dto.slug().trim().toLowerCase(Locale.ROOT));
        business.setDescription(trimToNull(dto.description()));
        business.setLocation(toLocationEntity(dto.location()));
        business.setPhone(trimToNull(dto.phone()));
        business.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
        business.setTimezone(timezone);
        business.setPhotoUrls(photoUrls.toArray(String[]::new));
        business.setThumbnailUrl(thumbnailUrl);
        business.setTags(normalizeTags(dto.tags()));
    }

    public Location toLocationEntity(BusinessLocationRequestDto dto) {
        if (dto == null) {
            return null;
        }
        return new Location(
                trimToNull(dto.locationName()),
                trimToNull(dto.address()),
                trimToNull(dto.postalCode()),
                trimToNull(dto.country()),
                dto.latitude(),
                dto.longitude());
    }

    private List<String> toList(String[] array) {
        return array == null ? List.of() : Arrays.asList(array);
    }

    private String[] normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return new String[0];
        }
        return tags.stream()
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .toArray(String[]::new);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
