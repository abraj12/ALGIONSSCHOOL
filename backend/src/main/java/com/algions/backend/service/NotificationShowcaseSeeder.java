package com.algions.backend.service;

import com.algions.backend.entity.NotificationCategory;
import com.algions.backend.entity.SchoolNotice;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.SchoolNoticeRepository;
import com.algions.backend.repository.TeacherRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Seeds idempotent sample school notices and inbox notifications for the
 * bootstrap teacher when APP_SHOWCASE_MODE=true. Independent of
 * APP_DEMO_DATA_ENABLED so classes/students/attendance are never altered.
 */
@Configuration
@ConditionalOnProperty(
        prefix = "app.showcase",
        name = "enabled",
        havingValue = "true"
)
public class NotificationShowcaseSeeder {

    private static final Logger log = LoggerFactory.getLogger(NotificationShowcaseSeeder.class);

    @Value("${BOOTSTRAP_TEACHER_EMAIL:teacher@algions.edu}")
    private String bootstrapEmail;

    private record NoticeSeed(
            String seedKey,
            String title,
            String summary,
            String message,
            String category,
            boolean important,
            long hoursOffset
    ) {
    }

    @Bean
    @Order(3)
    CommandLineRunner seedShowcaseNoticesAndNotifications(
            TeacherRepository teacherRepository,
            SchoolNoticeRepository schoolNoticeRepository,
            NotificationService notificationService) {

        return args -> {
            if (bootstrapEmail == null || bootstrapEmail.isBlank()) {
                log.info("Notification showcase seeding skipped: no bootstrap teacher configured.");
                return;
            }

            Teacher teacher = teacherRepository.findByEmailIgnoreCase(bootstrapEmail.trim()).orElse(null);
            if (teacher == null) {
                log.info("Notification showcase seeding skipped: bootstrap teacher does not exist yet.");
                return;
            }

            Instant now = Instant.now();
            List<NoticeSeed> notices = List.of(
                    new NoticeSeed(
                            "SHOWCASE_PTM",
                            "Quarterly Parent-Teacher Meeting",
                            "Sample consultation schedule shared for upcoming review session.",
                            "Demo Notice: Quarterly Parent-Teacher consultations begin at 10:00 AM on the next scheduled academic review day. Review your class roster summaries before parent check-ins.",
                            "Academic",
                            true,
                            -2
                    ),
                    new NoticeSeed(
                            "SHOWCASE_REPORT_CARDS",
                            "Mid-Term Report Cards Due",
                            "Sample submission reminder for assigned classes before term review.",
                            "Demo Notice: Please finalize mid-term attendance totals and internal grade sheets for your assigned sections prior to the term review cutoff.",
                            "Deadline",
                            true,
                            -12
                    ),
                    new NoticeSeed(
                            "SHOWCASE_SPORTS_DAY",
                            "Annual Sports Day Volunteer Sign-Up",
                            "Sample activity notice for staff coordination.",
                            "Demo Notice: Faculty volunteers are invited to confirm track-and-field supervision preferences for Annual Sports Day.",
                            "Activity",
                            false,
                            -24
                    ),
                    new NoticeSeed(
                            "SHOWCASE_TIMETABLE",
                            "Updated Class Timetable Active",
                            "Sample timetable reminder for Monday–Saturday teaching slots.",
                            "Demo Notice: The updated Monday–Saturday timetable is active on your Classes tab with Ongoing, Upcoming, and Missed status indicators.",
                            "Timetable",
                            false,
                            -36
                    )
            );

            for (NoticeSeed seed : notices) {
                if (!schoolNoticeRepository.existsByRecipient_IdAndSeedKey(teacher.getId(), seed.seedKey())) {
                    SchoolNotice notice = new SchoolNotice();
                    notice.setRecipient(teacher);
                    notice.setSeedKey(seed.seedKey());
                    notice.setTitle(seed.title());
                    notice.setSummary(seed.summary());
                    notice.setMessage(seed.message());
                    notice.setCategory(seed.category());
                    notice.setImportant(seed.important());
                    notice.setPublishedAt(now.plus(seed.hoursOffset(), ChronoUnit.HOURS));
                    notice.setActive(true);
                    notice.setSourceLabel("School Administration (Showcase Sample)");
                    schoolNoticeRepository.save(notice);
                }
            }

            seedInboxItem(notificationService, teacher,
                    "SEED_WELCOME",
                    "Welcome to ALGIONS SCHOOL",
                    "Showcase notification inbox and notice feed are connected to the Spring Boot backend.",
                    NotificationCategory.SYSTEM,
                    false);

            seedInboxItem(notificationService, teacher,
                    "SEED_CLASSES_READY",
                    "Your classes are ready",
                    "Assigned classes and weekly schedules are available on the Home and Classes tabs.",
                    NotificationCategory.TIMETABLE,
                    false);

            seedInboxItem(notificationService, teacher,
                    "SEED_ATTENDANCE_READY",
                    "Attendance module is ready",
                    "Submitting manual roll-call or scanning a student QR card will record an inbox alert here.",
                    NotificationCategory.ATTENDANCE,
                    false);

            seedInboxItem(notificationService, teacher,
                    "SEED_ANNOUNCEMENT",
                    "New school announcement",
                    "Quarterly Parent-Teacher Meeting sample notice is available in School Notices.",
                    NotificationCategory.ANNOUNCEMENT,
                    true);
        };
    }

    private void seedInboxItem(
            NotificationService notificationService,
            Teacher teacher,
            String dedupKey,
            String title,
            String body,
            NotificationCategory category,
            boolean important) {

        notificationService.createAndDispatch(
                teacher.getId(),
                new NotificationService.NotificationDispatchCommand(
                        title,
                        body,
                        title,
                        body,
                        category,
                        important,
                        null,
                        null,
                        dedupKey,
                        false
                )
        );
    }
}
