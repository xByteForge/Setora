package com.byteforge.setorabackend.business.dtos;

public record BusinessLocationDto(
        String locationName, String address, Double latitude, Double longitude, String postalCode, String country) {

    public BusinessLocationDto(String locationName, String address, Double latitude, Double longitude) {
        this(locationName, address, latitude, longitude, null, null);
    }
}
