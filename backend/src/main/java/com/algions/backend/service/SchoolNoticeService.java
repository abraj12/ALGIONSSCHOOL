package com.algions.backend.service;

import com.algions.backend.dto.notices.CreateShowcaseNoticeRequest;
import com.algions.backend.dto.notices.SchoolNoticeResponse;
import com.algions.backend.dto.notifications.NotificationResponse;
import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.SchoolNotice;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.SchoolNoticeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SchoolNoticeService {

    private final SchoolNoticeRepository schoolNoticeRepository;
    private final TeacherLookupService teacherLookupService;
    private final NotificationService notificationService;

    public SchoolNoticeService(
            SchoolNoticeRepository schoolNoticeRepository,
            TeacherLookupService teacherLookupService,
            NotificationService notificationService) {
        this.schoolNoticeRepository = schoolNoticeRepository;
        this.teacherLookupService = teacherLookupService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<SchoolNoticeResponse> getNotices(String teacherEmail) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return schoolNoticeRepository.findActiveForRecipient(teacher.getId(), Instant.now())
                .stream()
                .map(n -> toResponse(n, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public SchoolNoticeResponse getNotice(String teacherEmail, UUID noticeId) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        SchoolNotice notice = schoolNoticeRepository
                .findActiveByIdAndRecipient(noticeId, teacher.getId(), Instant.now())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notice not found"));
        return toResponse(notice, null);
    }

    public SchoolNoticeResponse createShowcaseNotice(
            String teacherEmail,
            CreateShowcaseNoticeRequest request) {

        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        SchoolNotice notice = new SchoolNotice();
        notice.setRecipient(teacher);
        notice.setTitle(request.title());
        notice.setSummary(request.summary());
        notice.setMessage(request.message());
        notice.setCategory(request.category());
        notice.setImportant(request.important());
        notice.setPublishedAt(Instant.now());
        notice.setActive(true);
        notice.setSourceLabel("Showcase Announcement");

        SchoolNotice saved = schoolNoticeRepository.save(notice);

        NotificationResponse dispatchResult = notificationService.createAndDispatch(
                teacher.getId(),
                new NotificationService.NotificationDispatchCommand(
                        saved.getTitle(),
                        saved.getSummary(),
                        saved.getTitle(),
                        saved.getSummary(),
                        NotificationCategory.ANNOUNCEMENT,
                        saved.isImportant(),
                        "NOTICE",
                        saved.getId(),
                        "SHOWCASE_NOTICE:" + saved.getId(),
                        true
                )
        );

        return toResponse(saved, dispatchResult.deliveryStatus());
    }

    private SchoolNoticeResponse toResponse(
            SchoolNotice entity,
            com.algions.backend.entity.NotificationDeliveryStatus deliveryStatus) {
        return new SchoolNoticeResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getSummary(),
                entity.getMessage(),
                entity.getCategory(),
                entity.isImportant(),
                entity.getPublishedAt(),
                entity.getExpiresAt(),
                entity.getSourceLabel(),
                deliveryStatus
        );
    }
}
