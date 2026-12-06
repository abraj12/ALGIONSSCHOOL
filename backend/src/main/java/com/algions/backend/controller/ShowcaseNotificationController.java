package com.algions.backend.controller;

import com.algions.backend.dto.notices.CreateShowcaseNoticeRequest;
import com.algions.backend.dto.notices.SchoolNoticeResponse;
import com.algions.backend.dto.notifications.NotificationResponse;
import com.algions.backend.dto.showcase.ShowcaseCapabilitiesResponse;
import com.algions.backend.service.ShowcaseNotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/showcase")
public class ShowcaseNotificationController {

    private final ShowcaseNotificationService showcaseService;

    public ShowcaseNotificationController(ShowcaseNotificationService showcaseService) {
        this.showcaseService = showcaseService;
    }

    @GetMapping("/notification-capabilities")
    public ResponseEntity<ShowcaseCapabilitiesResponse> getCapabilities(Authentication authentication) {
        return ResponseEntity.ok(
                showcaseService.getCapabilities(authentication.getName())
        );
    }

    @PostMapping("/notifications/test")
    public ResponseEntity<NotificationResponse> sendTestPush(Authentication authentication) {
        return ResponseEntity.ok(
                showcaseService.sendTestPush(authentication.getName())
        );
    }

    @PostMapping("/notifications/reminder")
    public ResponseEntity<NotificationResponse> sendDemoReminder(Authentication authentication) {
        return ResponseEntity.ok(
                showcaseService.sendDemoReminder(authentication.getName())
        );
    }

    @PostMapping("/notices")
    public ResponseEntity<SchoolNoticeResponse> createShowcaseNotice(
            @Valid @RequestBody CreateShowcaseNoticeRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                showcaseService.createShowcaseNotice(authentication.getName(), request)
        );
    }
}
