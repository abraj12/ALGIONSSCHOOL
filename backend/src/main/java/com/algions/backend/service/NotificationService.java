package com.algions.backend.service;

import com.algions.backend.config.FirebaseProperties;
import com.algions.backend.dto.notifications.NotificationPageResponse;
import com.algions.backend.dto.notifications.NotificationResponse;
import com.algions.backend.dto.notifications.OperationStatusResponse;
import com.algions.backend.dto.notifications.UnreadCountResponse;
import com.algions.backend.entity.DeviceInstallation;
import com.algions.backend.entity.Notification;
import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.NotificationDeliveryStatus;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.DeviceInstallationRepository;
import com.algions.backend.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final int MAX_PAGE_SIZE = 50;

    private final NotificationRepository notificationRepository;
    private final DeviceInstallationRepository deviceInstallationRepository;
    private final NotificationPreferenceService preferenceService;
    private final TeacherLookupService teacherLookupService;
    private final FirebaseProperties firebaseProperties;
    private final FcmPushSender fcmPushSender;

    public NotificationService(
            NotificationRepository notificationRepository,
            DeviceInstallationRepository deviceInstallationRepository,
            NotificationPreferenceService preferenceService,
            TeacherLookupService teacherLookupService,
            FirebaseProperties firebaseProperties,
            FcmPushSender fcmPushSender) {
        this.notificationRepository = notificationRepository;
        this.deviceInstallationRepository = deviceInstallationRepository;
        this.preferenceService = preferenceService;
        this.teacherLookupService = teacherLookupService;
        this.firebaseProperties = firebaseProperties;
        this.fcmPushSender = fcmPushSender;
    }

    public record NotificationDispatchCommand(
            String title,
            String body,
            String pushTitle,
            String pushBody,
            NotificationCategory category,
            boolean important,
            String referenceType,
            UUID referenceId,
            String deduplicationKey,
            boolean attemptPush
    ) {
        public NotificationDispatchCommand(
                String title,
                String body,
                NotificationCategory category,
                boolean important,
                String referenceType,
                UUID referenceId,
                String deduplicationKey,
                boolean attemptPush) {
            this(title, body, title, body, category, important, referenceType, referenceId, deduplicationKey, attemptPush);
        }
    }

    /**
     * Persists the notification in a fresh transaction before attempting FCM
     * delivery, so push failures or missing Firebase config never roll back
     * attendance writes or lose in-app history.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificationResponse createAndDispatch(UUID recipientId, NotificationDispatchCommand command) {
        if (command.deduplicationKey() != null && !command.deduplicationKey().isBlank()) {
            Notification existing = notificationRepository
                    .findByRecipient_IdAndDeduplicationKey(recipientId, command.deduplicationKey())
                    .orElse(null);
            if (existing != null) {
                return toResponse(existing);
            }
        }

        Teacher recipient = teacherLookupService.requireActiveTeacherById(recipientId);

        Notification entity = new Notification();
        entity.setRecipient(recipient);
        entity.setTitle(truncate(command.title(), 120));
        entity.setBody(truncate(command.body(), 1000));
        entity.setCategory(command.category());
        entity.setImportant(command.important());
        entity.setRead(false);
        entity.setReferenceType(command.referenceType());
        entity.setReferenceId(command.referenceId());
        entity.setDeduplicationKey(command.deduplicationKey());
        entity.setDeliveryStatus(NotificationDeliveryStatus.NOT_CONFIGURED);

        Notification saved = notificationRepository.saveAndFlush(entity);

        if (!command.attemptPush()) {
            return toResponse(saved);
        }

        try {
            if (!firebaseProperties.isEnabled()) {
                saved.setDeliveryStatus(NotificationDeliveryStatus.NOT_CONFIGURED);
            } else if (!preferenceService.isPushEnabledForCategory(recipient.getId(), command.category())) {
                saved.setDeliveryStatus(NotificationDeliveryStatus.SUPPRESSED_BY_PREFERENCE);
            } else {
                List<String> fids = deviceInstallationRepository
                        .findByTeacher_IdAndActiveTrue(recipient.getId())
                        .stream()
                        .map(DeviceInstallation::getInstallationId)
                        .toList();

                if (fids.isEmpty()) {
                    saved.setDeliveryStatus(NotificationDeliveryStatus.NO_REGISTERED_INSTALLATIONS);
                } else {
                    Map<String, String> data = buildPushData(saved);
                    String pushTitle = truncate(
                            command.pushTitle() != null ? command.pushTitle() : saved.getTitle(),
                            120
                    );
                    String pushBody = truncate(
                            command.pushBody() != null ? command.pushBody() : saved.getBody(),
                            300
                    );
                    FcmPushSender.FcmDispatchResult result = fcmPushSender.sendToInstallations(
                            fids, pushTitle, pushBody, data
                    );
                    saved.setDeliveryStatus(result.status());
                    saved.setFirebaseMessageId(result.primaryMessageId());

                    if (!result.unregisteredInstallationIds().isEmpty()) {
                        deviceInstallationRepository.deactivateByInstallationIds(
                                result.unregisteredInstallationIds(),
                                Instant.now()
                        );
                    }
                }
            }
            saved = notificationRepository.save(saved);
        } catch (RuntimeException ex) {
            log.warn("Notification push dispatch failed cleanly ({}).", ex.getClass().getSimpleName());
            saved.setDeliveryStatus(NotificationDeliveryStatus.FAILED);
            saved = notificationRepository.save(saved);
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse listNotifications(
            String teacherEmail,
            String filter,
            int page,
            int size) {

        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<Notification> resultPage = "UNREAD".equalsIgnoreCase(filter)
                ? notificationRepository.findByRecipient_IdAndReadFalseOrderByCreatedAtDesc(teacher.getId(), pageable)
                : notificationRepository.findByRecipient_IdOrderByCreatedAtDesc(teacher.getId(), pageable);

        long unreadCount = notificationRepository.countByRecipient_IdAndReadFalse(teacher.getId());

        return new NotificationPageResponse(
                resultPage.getContent().stream().map(this::toResponse).toList(),
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                unreadCount
        );
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(String teacherEmail) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        return new UnreadCountResponse(notificationRepository.countByRecipient_IdAndReadFalse(teacher.getId()));
    }

    @Transactional(readOnly = true)
    public NotificationResponse getNotification(String teacherEmail, UUID notificationId) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        Notification notification = notificationRepository
                .findByIdAndRecipient_Id(notificationId, teacher.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        return toResponse(notification);
    }

    @Transactional
    public NotificationResponse markRead(String teacherEmail, UUID notificationId) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        Notification notification = notificationRepository
                .findByIdAndRecipient_Id(notificationId, teacher.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    @Transactional
    public OperationStatusResponse markAllRead(String teacherEmail) {
        Teacher teacher = teacherLookupService.requireActiveTeacherByEmail(teacherEmail);
        int updated = notificationRepository.markAllReadForRecipient(teacher.getId(), Instant.now());
        return new OperationStatusResponse(true, updated + " notifications marked as read");
    }

    private Map<String, String> buildPushData(Notification saved) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("notificationId", saved.getId().toString());
        data.put("category", saved.getCategory().name());
        data.put("destination", "notifications");
        if (saved.getReferenceType() != null && !saved.getReferenceType().isBlank()) {
            data.put("referenceType", saved.getReferenceType());
        }
        if (saved.getReferenceId() != null) {
            data.put("referenceId", saved.getReferenceId().toString());
        }
        return data;
    }

    private NotificationResponse toResponse(Notification entity) {
        return new NotificationResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getBody(),
                entity.getCategory(),
                entity.isImportant(),
                entity.isRead(),
                entity.getCreatedAt(),
                entity.getReadAt(),
                entity.getReferenceType(),
                entity.getReferenceId(),
                entity.getDeliveryStatus()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
