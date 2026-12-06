package com.algions.backend;

import com.algions.backend.config.FirebaseAdminConfig;
import com.algions.backend.config.FirebaseProperties;
import com.algions.backend.entity.DeviceInstallation;
import com.algions.backend.entity.Notification;
import com.algions.backend.entity.NotificationDeliveryStatus;
import com.algions.backend.entity.SchoolClass;
import com.algions.backend.entity.SchoolNotice;
import com.algions.backend.entity.Student;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.DeviceInstallationRepository;
import com.algions.backend.repository.NotificationPreferenceRepository;
import com.algions.backend.repository.NotificationRepository;
import com.algions.backend.repository.SchoolClassRepository;
import com.algions.backend.repository.SchoolNoticeRepository;
import com.algions.backend.repository.StudentRepository;
import com.algions.backend.repository.TeacherRepository;
import com.algions.backend.security.JwtService;
import com.algions.backend.service.FcmPushSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class NotificationSystemTests {

    @Autowired private WebApplicationContext context;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private SchoolClassRepository schoolClassRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private DeviceInstallationRepository deviceInstallationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SchoolNoticeRepository schoolNoticeRepository;
    @Autowired private NotificationPreferenceRepository preferenceRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private FirebaseProperties firebaseProperties;

    @MockitoBean
    private FcmPushSender fcmPushSender;

    private MockMvc mockMvc;
    private Teacher primaryTeacher;
    private Teacher otherTeacher;
    private String primaryToken;
    private String otherToken;
    private SchoolClass ownedClass;
    private List<Student> activeStudents;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        firebaseProperties.setEnabled(false);
        reset(fcmPushSender);

        notificationRepository.deleteAll();
        deviceInstallationRepository.deleteAll();
        schoolNoticeRepository.deleteAll();
        preferenceRepository.deleteAll();

        primaryTeacher = teacherRepository.findByEmailIgnoreCase("teacher@algions.edu").orElseThrow();
        primaryToken = jwtService.generateToken(primaryTeacher.getEmail(), primaryTeacher.getRole());

        String otherEmail = "second-teacher-" + UUID.randomUUID() + "@algions.edu";
        otherTeacher = new Teacher();
        otherTeacher.setFullName("Second Teacher");
        otherTeacher.setEmail(otherEmail);
        otherTeacher.setPasswordHash(passwordEncoder.encode("SecondStrongPass123"));
        otherTeacher.setRole("TEACHER");
        otherTeacher.setActive(true);
        otherTeacher = teacherRepository.save(otherTeacher);
        otherToken = jwtService.generateToken(otherTeacher.getEmail(), otherTeacher.getRole());

        ownedClass = schoolClassRepository.findByTeacher_Id(primaryTeacher.getId()).get(0);
        activeStudents = studentRepository.findBySchoolClass_IdAndActiveTrueOrderByRollNumberAsc(ownedClass.getId());
    }

    @Test
    void fidRegistrationRequiresAuthIsIdempotentAndTransfersOwnershipOnAccountSwitch() throws Exception {
        String fid = "fid-device-" + UUID.randomUUID();
        String body = "{\"installationId\":\"" + fid + "\",\"platform\":\"ANDROID\",\"appVersion\":\"1.0\"}";

        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(content().string(not(containsString(fid))));

        // Re-register same FID for same teacher -> still 1 row
        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        assertEquals(1L, deviceInstallationRepository.count());

        // Another teacher cannot unregister primaryTeacher's FID
        mockMvc.perform(delete("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"installationId\":\"" + fid + "\"}"))
                .andExpect(status().isOk());

        DeviceInstallation stillPrimary = deviceInstallationRepository.findByInstallationId(fid).orElseThrow();
        assertTrue(stillPrimary.isActive());
        assertEquals(primaryTeacher.getId(), stillPrimary.getTeacher().getId());

        // When second teacher signs in on the same device install and registers FID, ownership transfers safely
        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        assertEquals(1L, deviceInstallationRepository.count());
        assertFalse(deviceInstallationRepository.existsByTeacher_IdAndActiveTrue(primaryTeacher.getId()));
        assertTrue(deviceInstallationRepository.existsByTeacher_IdAndActiveTrue(otherTeacher.getId()));

        // Now second teacher can unregister it
        mockMvc.perform(delete("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"installationId\":\"" + fid + "\"}"))
                .andExpect(status().isOk());
        assertFalse(deviceInstallationRepository.existsByTeacher_IdAndActiveTrue(otherTeacher.getId()));
    }

    @Test
    void inboxAndNoticesEnforceTeacherOwnershipFiltersAndIdempotentMarkRead() throws Exception {
        Notification unreadMine = saveNotification(primaryTeacher, "Mine Unread", false);
        Notification readMine = saveNotification(primaryTeacher, "Mine Read", true);
        Notification unreadOther = saveNotification(otherTeacher, "Other Unread", false);

        SchoolNotice myNotice = saveNotice(primaryTeacher, "My Notice");
        SchoolNotice otherNotice = saveNotice(otherTeacher, "Other Teacher Notice");

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        mockMvc.perform(get("/api/v1/notifications?filter=UNREAD&page=0&size=20")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(unreadMine.getId().toString()))
                .andExpect(jsonPath("$.unreadCount").value(1));

        // Cannot inspect or mark another teacher's notification
        mockMvc.perform(get("/api/v1/notifications/" + unreadOther.getId())
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/notifications/" + unreadOther.getId() + "/read")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isNotFound());

        // Mark-one-read twice is idempotent and decrements unread count
        mockMvc.perform(patch("/api/v1/notifications/" + unreadMine.getId() + "/read")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        Instant firstReadAt = notificationRepository.findById(unreadMine.getId()).orElseThrow().getReadAt();

        mockMvc.perform(patch("/api/v1/notifications/" + unreadMine.getId() + "/read")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        assertEquals(firstReadAt, notificationRepository.findById(unreadMine.getId()).orElseThrow().getReadAt());
        assertEquals(1L, notificationRepository.countByRecipient_IdAndReadFalse(otherTeacher.getId()));

        // Mark-all-read leaves otherTeacher unread notifications untouched
        Notification secondMine = saveNotification(primaryTeacher, "Second Mine Unread", false);
        mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk());

        assertEquals(0L, notificationRepository.countByRecipient_IdAndReadFalse(primaryTeacher.getId()));
        assertEquals(1L, notificationRepository.countByRecipient_IdAndReadFalse(otherTeacher.getId()));
        assertTrue(notificationRepository.findById(secondMine.getId()).orElseThrow().isRead());
        assertTrue(notificationRepository.findById(readMine.getId()).orElseThrow().isRead());

        // School notices are teacher-scoped
        mockMvc.perform(get("/api/v1/notices")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(myNotice.getId().toString()));

        mockMvc.perform(get("/api/v1/notices/" + otherNotice.getId())
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void manualAttendanceAndQrCheckInCreateNotificationsAfterCommitEvenWhenPushFails() throws Exception {
        firebaseProperties.setEnabled(true);
        String fid = "fid-live-" + UUID.randomUUID();
        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"installationId\":\"" + fid + "\"}"))
                .andExpect(status().isOk());

        when(fcmPushSender.sendToInstallations(anyList(), anyString(), anyString(), anyMap()))
                .thenThrow(new RuntimeException("Simulated FCM outage"));

        LocalDate manualDate = LocalDate.now().minusDays(4);
        String bulkBody = "{\"date\":\"" + manualDate + "\",\"records\":["
                + "{\"studentId\":\"" + activeStudents.get(0).getId() + "\",\"status\":\"PRESENT\"},"
                + "{\"studentId\":\"" + activeStudents.get(1).getId() + "\",\"status\":\"ABSENT\"}"
                + "]}";

        // Bulk attendance with 2 students creates ONE notification, and FCM failure never rolls back attendance
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bulkBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.present").value(1))
                .andExpect(jsonPath("$.absent").value(1));

        // Identical retry must not create duplicate notification
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bulkBody))
                .andExpect(status().isOk());

        List<Notification> afterManual = notificationRepository
                .findByRecipient_IdOrderByCreatedAtDesc(primaryTeacher.getId(), org.springframework.data.domain.Pageable.unpaged())
                .getContent();
        assertEquals(1, afterManual.size());
        assertEquals(NotificationDeliveryStatus.FAILED, afterManual.get(0).getDeliveryStatus());
        assertTrue(afterManual.get(0).getTitle().startsWith("Attendance saved"));

        // Verify attendance actually committed in DB by querying roster
        mockMvc.perform(get("/api/v1/classes/" + ownedClass.getId() + "/roster")
                        .param("date", manualDate.toString())
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PRESENT"));

        // Now test QR check-in privacy in push body + UNREGISTERED installation deactivation
        reset(fcmPushSender);
        when(fcmPushSender.sendToInstallations(anyList(), anyString(), anyString(), anyMap()))
                .thenReturn(new FcmPushSender.FcmDispatchResult(
                        NotificationDeliveryStatus.FAILED,
                        null,
                        List.of(fid),
                        0,
                        1
                ));

        Student qrStudent = activeStudents.get(2);
        LocalDate qrDate = LocalDate.now().minusDays(5);
        String qrBody = "{\"qrCode\":\"" + qrStudent.getQrCode() + "\",\"date\":\"" + qrDate + "\"}";

        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qrBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyMarked").value(false));

        // Repeat scan (alreadyMarked = true) does NOT send another notification
        mockMvc.perform(post("/api/v1/classes/" + ownedClass.getId() + "/attendance/qr-checkin")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qrBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyMarked").value(true));

        ArgumentCaptor<String> pushBodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(fcmPushSender, times(1)).sendToInstallations(anyList(), anyString(), pushBodyCaptor.capture(), anyMap());
        assertFalse(pushBodyCaptor.getValue().contains(qrStudent.getName()));
        assertFalse(deviceInstallationRepository.findByInstallationId(fid).orElseThrow().isActive());
    }

    @Test
    void showcaseEndpointsDisabledWhenShowcaseModeIsFalseAndFirebaseMissingSecretThrows() throws Exception {
        mockMvc.perform(get("/api/v1/showcase/notification-capabilities")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showcaseMode").value(false));

        mockMvc.perform(post("/api/v1/showcase/notifications/test")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/showcase/notices")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"summary\":\"S\",\"message\":\"M\",\"category\":\"Academic\",\"important\":false}"))
                .andExpect(status().isForbidden());

        // Preferences API works cleanly and rejects partial payloads
        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pushEnabled\":false}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pushEnabled\":true,\"announcementsEnabled\":false,\"attendanceEnabled\":true,\"remindersEnabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcementsEnabled").value(false));

        FirebaseProperties invalidProps = new FirebaseProperties();
        invalidProps.setEnabled(true);
        invalidProps.setServiceAccountJsonBase64("");
        assertThrows(IllegalStateException.class, () -> new FirebaseAdminConfig().firebaseApp(invalidProps));
    }

    private Notification saveNotification(Teacher recipient, String title, boolean read) {
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setTitle(title);
        notification.setBody("Body for " + title);
        notification.setCategory(com.algions.backend.entity.NotificationCategory.SYSTEM);
        notification.setRead(read);
        if (read) {
            notification.setReadAt(Instant.now());
        }
        notification.setDeliveryStatus(NotificationDeliveryStatus.NOT_CONFIGURED);
        return notificationRepository.save(notification);
    }

    private SchoolNotice saveNotice(Teacher recipient, String title) {
        SchoolNotice notice = new SchoolNotice();
        notice.setRecipient(recipient);
        notice.setTitle(title);
        notice.setSummary("Summary for " + title);
        notice.setMessage("Detailed message for " + title);
        notice.setCategory("Academic");
        notice.setImportant(true);
        notice.setActive(true);
        notice.setSourceLabel("School Administration");
        return schoolNoticeRepository.save(notice);
    }
}
