package com.byteforge.setorabackend.business.dtos;

import com.byteforge.setorabackend.business.model.Business;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;

public record UpdateBusinessRequestDto(
        @NotBlank(message = "Business name is required")
        @Size(max = 150, message = "Business name must be at most 150 characters")
        String name,

        @NotBlank(message = "Slug is required")
        @Size(min = 3, max = 100, message = "Slug must be between 3 and 100 characters")
        @Pattern(
                regexp = Business.SLUG_REGEX,
                message = "Slug may only contain lowercase letters, numbers, and single hyphens")
        String slug,

        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description,

        @NotNull(message = "Category is required") Integer categoryId,

        @Valid BusinessLocationRequestDto location,

        @Size(max = 20, message = "Phone number is too long")
        @Pattern(regexp = "^(?:\\+?[0-9]{7,15})?$", message = "Phone number must contain 7 to 15 digits")
        String phone,

        @NotBlank(message = "Email is required") @Email(message = "Email must be valid") @Size(max = 255)
        String email,

        @NotBlank(message = "Timezone is required") String timezone,

        @Size(max = 20, message = "At most 20 tags are allowed")
        List<@NotBlank(message = "Tag cannot be blank") @Size(max = 50, message = "Tag is too long") String> tags,

        List<String> existingPhotoUrls,

        String coverPhotoUrl,

        @Min(value = 0, message = "Cover photo index must be >= 0")
        Integer coverPhotoIndex) {

    public UpdateBusinessRequestDto {
        if (slug != null) {
            slug = slug.trim().toLowerCase(Locale.ROOT);
        }
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
        if (phone != null) {
            phone = phone.replaceAll("[\\s().-]+", "");
            if (phone.isEmpty()) {
                phone = null;
            }
        }
    }
}
