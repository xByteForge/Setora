package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.notification.dtos.NotificationMapper;
import com.byteforge.setorabackend.notification.dtos.NotificationResponseDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional(readOnly = true)
    public PagedModel<NotificationResponseDto> getMyNotifications(
            int userId, PaginationParams pageParams, boolean unreadOnly) {
        Pageable newestFirst = PageRequest.of(
                pageParams.page(),
                pageParams.size(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));

        Page<Notification> notifications = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalse(userId, newestFirst)
                : notificationRepository.findByRecipientId(userId, newestFirst);

        return new PagedModel<>(notifications.map(NotificationMapper::toResponseDto));
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(int userId) {
        return notificationRepository.countByRecipientIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponseDto markAsRead(int userId, long notificationId) {
        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new EntityNotFoundException("Notification not found"));

        if (notification.getRecipientId() != userId) {
            throw new AccessDeniedException("You can only read your own notifications");
        }

        notification.setRead(true);
        return NotificationMapper.toResponseDto(notification);
    }
}
