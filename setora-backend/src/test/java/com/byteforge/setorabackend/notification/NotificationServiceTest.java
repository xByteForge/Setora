package com.byteforge.setorabackend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.notification.dtos.NotificationResponseDto;
import jakarta.persistence.EntityNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final int USER_ID = 100;
    private static final int OTHER_USER_ID = 999;
    private static final long NOTIFICATION_ID = 5L;

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    // region getMyNotifications

    @Test
    void getMyNotifications_notificationsExist_returnsMappedPage() {
        Notification notification = notification(USER_ID);
        when(notificationRepository.findByRecipientId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(notification), inv.getArgument(1), 1));

        PagedModel<NotificationResponseDto> result =
                notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), false);

        NotificationResponseDto dto = result.getContent().getFirst();
        assertEquals(NOTIFICATION_ID, dto.id());
        assertEquals(NotificationKind.BOOKING_CONFIRMED, dto.kind());
        assertEquals("Booking confirmed", dto.title());
        assertFalse(dto.read());
    }

    @Test
    void getMyNotifications_anyRequest_sortsNewestFirst() {
        when(notificationRepository.findByRecipientId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

        notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), false);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationRepository).findByRecipientId(eq(USER_ID), captor.capture());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    void getMyNotifications_unreadOnlyFalse_doesNotFilterByRead() {
        when(notificationRepository.findByRecipientId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

        notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), false);

        verify(notificationRepository, never()).findByRecipientIdAndReadFalse(anyInt(), any(Pageable.class));
    }

    @Test
    void getMyNotifications_unreadOnlyTrue_queriesOnlyUnread() {
        when(notificationRepository.findByRecipientIdAndReadFalse(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

        notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), true);

        verify(notificationRepository, never()).findByRecipientId(anyInt(), any(Pageable.class));
    }

    @Test
    void getMyNotifications_unreadOnlyTrue_returnsMappedPage() {
        Notification notification = notification(USER_ID);
        when(notificationRepository.findByRecipientIdAndReadFalse(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(notification), inv.getArgument(1), 1));

        PagedModel<NotificationResponseDto> result =
                notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), true);

        assertEquals(NOTIFICATION_ID, result.getContent().getFirst().id());
    }

    @Test
    void getMyNotifications_unreadOnlyTrue_sortsNewestFirst() {
        when(notificationRepository.findByRecipientIdAndReadFalse(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

        notificationService.getMyNotifications(USER_ID, new PaginationParams(0, 10), true);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(notificationRepository).findByRecipientIdAndReadFalse(eq(USER_ID), captor.capture());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    // endregion

    // region getUnreadCount

    @Test
    void getUnreadCount_anyUser_returnsRepositoryCount() {
        when(notificationRepository.countByRecipientIdAndReadFalse(USER_ID)).thenReturn(3L);

        assertEquals(3L, notificationService.getUnreadCount(USER_ID));
    }

    // endregion

    // region markAsRead

    @Test
    void markAsRead_ownNotification_marksItRead() {
        Notification notification = notification(USER_ID);
        when(notificationRepository.findById(NOTIFICATION_ID)).thenReturn(Optional.of(notification));

        NotificationResponseDto result = notificationService.markAsRead(USER_ID, NOTIFICATION_ID);

        assertTrue(notification.isRead());
        assertTrue(result.read());
    }

    @Test
    void markAsRead_otherUsersNotification_throwsAccessDeniedException() {
        when(notificationRepository.findById(NOTIFICATION_ID)).thenReturn(Optional.of(notification(OTHER_USER_ID)));

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class, () -> notificationService.markAsRead(USER_ID, NOTIFICATION_ID));
        assertEquals("You can only read your own notifications", ex.getMessage());
    }

    @Test
    void markAsRead_notFound_throwsEntityNotFoundException() {
        when(notificationRepository.findById(NOTIFICATION_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> notificationService.markAsRead(USER_ID, NOTIFICATION_ID));
    }

    // endregion

    // region helpers

    private Notification notification(int recipientId) {
        Notification n = new Notification();
        n.setId(NOTIFICATION_ID);
        n.setRecipientId(recipientId);
        n.setKind(NotificationKind.BOOKING_CONFIRMED);
        n.setTitle("Booking confirmed");
        n.setBody("Your booking is confirmed");
        n.setCreatedAt(Instant.parse("2026-12-09T10:00:00Z"));
        return n;
    }

    // endregion
}
