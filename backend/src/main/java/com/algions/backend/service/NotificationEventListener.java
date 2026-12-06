package com.algions.backend.service;

import com.algions.backend.entity.NotificationCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onManualAttendanceSaved(AttendanceNotificationEvents.ManualAttendanceSaved event) {
        try {
            String title = "Attendance saved — " + event.grade() + " " + event.section();
            String body = String.format(
                    "%s (%s): %d present, %d absent, %d late, %d unmarked.",
                    event.subject(),
                    event.date(),
                    event.present(),
                    event.absent(),
                    event.late(),
                    event.unmarked()
            );
            String dedupKey = "ATTENDANCE_SUBMIT:" + event.classId()
                    + ":" + event.date()
                    + ":" + event.present() + "-" + event.absent() + "-" + event.late() + "-" + event.unmarked();

            notificationService.createAndDispatch(
                    event.teacherId(),
                    new NotificationService.NotificationDispatchCommand(
                            title,
                            body,
                            title,
                            body,
                            NotificationCategory.ATTENDANCE,
                            false,
                            "ATTENDANCE",
                            event.classId(),
                            dedupKey,
                            true
                    )
            );
        } catch (RuntimeException ex) {
            log.warn("Post-commit manual attendance notification dispatch skipped ({}).", ex.getClass().getSimpleName());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onQrCheckInRecorded(AttendanceNotificationEvents.QrCheckInRecorded event) {
        try {
            String inboxTitle = "QR check-in recorded — " + event.studentName();
            String inboxBody = String.format(
                    "Checked in for %s %s on %s.",
                    event.grade(),
                    event.section(),
                    event.date()
            );
            String pushTitle = "QR check-in recorded";
            String pushBody = String.format(
                    "Attendance updated for %s %s (%s).",
                    event.grade(),
                    event.section(),
                    event.date()
            );
            String dedupKey = "QR_CHECKIN:" + event.classId() + ":" + event.studentId() + ":" + event.date();

            notificationService.createAndDispatch(
                    event.teacherId(),
                    new NotificationService.NotificationDispatchCommand(
                            inboxTitle,
                            inboxBody,
                            pushTitle,
                            pushBody,
                            NotificationCategory.ATTENDANCE,
                            false,
                            "CLASS",
                            event.classId(),
                            dedupKey,
                            true
                    )
            );
        } catch (RuntimeException ex) {
            log.warn("Post-commit QR attendance notification dispatch skipped ({}).", ex.getClass().getSimpleName());
        }
    }
}
