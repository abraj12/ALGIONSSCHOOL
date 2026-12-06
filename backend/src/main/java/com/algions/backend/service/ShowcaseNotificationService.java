package com.algions.backend.service;

import com.algions.backend.config.FirebaseProperties;
import com.algions.backend.dto.notices.CreateShowcaseNoticeRequest;
import com.algions.backend.dto.notices.SchoolNoticeResponse;
import com.algions.backend.dto.notifications.NotificationResponse;
import com.algions.backend.dto.showcase.ShowcaseCapabilitiesResponse;
import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.Teacher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ShowcaseNotificationService {

    private final boolean showcaseEnabled;
    private final FirebaseProperties firebaseProperties;
    private final DeviceInstallationService deviceInstallationService;
    private final NotificationService notificationService;
    private final SchoolNoticeService schoolNoticeService;
    private final TeacherLookupService teacherLookupService;

    public ShowcaseNotificationService(
            @Value("${app.showcase.enabled:false}") boolean showcaseEnabled,
            FirebaseProperties firebaseProperties,
            DeviceInstallationService deviceInstallationService,
            NotificationService notificationService,
            SchoolNoticeService schoolNoticeService,
            TeacherLookupService teacherLookupService) {
        this.showcaseEnabled = showcaseEnabled;
        this.firebaseProperties = firebaseProperties;
        this.deviceInstallationService = deviceInstallationService;
        this.notificationService = notificationService;
        this.schoolNoticeService = schoolNoticeService;
        this.teacherLookupService = teacherLookupService;
    }

    public ShowcaseCapabilitiesResponse getCapabilities(String teacherEmail) {
        boolean hasInstallation = deviceInstallationService.hasActiveInstallation(teacherEmail);
        return new ShowcaseCapabilitiesResponse(
                showcaseEnabled,
                firebaseProperties.isEnabled(),
                hasInstallation
        );
    }

    public NotificationResponse sendTestPush(String teacherEmail) {
        requireShowcaseEnabled();
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return notificationService.createAndDispatch(
                teacher.getId(),
                new NotificationService.NotificationDispatchCommand(
                        "ALGIONS Showcase Test Push",
                        "Demonstrates authenticated FCM push + Neon notification history for your account.",
                        "ALGIONS Test Notification",
                        "Showcase test push triggered from your teacher portal.",
                        NotificationCategory.SYSTEM,
                        false,
                        null,
                        null,
                        null,
                        true
                )
        );
    }

    public NotificationResponse sendDemoReminder(String teacherEmail) {
        requireShowcaseEnabled();
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return notificationService.createAndDispatch(
                teacher.getId(),
                new NotificationService.NotificationDispatchCommand(
                        "Upcoming Class & Roll-Call Reminder",
                        "Demo reminder: please review your assigned class schedule and submit today's roll call.",
                        "Class Reminder",
                        "Showcase reminder: review today's class schedule and attendance.",
                        NotificationCategory.REMINDER,
                        false,
                        "TIMETABLE",
                        null,
                        null,
                        true
                )
        );
    }

    public SchoolNoticeResponse createShowcaseNotice(
            String teacherEmail,
            CreateShowcaseNoticeRequest request) {
        requireShowcaseEnabled();
        return schoolNoticeService.createShowcaseNotice(teacherEmail, request);
    }

    private void requireShowcaseEnabled() {
        if (!showcaseEnabled) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Showcase notification controls are disabled"
            );
        }
    }
}
