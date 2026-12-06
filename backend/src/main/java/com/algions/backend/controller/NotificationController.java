package com.algions.backend.controller;

import com.algions.backend.dto.notifications.NotificationPageResponse;
import com.algions.backend.dto.notifications.NotificationPreferencesResponse;
import com.algions.backend.dto.notifications.NotificationResponse;
import com.algions.backend.dto.notifications.OperationStatusResponse;
import com.algions.backend.dto.notifications.UnreadCountResponse;
import com.algions.backend.dto.notifications.UpdateNotificationPreferencesRequest;
import com.algions.backend.service.NotificationPreferenceService;
import com.algions.backend.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationPreferenceService preferenceService;

    public NotificationController(
            NotificationService notificationService,
            NotificationPreferenceService preferenceService) {
        this.notificationService = notificationService;
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<NotificationPageResponse> getNotifications(
            @RequestParam(defaultValue = "ALL") String filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.listNotifications(authentication.getName(), filter, page, size)
        );
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(Authentication authentication) {
        return ResponseEntity.ok(
                notificationService.getUnreadCount(authentication.getName())
        );
    }

    @GetMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse> getNotification(
            @PathVariable UUID notificationId,
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.getNotification(authentication.getName(), notificationId)
        );
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markRead(
            @PathVariable UUID notificationId,
            Authentication authentication) {

        return ResponseEntity.ok(
                notificationService.markRead(authentication.getName(), notificationId)
        );
    }

    @PatchMapping("/read-all")
    public ResponseEntity<OperationStatusResponse> markAllRead(Authentication authentication) {
        return ResponseEntity.ok(
                notificationService.markAllRead(authentication.getName())
        );
    }

    @GetMapping("/preferences")
    public ResponseEntity<NotificationPreferencesResponse> getPreferences(Authentication authentication) {
        return ResponseEntity.ok(
                preferenceService.getPreferences(authentication.getName())
        );
    }

    @PutMapping("/preferences")
    public ResponseEntity<NotificationPreferencesResponse> updatePreferences(
            @Valid @RequestBody UpdateNotificationPreferencesRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                preferenceService.updatePreferences(authentication.getName(), request)
        );
    }
}
