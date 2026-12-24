package com.byteforge.setorabackend.business.dtos;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

public record BusinessLocationRequestDto(
        @Size(max = 150, message = "Location name must be at most 150 characters")
        String locationName,

        @Size(max = 300, message = "Address must be at most 300 characters")
        String address,

        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
        Double latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
        Double longitude,

        @Size(max = 20, message = "Postal code must be at most 20 characters")
        String postalCode) {

    public BusinessLocationRequestDto(String locationName, String address, Double latitude, Double longitude) {
        this(locationName, address, latitude, longitude, null);
    }
}
