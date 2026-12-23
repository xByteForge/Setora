package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.notification.delivery.DeliveryChannel;
import com.byteforge.setorabackend.notification.preference.NotificationPreference;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceDto;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceRepository;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationPreferenceServiceTest {

    private static final int USER_ID = 100;

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @InjectMocks
    private NotificationPreferenceService preferenceService;

    // region getPreferences

    @Test
    void getPreferences_nothingSaved_returnsEveryKindAndChannelWithDefaults() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        List<NotificationPreferenceDto> result = preferenceService.getPreferences(USER_ID);

        assertEquals(NotificationKind.values().length * DeliveryChannel.values().length, result.size());
        assertTrue(result.contains(
                new NotificationPreferenceDto(NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.EMAIL, true)));
        assertTrue(result.contains(
                new NotificationPreferenceDto(NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.SMS, false)));
    }

    @Test
    void getPreferences_savedValue_overridesDefault() {
        when(preferenceRepository.findByUserId(USER_ID))
                .thenReturn(List.of(saved(NotificationKind.REMINDER, DeliveryChannel.SMS, true)));

        List<NotificationPreferenceDto> result = preferenceService.getPreferences(USER_ID);

        assertTrue(
                result.contains(new NotificationPreferenceDto(NotificationKind.REMINDER, DeliveryChannel.SMS, true)));
    }

    // endregion

    // region updatePreferences

    @Test
    void updatePreferences_newValue_insertsRow() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        preferenceService.updatePreferences(
                USER_ID,
                List.of(new NotificationPreferenceDto(NotificationKind.BOOKING_CANCELLED, DeliveryChannel.SMS, true)));

        ArgumentCaptor<NotificationPreference> captor = ArgumentCaptor.forClass(NotificationPreference.class);
        verify(preferenceRepository).save(captor.capture());
        NotificationPreference inserted = captor.getValue();
        assertNull(inserted.getId());
        assertEquals(USER_ID, inserted.getUserId());
        assertEquals(NotificationKind.BOOKING_CANCELLED, inserted.getKind());
        assertEquals(DeliveryChannel.SMS, inserted.getChannel());
        assertTrue(inserted.isEnabled());
    }

    @Test
    void updatePreferences_existingValue_updatesSameRow() {
        NotificationPreference existing = saved(NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.EMAIL, true);
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of(existing));

        preferenceService.updatePreferences(
                USER_ID,
                List.of(new NotificationPreferenceDto(
                        NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.EMAIL, false)));

        verify(preferenceRepository).save(existing);
        assertFalse(existing.isEnabled());
    }

    @Test
    void updatePreferences_missingChannel_throwsInvalidInputException() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        assertThrows(
                InvalidInputException.class,
                () -> preferenceService.updatePreferences(
                        USER_ID, List.of(new NotificationPreferenceDto(NotificationKind.REMINDER, null, true))));
        verify(preferenceRepository, never()).save(any());
    }

    // endregion

    // region enabledDeliveries

    @Test
    void enabledDeliveries_nothingSaved_returnsEmailOnly() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL),
                preferenceService.enabledDeliveries(USER_ID, NotificationKind.BOOKING_CONFIRMED));
    }

    @Test
    void enabledDeliveries_savedValues_overrideDefaults() {
        when(preferenceRepository.findByUserId(USER_ID))
                .thenReturn(List.of(
                        saved(NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.EMAIL, false),
                        saved(NotificationKind.BOOKING_CONFIRMED, DeliveryChannel.SMS, true)));

        assertEquals(
                EnumSet.of(DeliveryChannel.SMS),
                preferenceService.enabledDeliveries(USER_ID, NotificationKind.BOOKING_CONFIRMED));
    }

    @Test
    void enabledDeliveries_guest_returnsDefaultsWithoutLookup() {
        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL),
                preferenceService.enabledDeliveries(null, NotificationKind.BOOKING_CONFIRMED));
        verifyNoInteractions(preferenceRepository);
    }

    @Test
    void enabledDeliveries_inAppOnlyKindNothingSaved_returnsNoChannel() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        assertEquals(
                EnumSet.noneOf(DeliveryChannel.class),
                preferenceService.enabledDeliveries(USER_ID, NotificationKind.REVIEW_RECEIVED));
    }

    @Test
    void enabledDeliveries_refundReceivedNothingSaved_returnsEmailOnly() {
        when(preferenceRepository.findByUserId(USER_ID)).thenReturn(List.of());

        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL),
                preferenceService.enabledDeliveries(USER_ID, NotificationKind.REFUND_RECEIVED));
    }

    @Test
    void enabledDeliveries_inAppOnlyKindEmailSaved_returnsEmail() {
        when(preferenceRepository.findByUserId(USER_ID))
                .thenReturn(List.of(saved(NotificationKind.REVIEW_RECEIVED, DeliveryChannel.EMAIL, true)));

        assertEquals(
                EnumSet.of(DeliveryChannel.EMAIL),
                preferenceService.enabledDeliveries(USER_ID, NotificationKind.REVIEW_RECEIVED));
    }

    // endregion

    // region helpers

    private NotificationPreference saved(NotificationKind kind, DeliveryChannel channel, boolean enabled) {
        NotificationPreference p = new NotificationPreference();
        p.setId(1L);
        p.setUserId(USER_ID);
        p.setKind(kind);
        p.setChannel(channel);
        p.setEnabled(enabled);
        return p;
    }

    // endregion
}
