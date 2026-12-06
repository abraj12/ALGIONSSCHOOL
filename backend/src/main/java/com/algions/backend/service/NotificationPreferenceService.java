package com.algions.backend.service;

import com.algions.backend.dto.notifications.NotificationPreferencesResponse;
import com.algions.backend.dto.notifications.UpdateNotificationPreferencesRequest;
import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.NotificationPreference;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.NotificationPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final TeacherLookupService teacherLookupService;

    public NotificationPreferenceService(
            NotificationPreferenceRepository preferenceRepository,
            TeacherLookupService teacherLookupService) {
        this.preferenceRepository = preferenceRepository;
        this.teacherLookupService = teacherLookupService;
    }

    @Transactional(readOnly = true)
    public NotificationPreferencesResponse getPreferences(String teacherEmail) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return preferenceRepository.findByTeacher_Id(teacher.getId())
                .map(this::toResponse)
                .orElseGet(() -> new NotificationPreferencesResponse(true, true, true, true, Instant.now()));
    }

    @Transactional
    public NotificationPreferencesResponse updatePreferences(
            String teacherEmail,
            UpdateNotificationPreferencesRequest request) {

        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        NotificationPreference preference = preferenceRepository.findByTeacher_Id(teacher.getId())
                .orElseGet(() -> {
                    NotificationPreference created = new NotificationPreference();
                    created.setTeacher(teacher);
                    return created;
                });

        preference.setPushEnabled(Boolean.TRUE.equals(request.pushEnabled()));
        preference.setAnnouncementsEnabled(Boolean.TRUE.equals(request.announcementsEnabled()));
        preference.setAttendanceEnabled(Boolean.TRUE.equals(request.attendanceEnabled()));
        preference.setRemindersEnabled(Boolean.TRUE.equals(request.remindersEnabled()));

        return toResponse(preferenceRepository.save(preference));
    }

    @Transactional(readOnly = true)
    public boolean isPushEnabledForCategory(UUID teacherId, NotificationCategory category) {
        NotificationPreference pref = preferenceRepository.findByTeacher_Id(teacherId).orElse(null);
        if (pref == null) {
            return true;
        }
        if (!pref.isPushEnabled()) {
            return false;
        }
        return switch (category) {
            case ANNOUNCEMENT -> pref.isAnnouncementsEnabled();
            case ATTENDANCE -> pref.isAttendanceEnabled();
            case REMINDER, TIMETABLE -> pref.isRemindersEnabled();
            case SYSTEM -> true;
        };
    }

    private NotificationPreferencesResponse toResponse(NotificationPreference entity) {
        return new NotificationPreferencesResponse(
                entity.isPushEnabled(),
                entity.isAnnouncementsEnabled(),
                entity.isAttendanceEnabled(),
                entity.isRemindersEnabled(),
                entity.getUpdatedAt()
        );
    }
}
