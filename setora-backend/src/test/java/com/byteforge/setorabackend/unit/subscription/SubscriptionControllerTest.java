package com.byteforge.setorabackend.unit.subscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.subscription.StripeBillingPortalService;
import com.byteforge.setorabackend.subscription.StripeCheckoutService;
import com.byteforge.setorabackend.subscription.StripeSubscriptionManagementService;
import com.byteforge.setorabackend.subscription.SubscriptionPlansService;
import com.byteforge.setorabackend.subscription.SubscriptionService;
import com.byteforge.setorabackend.subscription.SubscriptionUsageService;
import com.byteforge.setorabackend.subscription.controller.SubscriptionController;
import com.byteforge.setorabackend.subscription.dtos.PlanLimitsDto;
import com.byteforge.setorabackend.subscription.dtos.ResourceUsageDto;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionUsageResponseDto;
import com.byteforge.setorabackend.subscription.model.SubscriptionPlan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class SubscriptionControllerTest {

    @Mock
    private SubscriptionService subscriptionService;

    @Mock
    private SubscriptionUsageService subscriptionUsageService;

    @Mock
    private StripeCheckoutService stripeCheckoutService;

    @Mock
    private StripeBillingPortalService stripeBillingPortalService;

    @Mock
    private StripeSubscriptionManagementService stripeSubscriptionManagementService;

    @Mock
    private SubscriptionPlansService subscriptionPlansService;

    @InjectMocks
    private SubscriptionController controller;

    @Test
    void getMyUsage_returnsUsageFromService() {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("15");

        SubscriptionUsageResponseDto expected = new SubscriptionUsageResponseDto(
                SubscriptionPlan.BASIC, new ResourceUsageDto(4, 9, 120, 1), PlanLimitsDto.from(SubscriptionPlan.BASIC));
        when(subscriptionUsageService.getMyUsage(15)).thenReturn(expected);

        ResponseEntity<SubscriptionUsageResponseDto> response = controller.getMyUsage(jwt);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(expected);
        verify(subscriptionUsageService).getMyUsage(15);
    }
}
