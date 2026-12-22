package com.byteforge.setorabackend.subscription.dtos;

import jakarta.validation.constraints.Pattern;

public record CreateCheckoutSessionRequestDto(

        @Pattern(regexp = "(?i)basic|pro|enterprise")
        String plan,

        @Pattern(regexp = "(?i)monthly|yearly")
        String billingCycle

) {}