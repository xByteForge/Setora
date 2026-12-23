package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.notification.dtos.NotificationResponseDto;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceDto;
import com.byteforge.setorabackend.notification.preference.NotificationPreferenceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationPreferenceService preferenceService;

    @GetMapping
    public ResponseEntity<@NonNull PagedModel<@NonNull NotificationResponseDto>> getMyNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute PaginationParams pageParams,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return ResponseEntity.ok(notificationService.getMyNotifications(currentUserId(jwt), pageParams, unreadOnly));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Long> getUnreadCount(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(notificationService.getUnreadCount(currentUserId(jwt)));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<@NonNull NotificationResponseDto> markAsRead(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long notificationId) {
        return ResponseEntity.ok(notificationService.markAsRead(currentUserId(jwt), notificationId));
    }

    @GetMapping("/preferences")
    public ResponseEntity<@NonNull List<NotificationPreferenceDto>> getPreferences(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(preferenceService.getPreferences(currentUserId(jwt)));
    }

    @PutMapping("/preferences")
    public ResponseEntity<@NonNull List<NotificationPreferenceDto>> updatePreferences(
            @AuthenticationPrincipal Jwt jwt, @RequestBody List<NotificationPreferenceDto> preferences) {
        return ResponseEntity.ok(preferenceService.updatePreferences(currentUserId(jwt), preferences));
    }

    private int currentUserId(Jwt jwt) {
        return Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
    }
}
