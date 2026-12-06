package com.algions.backend;

import com.algions.backend.config.FirebaseProperties;
import com.algions.backend.entity.NotificationDeliveryStatus;
import com.algions.backend.entity.Teacher;
import com.algions.backend.repository.DeviceInstallationRepository;
import com.algions.backend.repository.NotificationRepository;
import com.algions.backend.repository.SchoolNoticeRepository;
import com.algions.backend.repository.TeacherRepository;
import com.algions.backend.security.JwtService;
import com.algions.backend.service.FcmPushSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "SPRING_DATASOURCE_URL=jdbc:h2:mem:algions_showcase_test",
        "APP_SHOWCASE_MODE=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class NotificationShowcaseTests {

    @Autowired private WebApplicationContext context;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private SchoolNoticeRepository schoolNoticeRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private DeviceInstallationRepository deviceInstallationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private FirebaseProperties firebaseProperties;
    @Autowired
    @Qualifier("seedShowcaseNoticesAndNotifications")
    private CommandLineRunner showcaseSeederRunner;

    @MockitoBean
    private FcmPushSender fcmPushSender;

    private MockMvc mockMvc;
    private Teacher primaryTeacher;
    private String primaryToken;
    private String otherToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        firebaseProperties.setEnabled(false);
        reset(fcmPushSender);
        deviceInstallationRepository.deleteAll();

        primaryTeacher = teacherRepository.findByEmailIgnoreCase("teacher@algions.edu").orElseThrow();
        primaryToken = jwtService.generateToken(primaryTeacher.getEmail(), primaryTeacher.getRole());

        String otherEmail = "showcase-other-" + UUID.randomUUID() + "@algions.edu";
        Teacher otherTeacher = new Teacher();
        otherTeacher.setFullName("Other Showcase Teacher");
        otherTeacher.setEmail(otherEmail);
        otherTeacher.setPasswordHash(passwordEncoder.encode("ShowcasePass123!"));
        otherTeacher.setRole("TEACHER");
        otherTeacher.setActive(true);
        teacherRepository.save(otherTeacher);
        otherToken = jwtService.generateToken(otherEmail, "TEACHER");
    }

    @Test
    @Order(1)
    void showcaseSeederSeedsFourNoticesAndNotificationsIdempotently() throws Exception {
        mockMvc.perform(get("/api/v1/notices")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        assertEquals(4L, notificationRepository.countByRecipient_Id(primaryTeacher.getId()));
        assertEquals(4L, schoolNoticeRepository.findActiveForRecipient(primaryTeacher.getId(), java.time.Instant.now()).size());

        // Re-running the showcase seeder must remain 100% idempotent (still 4 notices and 4 notifications)
        showcaseSeederRunner.run();
        assertEquals(4L, notificationRepository.countByRecipient_Id(primaryTeacher.getId()));
        assertEquals(4L, schoolNoticeRepository.findActiveForRecipient(primaryTeacher.getId(), java.time.Instant.now()).size());
    }

    @Test
    @Order(2)
    void showcaseEndpointsTargetOnlyCurrentTeacherAndHonorFirebaseDisabledOrNoInstallations() throws Exception {
        // Requires JWT
        mockMvc.perform(post("/api/v1/showcase/notifications/test"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/showcase/notification-capabilities")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showcaseMode").value(true))
                .andExpect(jsonPath("$.pushConfigured").value(false))
                .andExpect(jsonPath("$.hasRegisteredInstallation").value(false));

        // Firebase disabled -> NOT_CONFIGURED and persisted
        mockMvc.perform(post("/api/v1/showcase/notifications/test")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("NOT_CONFIGURED"));

        // Enable Firebase with NO registered installations for primaryTeacher (register one only for otherTeacher!)
        firebaseProperties.setEnabled(true);
        String otherFid = "other-fid-" + UUID.randomUUID();
        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"installationId\":\"" + otherFid + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/showcase/notifications/test")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("NO_REGISTERED_INSTALLATIONS"));
        verifyNoInteractions(fcmPushSender);

        // Register installation for primaryTeacher -> push targets ONLY primaryTeacher's FID
        String primaryFid = "primary-fid-" + UUID.randomUUID();
        mockMvc.perform(post("/api/v1/devices/fcm-installations")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"installationId\":\"" + primaryFid + "\"}"))
                .andExpect(status().isOk());

        when(fcmPushSender.sendToInstallations(anyList(), anyString(), anyString(), anyMap()))
                .thenReturn(new FcmPushSender.FcmDispatchResult(
                        NotificationDeliveryStatus.ACCEPTED_BY_FCM,
                        "projects/demo/messages/123",
                        List.of(),
                        1,
                        0
                ));

        mockMvc.perform(post("/api/v1/showcase/notices")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Parent Showcase Notice\",\"summary\":\"Short summary\",\"message\":\"Full details\",\"category\":\"Academic\",\"important\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceLabel").value("Showcase Announcement"))
                .andExpect(jsonPath("$.notificationDeliveryStatus").value("ACCEPTED_BY_FCM"));

        verify(fcmPushSender).sendToInstallations(
                eq(List.of(primaryFid)),
                eq("Parent Showcase Notice"),
                eq("Short summary"),
                anyMap()
        );
    }
}
