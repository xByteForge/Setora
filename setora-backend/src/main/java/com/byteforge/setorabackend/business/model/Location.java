package com.byteforge.setorabackend.business.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable // no table of its own, will be embedded inside business
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Location {
    @Column
    String locationName; // briefer than address. e.g. Piezisa

    @Column
    String address; // e.g Piezisa nr. 4

    @Column(name = "postal_code", length = 20)
    String postalCode;

    @Column(name = "country", length = 2)
    String country;

    @Column
    Double latitude;

    @Column
    Double longitude;

    public Location(String locationName, String address, Double latitude, Double longitude) {
        this(locationName, address, null, "RO", latitude, longitude);
    }
}
